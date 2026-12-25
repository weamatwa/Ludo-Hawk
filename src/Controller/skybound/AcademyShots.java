package Controller.skybound;

import Model.BuiltInQuestions;
import Model.Question;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Screenshots of Hawk's Insight and the Nest (started with {@code --academy-shots <folder>}). */
final class AcademyShots {

    private final SkyboundApp app;
    private final Path dir;
    private final List<Object[]> steps = new ArrayList<>();
    private NestSheet sheet;

    AcademyShots(SkyboundApp app, Path dir) {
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

    void run() {
        List<Question> bank = BuiltInQuestions.all();
        // the question that needs the most room
        Question longest = bank.stream().max(Comparator.comparingInt(q -> q.text().length()
                + String.join("", q.answers()).length() + Analysis.academy.Insight.of(q).why().length())).orElseThrow();
        DemoScenarios.Scenario question = DemoDirector.scenarios().stream()
                .filter(s -> s.name().startsWith("A question")).findFirst().orElseThrow();
        step(1, () -> { });
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            String m = mode.name().toLowerCase();
            step(0.3, () -> app.setSettings(app.settings().withMode(mode)));
            step(4.2, () -> DemoDirector.launch(app, question));
            step(0.7, () -> app.gameScreen().answerKey(0));
            shot(m + "_insight");
            step(1.2, () -> System.out.println("goes on: " + app.gameScreen().readOn()));
            shot(m + "_after");
            step(0.2, () -> System.out.println("cards left open: " + app.gameScreen().hasOverlay()
                    + ", demo answers kept out of the Nest: " + app.nest().isEmpty()));
            step(0.8, app::showMenu);
        }
        step(0.6, () -> sheet = app.openNest(bank));
        shot("nest_empty");
        step(0.6, () -> {
            sheet.close();
            List.of(bank.get(3), longest, bank.get(28)).forEach(q -> app.nest().answered(q, false));
            app.showMenu();
        });
        shot("menu_waiting");
        step(0.6, () -> sheet = app.openNest(bank));
        shot("nest_waiting");
        step(0.5, () -> sheet.begin(List.of(longest)));
        shot("nest_question");
        step(0.6, () -> sheet.answers().choose(longest.correctAnswer()));
        shot("nest_right");
        step(0.6, () -> {
            app.window().setWidth(1024);
            app.window().setHeight(640);
            sheet.begin(List.of(longest));
        });
        step(0.6, () -> sheet.answers().choose((longest.correctAnswer() + 1) % 4));
        shot("small_nest_wrong");
        step(0.6, () -> sheet.close());
        shot("small_menu");
        step(4.2, () -> DemoDirector.launch(app, question));
        step(0.7, () -> app.gameScreen().answerKey(3));
        shot("small_insight");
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
        ((Runnable) steps.get(i)[1]).run();
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.01, (double) steps.get(i)[0])));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }
}
