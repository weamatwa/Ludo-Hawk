package View.skybound.art;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** The bought looks of a piece: the colour of its body, and its round face on the flat board. Every body stays in
 * its player's own colour; a style changes the cut, the finish and what is added to it. */
public final class PieceSkin {

    /** The feathers' gold, paler than the yellow player's own colour. */
    public static final Color FEATHER = Color.web("#F6D88C");

    /** The same on a solid piece, paler and cooler because light is added to it, and the dark line round it. */
    public static final Color FEATHER_SOLID = Color.web("#E2CC8E");
    public static final Color FEATHER_EDGE = Color.web("#4A3016");

    private static final Color FEATHER_SHADE = Color.web("#C08A35");
    /** One facet between the edge of the stone and its table, and the next one, pointing the other way. */
    private static final double[] EDGE_FACET = wedge(18, 0, 18, 45, 11, 22.5);
    private static final double[] TABLE_FACET = wedge(18, 45, 11, 22.5, 11, 67.5);
    private static final double[] STONE = octagon(18, 0);
    private static final double[] TABLE = octagon(11, 22.5);
    /** The two halves of a feather that grows from the rim to the middle. */
    private static final double[] LEFT_VANE = {0, -17.6, -3.3, -15, -2.6, -12.6, 0, -9};
    private static final double[] RIGHT_VANE = {0, -17.6, 3.3, -15, 2.6, -12.6, 0, -9};
    private static final double[] FEATHER_SHAPE = {0, -17.6, -3.6, -14.6, 0, -9, 3.6, -14.6};
    private static final Color CREAM = Color.web("#FFF4D6");
    /** One sixth of the frost: a straight inner side, so that the clear ice is a hexagon. */
    private static final double[] FROST_RIM = wedge(18, -120, 18, -110, 18, -100, 18, -90, 18, -80, 18, -70, 18, -60,
            17, -60, 14.7, -90, 17, -120);
    /** Places and sizes, all outside the player's sign; every second one is also there at low quality. */
    private static final double[] STARS = {-12.2, -5.6, 3, -6.6, -13, 1.7, 9.8, -8.6, 2.6, 2.2, -14.6, 1.8, -12, 7, 2.3,
        -14.6, 1, 1.4, 12.6, 1.6, 1.8, -7.6, 11.6, 1.4};
    private static final double[][] PLATES = plates();
    /** The two halves of a leaf lying along the rim. */
    private static final double[] LEAF_OUT = wedge(12, -112, 15.4, -107, 17.4, -94, 17.8, -82, 17.6, -66, 15.4, -88);
    private static final double[] LEAF_IN = wedge(12, -112, 15.4, -88, 17.6, -66, 14.6, -73, 12.6, -88);

    private PieceSkin() {
    }

    /** The main colour of a body in {@code style} for a player whose colour is {@code own}. */
    public static Color body(Color own, Look.Style style) {
        return switch (style) {
            case PLAIN -> own;
            case SKYBORN -> own.deriveColor(0, 1, 1.18, 1);
            // a darkened yellow turns brown, so warm light colours keep their light and only get richer
            case ROYAL -> warm(own) ? own.deriveColor(1, 1.1, 1.02, 1) : own.deriveColor(0, 1.15, 0.72, 1);
            case FROZEN -> own.deriveColor(0, 1, 1.12, 1);
            case CELESTIAL -> warm(own) ? own.deriveColor(4, 1, 1.12, 1) : own.deriveColor(0, 1.1, 0.72, 1);
            case EMBER -> glow(own);
            case EMERALD -> warm(own) ? own.deriveColor(3, 1, 1.12, 1) : own;
        };
    }

    /** The light in the cracks of a dark stone: the player's colour, bright, and a little warmer where it may be. */
    private static Color glow(Color own) {
        if (warm(own)) {
            return own.deriveColor(6, 1, 1.38, 1);
        }
        boolean blue = own.getHue() > 180 && own.getHue() < 270;
        boolean green = own.getHue() > 90 && own.getHue() <= 180;
        return own.deriveColor(blue ? 0 : green ? -7 : 5, blue ? 0.95 : 1.05, blue ? 1.5 : 1.45, 1);
    }

    /** The cold dark stone round the glow. */
    private static Color stone(Color own) {
        return Color.web("#2A2829").interpolate(own, 0.16);
    }

