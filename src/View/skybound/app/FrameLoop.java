package View.skybound.app;

import javafx.animation.AnimationTimer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The one animation clock of the Skybound screens: every frame it tells each registered part how much time passed.
 * Animation is time-based, so it looks the same at any frame rate. It also measures frame times for the FPS read-out
 * and the performance report.
 */
public final class FrameLoop {

    /** Something that changes over time. */
    public interface Part {
        /** @param now seconds since the loop started; @param dt seconds since the last frame (capped at 0.1) */
        void tick(double now, double dt);
    }

    private final List<Part> parts = new CopyOnWriteArrayList<>();
    private final double[] frameTimes = new double[240];
    private int frameCount;
    private long startNanos = -1;
    private long lastNanos = -1;
    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long nanos) {
            frame(nanos);
        }
    };

    public void add(Part part) {
        parts.add(part);
    }

    public void remove(Part part) {
        parts.remove(part);
    }

    /** How many parts are moving now. */
    public int size() {
        return parts.size();
    }

    public void start() {
        timer.start();
    }

    public void stop() {
        timer.stop();
    }

    void frame(long nanos) {
        if (startNanos < 0) {
            startNanos = nanos;
            lastNanos = nanos;
        }
        double dt = Math.min(0.1, (nanos - lastNanos) / 1e9);
        if (nanos != lastNanos) {
            frameTimes[frameCount % frameTimes.length] = (nanos - lastNanos) / 1e6;
            frameCount++;
        }
        lastNanos = nanos;
        double now = (nanos - startNanos) / 1e9;
        for (Part p : parts) {
            p.tick(now, dt);
        }
    }

    /** Average frames per second over the last few seconds. */
    public double fps() {
        double avg = averageFrameMs();
        return avg <= 0 ? 0 : 1000.0 / avg;
    }

    public double averageFrameMs() {
        int n = Math.min(frameCount, frameTimes.length);
        if (n == 0) {
            return 0;
        }
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += frameTimes[i];
        }
        return sum / n;
    }

    /** The slowest frame of the last few seconds, in milliseconds. */
    public double worstFrameMs() {
        int n = Math.min(frameCount, frameTimes.length);
        double worst = 0;
        for (int i = 0; i < n; i++) {
            worst = Math.max(worst, frameTimes[i]);
        }
        return worst;
    }

    /** The 95th percentile frame time of the last few seconds, in milliseconds. */
    public double p95FrameMs() {
        int n = Math.min(frameCount, frameTimes.length);
        if (n == 0) {
            return 0;
        }
        double[] copy = java.util.Arrays.copyOf(frameTimes, n);
        java.util.Arrays.sort(copy);
        return copy[(int) Math.floor(0.95 * (n - 1))];
    }
}
