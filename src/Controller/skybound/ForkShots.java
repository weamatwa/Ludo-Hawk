package Controller.skybound;

import Analysis.fork.Fork;
import Controller.record.Decision;
import Controller.record.Recording;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Screenshots and checks of Fork in the Wind on the real screen (started with {@code --fork-shots <folder>}). */
final class ForkShots {

    private final SkyboundApp app;
    private final Path dir;
    private final List<Object[]> steps = new ArrayList<>();

    ForkShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    private void step(double wait, Runnable r) {
        steps.add(new Object[]{wait, r});
    }

    private void shot(String name) {
        step(0.05, () -> {
            try {
                Files.createDirectories(dir);
                HuntReportView.writePng(app.scene().snapshot(null), dir.resolve(name + ".png"));
            } catch (Exception e) {
                System.err.println("shot " + name + " failed: " + e);
            }
        });
    }

    /** Goes on when every future of the open fork is flown (at most 20 s). */
    private void untilFlown() {
        step(-20, () -> { });
    }

    private void check(String what, java.util.function.BooleanSupplier ok) {
        step(0.05, () -> System.out.println((ok.getAsBoolean() ? "ok    " : "WRONG ") + what));
    }

    /** The place with the most options of decision type {@code kind}. */
    private static int widest(Recording rec, Class<? extends Decision> kind) {
        int best = -1;
        int most = 0;
        for (int p : Fork.places(rec)) {
            if (kind.isInstance(rec.decisions().get(p))) {
                int n = Fork.at(rec, p).options().size();
                if (n > most) {
                    most = n;
                    best = p;
                }
            }
        }
        return best;
    }

    void run() {
        List<DemoScenarios.Scenario> list = DemoDirector.scenarios();
        DemoScenarios.Scenario v = list.get(list.size() - 1);
        Recording rec = v.full();
        List<Decision> before = List.copyOf(rec.decisions());
        List<String> who = DemoDirector.people(v);
        ForkDesk[] old = new ForkDesk[1];
        step(1, () -> { });
        step(0.5, app::openDemoDirector);
        shot("sheet_demo");
        step(0.5, () -> {
            app.shell().closeAllSheets();
            InfoSheets.howTo(app.shell());
        });
        shot("sheet_how_to");
        step(0.4, () -> app.shell().closeAllSheets());
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            String m = mode.name().toLowerCase();
            step(0.3, () -> app.setSettings(app.settings().withMode(mode)));
            step(0.5, () -> DemoDirector.openFork(app, list));
            shot(m + "_first");
            untilFlown();
            shot(m + "_done");
            check("all futures flown", () -> app.theatre().desk().run().isComplete());
        }
        int at = widest(rec, Decision.MovePiece.class);
        step(0.1, () -> ReplayTheatre.openFork(app, rec, who, at));
        step(2.5, () -> { });
        step(0, () -> System.out.printf("last 4 s, futures flying: %.1f fps, p95 %.1f ms%n", app.loop().fps(),
                app.loop().p95FrameMs()));
        untilFlown();
        shot("moves");
        step(0.3, () -> app.theatre().desk().panel().select(1));
        step(2.5, () -> app.theatre().desk().fly());
        shot("branch");
        check("the other game plays on", () -> app.director().flow().recording().size() > at);
        step(1, () -> app.theatre().backToOrigin());
        shot("back");
        check("back at the same choice, asking again", () -> app.theatre().isAsking()
                && app.director().flow().recording().size() == at);
        check("the real recording is unchanged", () -> before.equals(rec.decisions()));
        step(0.4, () -> {
            old[0] = app.theatre().desk();
            app.theatre().otherChoice(at, 1);
        });
        check("going to the next choice stops the old futures", () -> old[0].isClosed()
                && app.theatre().desk() != old[0]);
        step(0.4, () -> {
            old[0] = app.theatre().desk();
            app.theatre().goOn();
        });
        step(2, () -> { });
        check("playing on closes the fork", () -> old[0].isClosed() && !app.theatre().isAsking());
        shot("played_on");
        for (Class<? extends Decision> kind : List.of(Decision.Answer.class, Decision.PickOpponent.class)) {
            Recording[] found = new Recording[1];
            int[] place = {-1};
            for (DemoScenarios.Scenario s : list) {
                int p = widest(s.full(), kind);
                if (p >= 0 && place[0] < 0) {
                    found[0] = s.full();
                    place[0] = p;
                }
            }
            if (place[0] >= 0) {
                step(4, () -> ReplayTheatre.openFork(app, found[0], who, place[0]));
                shot("kind_" + kind.getSimpleName());
            }
        }
        step(0.6, () -> {
            app.window().setWidth(1024);
            app.window().setHeight(640);
        });
        step(5, () -> ReplayTheatre.openFork(app, rec, who, at));
        shot("small");
        step(0.8, () -> {
            old[0] = app.theatre().desk();
            app.showMenu();
        });
        check("leaving stops the futures", () -> old[0].isClosed() && app.theatre() == null);
        step(0, () -> {
            Platform.exit();
            System.exit(0);
        });
        next(0);
    }

    private void next(int i) {
        if (i >= steps.size()) {
            return;
        }
        double wait = (double) steps.get(i)[0];
        if (wait < 0) {
            boolean ready = app.theatre().desk().run().isComplete();
            if (!ready) {
                steps.get(i)[0] = wait + 0.25;
            }
            // half a second more, for the bars to settle
            pause(ready ? 0.5 : 0.25, () -> next(ready ? i + 1 : i));
            return;
        }
        ((Runnable) steps.get(i)[1]).run();
        pause(wait, () -> next(i + 1));
    }

    private static void pause(double seconds, Runnable then) {
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.01, seconds)));
        p.setOnFinished(e -> then.run());
        p.play();
    }
}