    /** The tones of a solid piece in one of the later sets, from its shade to its light:
     * ice up to pale edges; the night up to its low glow, then ring and stars; stone, then what glows; wood, then
     * leaves. */
    public static Color[] ramp(Color own, Look.Style style) {
        Color c = body(own, style);
        Color white = Color.WHITE;
        return switch (style) {
            case FROZEN -> blend(own.deriveColor(0, 1, 0.9, 1), 0, c, 5, c.interpolate(white, 0.2), 9,
                    own.interpolate(white, 0.55), 12, own.interpolate(white, 0.74), 15);
            case CELESTIAL -> blend(warm(own) ? own : own.deriveColor(0, 1.1, 0.62, 1), 0,
                    warm(own) ? c : own.deriveColor(0, 1.1, 0.8, 1), 4,
                    warm(own) ? own.deriveColor(6, 1, 1.35, 1) : own.deriveColor(0, 1, 1.3, 1), 11,
                    own.deriveColor(0, 0.6, 1.5, 1), 12,
                    own.deriveColor(0, 0.55, 1.6, 1), 14, CREAM, 15);
            case EMBER -> blend(stone(own).darker(), 0, stone(own), 3, stone(own).interpolate(white, 0.1), 6,
                    c.deriveColor(0, 1, 0.8, 1), 7, c.deriveColor(0, 1, 0.8, 1), 11, c, 13,
                    c.interpolate(white, 0.08), 15);
            default -> blend(c.deriveColor(0, 1, warm(own) ? 0.75 : 0.6, 1), 0,
                    c.deriveColor(0, 0.95, warm(own) ? 1 : 0.95, 1), 4, c.deriveColor(0, 1, 1.1, 1), 6,
                    c.deriveColor(0, 0.95, 1.1, 1), 7, c.deriveColor(0, 0.8, 1.6, 1), 13,
                    c.deriveColor(0, 0.7, 1.7, 1), 15);
        };
    }

    /** Sixteen tones from colours and the places where they stand. */
    private static Color[] blend(Object... stops) {
        Color[] out = new Color[16];
        for (int s = 0; s + 3 < stops.length; s += 2) {
            int from = (Integer) stops[s + 1];
            int to = (Integer) stops[s + 3];
            for (int i = from; i <= to; i++) {
                out[i] = ((Color) stops[s]).interpolate((Color) stops[s + 2], (i - from) / (double) (to - from));
            }
        }
        return out;
    }

    private static boolean warm(Color c) {
        return c.getHue() > 20 && c.getHue() < 70;
    }

    /** The face of a piece, 18 units in radius, around the origin. {@code own} is the colour it has at this moment,
     * and {@code dim} how far it stands back while another piece is chosen, 0 to 1. */
    static void paint(GraphicsContext g, Look.Style style, Color own, boolean low, double dim) {
        Color c = body(own, style);
        switch (style) {
            case SKYBORN -> crystal(g, c, low);
            case FROZEN -> frozen(g, c, low);
            case CELESTIAL -> celestial(g, own, c, low, dim);
            case EMBER -> ember(g, own, c, low);
            case EMERALD -> emerald(g, c, low);
            default -> royal(g, c, low, dim);
        }
    }

    /** Clear ice inside a rim of frost, with a twig of frost growing in from each corner. */
    private static void frozen(GraphicsContext g, Color c, boolean low) {
        Color frost = c.interpolate(Color.WHITE, .82);
        SkyboundArt.disk(g, 0, 0, 18, SkyboundArt.gradient(.2, 0, .8, 1, c.interpolate(Color.WHITE, .3), c,
                c.interpolate(SkyboundArt.DARK, .35)));
        for (int i = 0; i < 6; i++) {
            SkyboundArt.polygon(g, frost, FROST_RIM);
            g.rotate(30); // to a corner
            if (!low) {
                g.setStroke(frost);
                g.setLineWidth(1);
                g.strokeLine(0, -16.8, 0, -10.4);
                g.strokeLine(0, -12.4, -2.6, -14.6);
                g.strokeLine(0, -12.4, 2.6, -14.6);
            }
            g.rotate(30);
        }
    }

    /** A night sky, light at its lower rim, with stars and a crescent. */
    private static void celestial(GraphicsContext g, Color own, Color c, boolean low, double dim) {
        Color dusk = warm(own) ? own.deriveColor(6, 1, 1.4, 1) : own.deriveColor(0, .9, 1.45, 1);
        SkyboundArt.disk(g, 0, 0, 18, dusk);
        SkyboundArt.disk(g, -1.6, -1.9, 15.5, SkyboundArt.gradient(.2, 0, .8, 1,
                warm(own) ? c.interpolate(SkyboundArt.DARK, .22) : c.interpolate(SkyboundArt.DARK, .45), c));
        Color light = CREAM.interpolate(dusk, .15 + .5 * dim);
        for (int i = 0; i < STARS.length; i += low ? 6 : 3) {
            double x = STARS[i];
            double y = STARS[i + 1];
            double r = STARS[i + 2];
            double in = r * .3;
            SkyboundArt.polygon(g, light, x, y - r, x + in, y - in, x + r, y, x + in, y + in, x, y + r, x - in, y + in,
                    x - r, y, x - in, y - in);
        }
    }

    /** Broken stone round a glowing middle. */
    private static void ember(GraphicsContext g, Color own, Color c, boolean low) {
        Color stone = stone(own);
        SkyboundArt.disk(g, 0, 0, 18, c);
        if (!low) {
            SkyboundArt.disk(g, 0, 0, 12, SkyboundArt.gradient(.2, 0, .8, 1, c, c.interpolate(SkyboundArt.DARK, .35)));
        }
        for (int i = 0; i < PLATES.length; i++) {
            SkyboundArt.polygon(g, low ? stone : stone.interpolate(Color.WHITE, .04 + .05 * (i % 3)), PLATES[i]);
        }
    }

