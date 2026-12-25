package Controller.skybound;

import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Screenshots, checks and frame times of the Sky Chronicle (started with {@code --chronicle-shots <folder>}). */
final class ChronicleShots {

    private record Step(double pause, Runnable action) { }

    private final SkyboundApp app;
    private final Path dir;
    private final List<Step> steps = new ArrayList<>();

    ChronicleShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    /** Does {@code action}, then waits. */
    private void step(double wait, Runnable action) {
        steps.add(new Step(wait, action));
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

    private void frames(String what) {
        step(0.05, () -> System.out.printf("%-34s %.1f fps, p95 %.1f ms, worst %.1f ms%n", what, app.loop().fps(),
                app.loop().p95FrameMs(), app.loop().worstFrameMs()));
    }

    void run() {
        List<DemoScenarios.Scenario> list = DemoDirector.scenarios();
        step(1, () -> { });
        int[] parts = new int[1];
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            String m = mode.name().toLowerCase();
            step(0.6, () -> app.setSettings(app.settings().withMode(mode)));
            step(1.6, () -> {
                parts[0] = app.loop().size();
                long t = System.nanoTime();
                DemoDirector.openChronicle(app, list);
                System.out.printf("opened in %.0f ms%n", (System.nanoTime() - t) / 1e6);
            });
            shot(m + "_unfolding");
            step(4.2, () -> { });
            shot(m + "_whole");
            step(1.6, () -> app.chronicle().view().step(1));
            shot(m + "_moment");
            step(1.6, () -> {
                app.chronicle().view().overview();
                drag(620, -40);
            });
            shot(m + "_behind");
            step(0.8, () -> app.chronicle().close());
            check("closing ends its work", () -> app.loop().size() == parts[0]
                    && app.shell().current() == app.menu());
        }
        step(1, () -> {
            app.window().setWidth(1920);
            app.window().setHeight(1080);
        });
        step(4, () -> DemoDirector.openChronicle(app, list));
        frames("1080p, opening and unfolding");
        step(4.5, () -> { });
        frames("1080p, at rest");
        for (int i = 0; i < 40; i++) {
            step(0.1, () -> drag(24, 3));
        }
        frames("1080p, turning");
        step(1.5, () -> app.chronicle().view().overview());
        step(1.6, () -> click(0));
        check("a click on a mark chooses it", () -> app.chronicle().view().selected() == 0);
        shot("clicked");
        step(1, () -> app.chronicle().key(javafx.scene.input.KeyCode.RIGHT));
        check("the right arrow goes to the next moment", () -> app.chronicle().view().selected() == 1);
        step(0.8, () -> {
            app.window().setWidth(1024);
            app.window().setHeight(640);
        });
        step(1.5, () -> app.chronicle().view().overview());
        shot("small");
        DemoScenarios.Scenario v = list.get(list.size() - 1);
        step(1.5, () -> press("Watch"));
        check("Watch opens the replay at the moment", () -> app.theatre() != null
                && app.shell().current() == app.gameScreen() && app.director().flow().recording().size() > 0
                && app.director().flow().recording().size() < v.full().size());
        shot("watch");
        step(1, () -> DemoDirector.openChronicle(app, list));
        step(1.2, () -> press("What if?"));
        check("What if? asks at the turning point", () -> app.theatre().isAsking());
        shot("what_if");
        step(0.8, () -> app.huntReport().show(v.full(), v.full().replay().getResult(), () -> { }));
        shot("report");
        step(0.6, () -> press("Sky Chronicle"));
        check("the Hunt Report opens it", () -> app.shell().current() == app.chronicle().view()
                && !app.shell().hasSheet());
        step(0.6, () -> app.chronicle().close());
        check("closing it brings the Hunt Report back", () -> app.shell().current() == app.gameScreen()
                && app.shell().hasSheet());
        step(1, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.DAY).withReducedMotion(true));
            app.showMenu();
            DemoDirector.openChronicle(app, list);
        });
        check("with reduced motion it is complete at once", () -> app.chronicle().view().isUnfolded());
        shot("reduced_motion");
        step(0, () -> {
            Platform.exit();
            System.exit(0);
        });
        next(0);
    }

    private void press(String text) {
        for (javafx.scene.Node n : app.scene().getRoot().lookupAll("*")) {
            if (n instanceof javafx.scene.control.Button b && text.equals(b.getText())) {
                b.fire();
                return;
            }
        }
        System.out.println("WRONG no button " + text);
    }

    /** The region that takes the mouse is the one behind the names and the buttons. */
    private javafx.scene.Node area() {
        return app.chronicle().view().getChildrenUnmodifiable().get(1);
    }

    private void drag(double dx, double dy) {
        mouse(MouseEvent.MOUSE_PRESSED, 300, 300);
        mouse(MouseEvent.MOUSE_DRAGGED, 300 + dx, 300 + dy);
        mouse(MouseEvent.MOUSE_RELEASED, 300 + dx, 300 + dy);
    }

    private void click(int mark) {
        var at = app.chronicle().view().where(mark);
        mouse(MouseEvent.MOUSE_PRESSED, at.getX(), at.getY());
        mouse(MouseEvent.MOUSE_RELEASED, at.getX(), at.getY());
    }

    private void mouse(javafx.event.EventType<MouseEvent> type, double x, double y) {
        area().fireEvent(new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1, false, false, false, false, true,
                false, false, false, false, false, null));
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
