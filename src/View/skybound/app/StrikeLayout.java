package View.skybound.app;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;

/**
 * Where everything in the {@link StrikeCutIn} stands, for one size of the window. The band has its own coordinates:
 * the middle of the window is (0, 0), x runs along the band and y across it. It falls to the right, so the attacker
 * comes from above, like the hawk that follows.
 */
record StrikeLayout(double width, double height, double scale) {

    /** Degrees; more would make the words hard to read. */
    static final double TILT = 7;
    private static final double SHARE = 0.38;
    private static final double SIN = Math.sin(Math.toRadians(TILT));
    private static final double COS = Math.cos(Math.toRadians(TILT));
    /** Where the two colours meet, as a share of the width right of the middle. */
    private static final double CUT = 0.13;
    /** How far the cut leans, as a share of the band's height, from its middle to its upper end. */
    private static final double LEAN = 0.27;

    /** The band's height when it is open. */
    double tall() {
        return height * SHARE;
    }

    /** The band's length: it reaches over both sides of the window, also while it trembles. */
    double length() {
        return width / COS + tall() * SIN / COS * 2 + 24;
    }

    /** The x of the cut at the height {@code y} of the band. */
    double cut(double y) {
        return width * CUT - 2 * LEAN * y;
    }

    /** The middle of the attacker's figure. */
    double attacker() {
        return -width * 0.20;
    }

    /** The middle of the other figure. */
    double victim() {
        return width * 0.335;
    }

    /** The space for the attacker's name and line: along the lower edge, from the window's side to the cut. */
    Rectangle2D speech() {
        double high = tall() * Math.min(0.36, 0.30 * scale);
        double bottom = tall() / 2 - tall() * 0.07;
        double left = -width / 2 + side();
        return new Rectangle2D(left, bottom - high, cut(bottom) - tall() * 0.07 - left, high);
    }

    /** The space for the other player's name: right of the cut, along the lower edge. */
    Rectangle2D answer() {
        double high = tall() * Math.min(0.20, 0.135 * scale);
        double bottom = tall() / 2 - tall() * 0.07;
        double left = cut(bottom - high) + tall() * 0.09;
        return new Rectangle2D(left, bottom - high, width / 2 - side() - left, high);
    }

    private double side() {
        return Math.max(20, width * 0.035);
    }

    /** How much words of this size must shrink to fit in {@code box}; never above 1. */
    static double fit(double wide, double high, Rectangle2D box) {
        return wide <= 0 || high <= 0 ? 1 : Math.min(1, Math.min(box.getWidth() / wide, box.getHeight() / high));
    }

    /** A point of the band in the window. */
    Point2D inWindow(double x, double y) {
        return new Point2D(width / 2 + x * COS - y * SIN, height / 2 + x * SIN + y * COS);
    }
}
