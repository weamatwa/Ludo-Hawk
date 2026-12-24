package View.skybound.app;

/** A very short freeze at the moment of a hit, which gives it weight. It holds the board's own clock, nothing else. */
final class HitStop {

    /** How long a capture freezes the board, in seconds; the same at every game speed. */
    static final double CAPTURE = 0.075;

    private double left;

    void hold(double seconds) {
        left = Math.max(left, seconds);
    }

    void release() {
        left = 0;
    }

    /** How much of this frame's {@code dt} the board sees. */
    double pass(double dt) {
        double held = Math.min(left, dt);
        left -= held;
        return dt - held;
    }
}
