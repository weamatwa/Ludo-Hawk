package Controller.skybound;

import View.skybound.app.FrameLoop;
import View.skybound.art.ArtKit;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Takes screenshots of the opening while it plays (started with {@code --opening-shots <folder>}): by day, then by
 * night. Then it plays once more, Enter is pressed after two seconds, and it prints whether that left the plain menu
 * with nothing of the opening still running.
 */
final class OpeningShots implements FrameLoop.Part {

    private static final double[] TIMES = {2.0, 3.6, 5.5, 7.4, 8.6, 9.4, 10.0, 10.8, 11.4, 12.0, 12.6, 13.2, 14.2, 14.8};

    private final SkyboundApp app;
    private final Path dir;
    private int round;
    private int next;
    private double rest;
    private int partsBefore;
    private boolean pressed;

    private OpeningShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    static void run(SkyboundApp app, Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        OpeningShots shots = new OpeningShots(app, dir);
        app.loop().add(shots);
        app.setSettings(app.settings().withSolid(false)); // the menu has its 3D board also for the flat one
        shots.partsBefore = app.loop().size();
        app.opening().play(app.settings());
    }

    @Override
    public void tick(double now, double dt) {
        if (app.opening().isPlaying()) {
            if (round == 2) {
                if (!pressed && app.opening().time() >= 2) {
                    pressed = true;
                    javafx.event.Event.fireEvent(app.menu().play(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "",
                            KeyCode.ENTER, false, false, false, false));
                    save("skip_pressed");
                }
                return;
            }
            if (next < TIMES.length && app.opening().time() >= TIMES[next]) {
                save(String.format("%s_%.1f", round == 0 ? "day" : "night", TIMES[next++]));
            }
            return;
        }
        rest += dt;
        if (rest < 0.4) {
            return;
        }
        rest = 0;
        next = 0;
        save(round == 0 ? "day_menu" : round == 1 ? "night_menu" : "skip_menu");
        if (round++ < 2) {
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT));
            app.opening().play(app.settings());
        } else {
            System.out.printf("SKIP menu showing: %b, parts left running: %d, menu usable: %b%n",
                    app.shell().current() == app.menu(), app.loop().size() - partsBefore,
                    !app.menu().isMouseTransparent());
            Platform.exit();
            System.exit(0);
        }
    }

    private void save(String name) {
        try {
            HuntReportView.writePng(app.scene().snapshot(null), dir.resolve(name + ".png"));
        } catch (Exception e) {
            System.err.println("shot " + name + " failed: " + e);
        }
    }
}