    /** Stained wood with its year rings, in a wreath of leaves. */
    private static void emerald(GraphicsContext g, Color c, boolean low) {
        SkyboundArt.disk(g, 0, 0, 18, c.interpolate(SkyboundArt.DARK, .42));
        SkyboundArt.disk(g, 0, 0, 13, SkyboundArt.gradient(.2, 0, .8, 1, c.interpolate(Color.WHITE, .16), c));
        if (!low) {
            for (double r = 5.5; r < 13; r += 2.4) {
                SkyboundArt.ring(g, r, SkyboundArt.fade(c.interpolate(SkyboundArt.DARK, .6), .5), .8);
            }
        }
        Color light = c.deriveColor(0, .8, 1.75, 1);
        Color shade = c.deriveColor(0, .9, 1.35, 1);
        int leaves = 9;
        for (int i = 0; i < leaves; i++) {
            SkyboundArt.polygon(g, light, LEAF_OUT);
            SkyboundArt.polygon(g, low ? light : shade, LEAF_IN);
            g.rotate(360. / leaves);
        }
    }

    /** Six dark plates with ragged edges: an outer arc and a broken inner side. */
    private static double[][] plates() {
        double[] cuts = {8, 62, 125, 178, 236, 304, 368};
        double[] in = {10.6, 12.6, 10.4, 12.2, 11, 12.8, 10.6};
        double[][] out = new double[cuts.length - 1][];
        for (int i = 0; i < out.length; i++) {
            double from = cuts[i] + 5;
            double to = cuts[i + 1] - 5;
            double mid = (from + to) / 2 + (i % 2 == 0 ? 6 : -7);
            out[i] = wedge(17.3, from, 17.3, from + (to - from) / 4, 17.3, (from + to) / 2, 17.3, to - (to - from) / 4,
                    17.3, to, 14.4, to + 3, in[i + 1], to - 2, in[i] + 1.8, mid, in[i], from + 4, 14.6, from - 2);
        }
        return out;
    }

    private static void crystal(GraphicsContext g, Color c, boolean low) {
        Color deep = c.interpolate(SkyboundArt.DARK, .6);
        SkyboundArt.disk(g, 0, 0, 18, deep);
        SkyboundArt.polygon(g, c.interpolate(Color.WHITE, .45), STONE);
        if (!low) {
            for (int i = 0; i < 8; i++) {
                // light from the upper left, as on everything else
                double lit = .5 + .5 * Math.cos(Math.toRadians(45 * i + 22.5 + 135));
                SkyboundArt.polygon(g, c.interpolate(lit > .5 ? Color.WHITE : deep, Math.abs(lit - .5) * 1.5),
                        EDGE_FACET);
                SkyboundArt.polygon(g, c.interpolate(Color.WHITE, .22 + .5 * lit), TABLE_FACET);
                g.rotate(45);
            }
        }
        SkyboundArt.polygon(g, SkyboundArt.gradient(0, 0, 1, 1, c.interpolate(Color.WHITE, .3), c,
                c.interpolate(deep, .5)), TABLE);
    }

    private static void royal(GraphicsContext g, Color c, boolean low, double dim) {
        SkyboundArt.disk(g, 0, 0, 18, SkyboundArt.gradient(.2, 0, .7, 1, c.interpolate(Color.WHITE, .28), c,
                c.interpolate(SkyboundArt.DARK, .45)));
        Color light = FEATHER.deriveColor(0, 1 - .77 * dim, 1 - .25 * dim, 1);
        Color shade = FEATHER_SHADE.deriveColor(0, 1 - .77 * dim, 1, 1);
        int feathers = low ? 8 : 10;
        for (int i = 0; i < feathers; i++) {
            if (low) {
                SkyboundArt.polygon(g, light, FEATHER_SHAPE);
            } else {
                SkyboundArt.polygon(g, light, LEFT_VANE);
                SkyboundArt.polygon(g, shade, RIGHT_VANE);
            }
            g.rotate(360. / feathers);
        }
    }

    /** Corners given as radius and angle in degrees. */
    private static double[] wedge(double... polar) {
        double[] p = new double[polar.length];
        for (int i = 0; i < p.length; i += 2) {
            p[i] = polar[i] * Math.cos(Math.toRadians(polar[i + 1]));
            p[i + 1] = polar[i] * Math.sin(Math.toRadians(polar[i + 1]));
        }
        return p;
    }

    private static double[] octagon(double r, double turn) {
        double[] polar = new double[16];
        for (int i = 0; i < 8; i++) {
            polar[2 * i] = r;
            polar[2 * i + 1] = 45 * i + turn;
        }
        return wedge(polar);
    }
}
