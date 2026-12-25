package Controller.skybound;

import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Screenshots, checks and frame times of The Proof (started with {@code --proof-shots <folder>}). */
final class ProofShots {

    private record Step(double pause, Runnable action) { }

    private final SkyboundApp app;
    private final Path dir;
    private final List<Step> steps = new ArrayList<>();
    private ProofSheet sheet;

    ProofShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    private void step(double pause, Runnable action) {
        steps.add(new Step(pause, action));
    }

    private void shot(String name) {
        step(0.1, () -> {
            try {
                Files.createDirectories(dir);
                HuntReportView.writePng(app.scene().snapshot(null), dir.resolve(name + ".png"));
            } catch (Exception e) {
                System.err.println("shot " + name + " failed: " + e);
            }
        });
    }

    private void check(String what, BooleanSupplier ok) {
        step(0.05, () -> System.out.println((ok.getAsBoolean() ? "ok    " : "WRONG ") + what));
    }

    void run() {
        List<DemoScenarios.Scenario> list = DemoDirector.scenarios();
        int[] parts = new int[1];
        step(1.5, () -> { });
        step(0.6, app::openDemoDirector);
        shot("director");
        step(0.6, () -> app.shell().closeAllSheets());
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            String m = mode.name().toLowerCase();
            step(0.6, () -> app.setSettings(app.settings().withMode(mode)));
            step(0.5, () -> {
                parts[0] = app.loop().size();
                sheet = DemoDirector.openProof(app, list);
            });
            shot(m + "_running");
            step(7, () -> { });
            step(0, () -> System.out.printf("%s: replays %.2f s, %.1f fps, p95 %.1f ms%n", m,
                    sheet.run().replays().nanos() / 1e9, app.loop().fps(), app.loop().p95FrameMs()));
            shot(m + "_done");
            check("100 of 100 were the same game", () -> sheet.isSettled()
                    && sheet.run().replays().identical() == ProofSheet.GAMES);
            check("no sign of unfair dice", () -> sheet.run().dice().pValue() >= ProofSheet.DOUBT);
            step(0.6, () -> sheet.close());
            check("closing ends its work", () -> app.loop().size() == parts[0] && !app.shell().hasSheet());
        }
        step(0.6, () -> {
            app.window().setWidth(1024);
            app.window().setHeight(640);
        });
        step(6, () -> sheet = DemoDirector.openProof(app, list));
        shot("small");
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
        steps.get(i).action().run();
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.01, steps.get(i).pause())));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }
}
