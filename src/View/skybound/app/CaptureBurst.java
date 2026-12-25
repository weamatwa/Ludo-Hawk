package View.skybound.app;

import View.skybound.art.EffectArt;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * What bursts where the hawk strikes, in the way the capturing player bought. There is one at a time, and it lives on
 * the board's own clock; the game never waits for it. It is painted on a small canvas ({@link #air()})
 * that lies over the board, the 3D place or the Hawk Cam, and goes with the camera.
 */
final class CaptureBurst {

    /** Half the widest canvas, for a square right before the eye in the Hawk Cam. */
    private static final double MOST = 960;

    private String kind = "";
    private Color own = Color.WHITE;
    private Point2D at = Point2D.ZERO;
    private double since;

    /** A canvas to lay over the board. */
    static Canvas air() {
        Canvas air = new Canvas(0, 0);
        air.setManaged(false);
        air.setMouseTransparent(true);
        air.setVisible(false);
        return air;
    }

    /** @param at the middle of the square, on the painted board; @param kind "" for nothing */
    void start(String kind, Color own, Point2D at, double now) {
        this.kind = kind;
        this.own = own;
        this.at = at;
        since = now;
    }

    void clear() {
        kind = "";
    }

    /** Whether it shows at {@code now}; when its time is over, it is forgotten. */
    boolean isOn(double now) {
        if (!kind.isEmpty() && now - since >= EffectArt.BURST) {
            clear();
        }
        return !kind.isEmpty();
    }

    Point2D at() {
        return at;
    }

    /** @param middle where it is on the screen now, or null; @param cell how wide a square is there */
    void paint(Canvas air, Point2D middle, double cell, double now, boolean low) {
        if (!isOn(now) || middle == null || !(cell > 1)) {
            air.setVisible(false);
            return;
        }
        // whole steps, so that the canvas doesn't get a new size with every frame of a moving camera
        double half = Math.min(MOST, Math.ceil(cell * EffectArt.REACH / 64) * 64);
        if (air.getWidth() != 2 * half) {
            air.setWidth(2 * half);
            air.setHeight(2 * half);
        }
        GraphicsContext g = air.getGraphicsContext2D();
        g.clearRect(0, 0, 2 * half, 2 * half);
        EffectArt.burst(g, kind, own, half, half, cell, age(now), low);
        air.relocate(middle.getX() - half, middle.getY() - half);
        air.setVisible(true);
    }

    private double age(double now) {
        return Math.max(0, (now - since) / EffectArt.BURST);
    }
}
