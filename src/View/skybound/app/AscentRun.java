package View.skybound.app;

/** The opening's clock: runs the path once, and on {@link #skip} fades from wherever it is into the menu. */
final class AscentRun {

    /** The longest step of one frame: after a hitch the opening continues where it was instead of jumping. */
    private static final double MAX_STEP = 0.05;
    private static final double SKIP_SECONDS = 0.3;

    private double time;
    private AscentPath.Frame frame = AscentPath.at(0);
    private AscentPath.Frame left;
    private double leaving;
    private boolean done;

    void tick(double dt) {
        if (done) {
            return;
        }
        double step = Math.min(MAX_STEP, dt);
        if (left != null) {
            leaving = Math.min(1, leaving + step / SKIP_SECONDS);
            frame = left.leaving(leaving);
            done = leaving >= 1;
            return;
        }
        time += step;
        frame = AscentPath.at(time);
        done = time >= AscentPath.LENGTH;
    }

    /** Ends the opening now. Further calls change nothing. */
    void skip() {
        if (left == null) {
            left = frame;
        }
    }

    AscentPath.Frame frame() {
        return frame;
    }

    double time() {
        return time;
    }

    boolean isDone() {
        return done;
    }
}
