package Controller.skybound;

import Analysis.fork.Fork;
import Analysis.fork.ForkRun;
import Analysis.proof.ProofRun;
import Controller.record.Recording;
import View.skybound.app.ChronicleView;
import View.skybound.app.Ui;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The hidden demo launcher (Ctrl+Shift+D, or start with --demo): seeded scenarios that reach each signature moment in
 * seconds, the same way every time. Nothing a scenario plays is saved to the history.
 */
final class DemoDirector {

    /** In the victory game: Noa rolls 8 and walks past the chance to take Lior's piece. A test keeps it a clear miss. */
    static final int MISSED_CAPTURE = 852;

    private static final String SURPRISE = "Surprise  ·  ";

    private static List<DemoScenarios.Scenario> cache;

    private DemoDirector() {
    }

    static void show(SkyboundApp app) {
        if (cache != null) {
            open(app, cache);
            return;
        }
        Label wait = Ui.label("Preparing the scenarios…", "muted");
        Region sheet = app.shell().sheet("Demo Director", wait);
        Thread t = new Thread(() -> {
            List<DemoScenarios.Scenario> list = DemoScenarios.all();
            warmUp(list);
            Platform.runLater(() -> {
                cache = list;
                app.shell().closeSheet(sheet);
                open(app, list);
            });
        }, "demo scenarios");
        t.setDaemon(true);
        t.start();
    }

    /** The first futures and replays are slow, until Java has compiled them: do some while the presenter waits anyway. */
    private static void warmUp(List<DemoScenarios.Scenario> list) {
        Recording game = list.get(list.size() - 1).full();
        try (ForkRun run = ForkRun.start(Fork.at(game, MISSED_CAPTURE), 150);
             ProofRun proof = ProofRun.start(game, 20, 50_000)) {
            run.await(4_000);
            proof.await(2_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static List<DemoScenarios.Scenario> scenarios() {
        if (cache == null) {
            cache = DemoScenarios.all();
        }
        return cache;
    }

    private static void open(SkyboundApp app, List<DemoScenarios.Scenario> list) {
        Region[] sheet = new Region[1];
        FlowPane moments = new FlowPane(8, 8);
        FlowPane surprises = new FlowPane(8, 8);
        FlowPane stories = new FlowPane(8, 8);
        for (DemoScenarios.Scenario s : list) {
            boolean surprise = s.name().startsWith(SURPRISE);
            (surprise ? surprises : moments).getChildren().add(item(app, sheet,
                    surprise ? s.name().substring(SURPRISE.length()) : s.name(), s.note(), () -> launch(app, s)));
        }
        DemoScenarios.Scenario v = list.get(list.size() - 1);
        stories.getChildren().addAll(
                item(app, sheet, "Replay", "A whole seeded game, played back", () -> ReplayTheatre.open(app, v.full(),
                        people(v))),
                item(app, sheet, "Fork in the Wind", "What if Noa had taken that piece?", () -> openFork(app, list)));
        if (ChronicleView.isSupported()) {
            stories.getChildren().add(item(app, sheet, "Sky Chronicle", "A whole game as ribbons in the sky",
                    () -> openChronicle(app, list)));
        }
        stories.getChildren().add(item(app, sheet, "The Proof", "One game replayed 100 times, and a million rolls",
                () -> openProof(app, list)));
        VBox body = new VBox(10, Ui.label("Moments", "h3"), moments, Ui.label("Surprises", "h3"), surprises,
                Ui.label("Stories", "h3"), stories);
        sheet[0] = app.shell().sheet("Demo Director", body, Ui.button("Close", "primary",
                () -> app.shell().closeSheet(sheet[0])));
    }

    /** One entry: its name, with the explanation as a tooltip. */
    private static Button item(SkyboundApp app, Region[] sheet, String name, String note, Runnable open) {
        Button b = Ui.button(name, "quiet", () -> {
            app.shell().closeSheet(sheet[0]);
            open.run();
        });
        Ui.tip(b, note);
        return b;
    }

    static void openFork(SkyboundApp app, List<DemoScenarios.Scenario> list) {
        DemoScenarios.Scenario v = list.get(list.size() - 1);
        ReplayTheatre.openFork(app, v.full(), people(v), MISSED_CAPTURE);
    }

    static ProofSheet openProof(SkyboundApp app, List<DemoScenarios.Scenario> list) {
        return ProofSheet.open(app, list.get(list.size() - 1).full());
    }

    static void openChronicle(SkyboundApp app, List<DemoScenarios.Scenario> list) {
        DemoScenarios.Scenario v = list.get(list.size() - 1);
        SkyChronicle.open(app, v.full(), people(v), app::showMenu);
    }

    static List<String> people(DemoScenarios.Scenario s) {
        return s.full().table().seats().stream().map(x -> "PERSON").toList();
    }

    static void launch(SkyboundApp app, DemoScenarios.Scenario s) {
        app.startScripted(s.full(), s.startAt(), s.until(), people(s), false);
        if (s.vision()) {
            app.director().toggleVision();
        }
    }
}
