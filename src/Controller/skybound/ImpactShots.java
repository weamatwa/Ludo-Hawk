package Controller.skybound;

import View.skybound.app.FrameLoop;
import View.skybound.art.ArtKit;
import javafx.application.Platform;
import javafx.scene.image.WritableImage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Takes a row of frames of a dice throw and the capture after it, by day and by night, and of the end of a game
 * with the hawk on the leader's island, to check them by eye (started with {@code --dice-shots <folder>}). The frames are kept in memory and written at the end of each round.
 */
final class ImpactShots implements FrameLoop.Part {

    private static final String[] NAMES = {"day", "night", "end", "cam"};
    private static final double SECONDS = 11;
    /** Time between two frames that are kept. */
    private static final double GAP = 0.05;

    private final SkyboundApp app;
    private final Path dir;
    private final List<WritableImage> frames = new ArrayList<>();
    private final List<Double> times = new ArrayList<>();
    private double start = -1;
    /** A round can be asked for alone: {@code -Dshots.round=3}. */
    private int round = Integer.getInteger("shots.round", 0);

    private ImpactShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    static void run(SkyboundApp app, Path dir) {
        app.loop().add(new ImpactShots(app, dir));
    }

    @Override
    public void tick(double now, double dt) {
        if (start < 0) {
            start = now;
            app.setSettings(app.settings().withMode(round == 1 ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY));
            DemoDirector.launch(app, DemoDirector.scenarios().stream()
                    .filter(d -> d.name().equals(round == 2 ? "Victory" : round == 3 ? "The Hawk Cam" : "The Hawk Dive")).findFirst().orElseThrow());
        }
        if (now - start < SECONDS) {
            if (times.isEmpty() || now - start - times.get(times.size() - 1) >= GAP) {
                frames.add(app.scene().snapshot(null));
                times.add(now - start);
            }
            return;
        }
        try {
            Files.createDirectories(dir);
            String name = NAMES[round];
            IntStream.range(0, frames.size()).parallel().forEach(i -> write(i, name));
        } catch (Exception e) {
            System.err.println("shots failed: " + e);
        }
        frames.clear();
        times.clear();
        start = -1;
        if (++round == NAMES.length || Integer.getInteger("shots.round") != null) {
            Platform.exit();
            System.exit(0);
        }
    }

    private void write(int i, String name) {
        try {
            HuntReportView.writePng(frames.get(i), dir.resolve(String.format("%s_%03d_%.2f.png", name, i,
                    times.get(i))));
        } catch (Exception e) {
            System.err.println("shot failed: " + e);
        }
    }
}
