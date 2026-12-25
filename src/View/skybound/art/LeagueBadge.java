package View.skybound.art;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/** The leagues' colours and their badge: a shield with one to three marks; a crown from Legend on. */
public final class LeagueBadge {

    /** From which league on a crown is worn. */
    public static final int CROWNED = 5;
    /** The highest league. */
    public static final int UNREAL = 6;
    private static final Color[] MAIN = {Color.web("#B4713F"), Color.web("#A9B6C4"), Color.web("#E3A92B"),
        Color.web("#3FB9E6"), Color.web("#39415C"), Color.web("#E8542E"), Color.web("#6C4DFF")};
    private static final Color CREAM = Color.web("#FFF6DF");

    private LeagueBadge() {
    }

    /** The colour of league {@code league} (0 is the first). */
    public static Color color(int league) {
        return MAIN[Math.max(0, Math.min(MAIN.length - 1, league))];
    }

    /** The shining metal of a league, for the rim of a piece. */
    static LinearGradient metal(int league) {
        Color c = color(league);
        Color dark = c.interpolate(Color.web("#141021"), 0.5);
        Color light = c.interpolate(Color.WHITE, 0.72);
        Color end = league == UNREAL ? Color.web("#FF5FC8") : c;
        return new LinearGradient(0, 0, 1, .35, true, CycleMethod.NO_CYCLE, new Stop(0, dark), new Stop(.2, c),
                new Stop(.42, light), new Stop(.62, end), new Stop(.82, dark), new Stop(1, end));
    }

    /** Paints the badge in a square of {@code size} at {@code x}, {@code y}; {@code step} is 1 to 3, or 0 for none. */
    public static void paint(GraphicsContext g, double x, double y, double size, int league, int step) {
        g.save();
        g.translate(x, y);
        g.scale(size / 40, size / 40);
        boolean crowned = league >= CROWNED;
        if (crowned) {
            g.save();
            g.translate(20, 7.5);
            crown(g, 15);
            g.restore();
            g.translate(4, 8);
            g.scale(.8, .8);
        }
        shield(g, 20, 20, 18);
        g.setFill(metal(league));
        g.fill();
        shield(g, 20, 20, 14.2);
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, color(league).interpolate(Color.WHITE, .25)),
                new Stop(1, color(league).interpolate(Color.web("#141021"), .45))));
        g.fill();
        g.setStroke(CREAM);
        g.setLineWidth(2.7);
        int marks = league == UNREAL ? 0 : step;
        for (int i = 0; i < marks; i++) {
            double top = 20.5 + (i - (marks - 1) / 2.0) * 6.2;
            g.strokePolyline(new double[]{13.5, 20, 26.5}, new double[]{top + 2, top - 2.6, top + 2}, 3);
        }
        if (league == UNREAL) {
            g.setFill(CREAM);
            double[] xs = new double[8];
            double[] ys = new double[8];
            for (int i = 0; i < 8; i++) {
                double r = i % 2 == 0 ? 10 : 3.2;
                xs[i] = 20 + r * Math.sin(Math.PI * i / 4);
                ys[i] = 20 - r * Math.cos(Math.PI * i / 4);
            }
            g.fillPolygon(xs, ys, 8);
        }
        g.restore();
    }

    private static void shield(GraphicsContext g, double x, double y, double r) {
        g.beginPath();
        g.moveTo(x, y - r);
        g.quadraticCurveTo(x + r * .5, y - r * .72, x + r * .88, y - r * .72);
        g.quadraticCurveTo(x + r * .98, y + r * .45, x, y + r);
        g.quadraticCurveTo(x - r * .98, y + r * .45, x - r * .88, y - r * .72);
        g.quadraticCurveTo(x - r * .5, y - r * .72, x, y - r);
        g.closePath();
    }

    /** A small crown, {@code width} wide, standing on the origin. */
    static void crown(GraphicsContext g, double width) {
        double w = width / 2;
        g.setFill(Color.web("#F2B632"));
        g.setStroke(Color.web("#6B4310"));
        g.setLineWidth(width * .05);
        double[] xs = {-w, -w * .95, -w * .45, 0, w * .45, w * .95, w};
        double[] ys = {0, -w * 1.0, -w * .45, -w * 1.25, -w * .45, -w * 1.0, 0};
        g.fillPolygon(xs, ys, 7);
        g.strokePolygon(xs, ys, 7);
        g.setFill(CREAM);
        for (double x : new double[]{-w * .95, 0, w * .95}) {
            double y = x == 0 ? -w * 1.3 : -w * 1.05;
            g.fillOval(x - w * .15, y - w * .15, w * .3, w * .3);
        }
    }
}
