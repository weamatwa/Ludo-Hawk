package View.skybound.app;

/** The easing curves of the design (cubic Bezier through (0,0) and (1,1)), plus a few helpers. */
public final class Ease {

    /** Hover: cubic-bezier(0.2, 0, 0, 1). */
    public static final Ease HOVER = new Ease(0.2, 0, 0, 1);
    /** Selection lift: cubic-bezier(0.16, 1, 0.3, 1). */
    public static final Ease LIFT = new Ease(0.16, 1, 0.3, 1);
    /** Travel: cubic-bezier(0.4, 0, 0.2, 1). */
    public static final Ease TRAVEL = new Ease(0.4, 0, 0.2, 1);
    /** Screen transitions. */
    public static final Ease SCREEN = new Ease(0.2, 0, 0, 1);

    private final double x1;
    private final double y1;
    private final double x2;
    private final double y2;

    public Ease(double x1, double y1, double x2, double y2) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
    }

    /** The curve's value at time {@code t}, 0 to 1. */
    public double at(double t) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        double lo = 0;
        double hi = 1;
        double u = t;
        for (int i = 0; i < 24; i++) {
            u = (lo + hi) / 2;
            double x = bezier(u, x1, x2);
            if (x < t) {
                lo = u;
            } else {
                hi = u;
            }
        }
        return bezier(u, y1, y2);
    }

    private static double bezier(double u, double p1, double p2) {
        double v = 1 - u;
        return 3 * v * v * u * p1 + 3 * v * u * u * p2 + u * u * u;
    }

    public static double clamp(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Moves {@code current} toward {@code target} with a time constant, frame-rate independent. */
    public static double approach(double current, double target, double dt, double seconds) {
        if (seconds <= 0) {
            return target;
        }
        double k = 1 - Math.exp(-dt / (seconds / 3));
        return current + (target - current) * k;
    }
}
