package View.skybound.art;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Affine;

/** The symbols a player can put on the medallion of the pawns, see {@link Look#symbol}: a bright figure on dark
 * enamel in a metal rim, so that it reads on all four colours. Small ones are drawn bolder and without details. */
public final class SymbolArt {

    /** Every symbol there is. */
    public static final List<String> ALL = List.of("feather", "star", "moon", "shield", "snowflake", "flame",
            "lightning", "wings", "eye", "crown");

    /** The enamel's share of the whole medallion; the rest is its rim. */
    public static final double FIELD = 0.82;

    /** Medallions of fewer points on the screen than this are drawn simply. */
    private static final double SIMPLE = 26;
    private static final Color NIGHT = Color.web("#0A1424");
    private static final Map<String, Color> TINTS = Map.of("feather", Color.web("#FFF1CF"), "star",
            Color.web("#FFE08A"), "moon", Color.web("#E6ECFA"), "shield", Color.web("#D3DEEA"), "snowflake",
            Color.web("#CDF1FF"), "flame", Color.web("#FFB057"), "lightning", Color.web("#FFEE7A"), "wings",
            Color.web("#FFFFFF"), "eye", Color.web("#FFD776"), "crown", Color.web("#FFD25E"));

    private record Coin(String symbol, Color metal, int size) { }

    private static final Map<Coin, Image> COINS = new ConcurrentHashMap<>();

    private SymbolArt() {
    }

    /** Whether there is such a symbol; "" is none. */
    public static boolean known(String symbol) {
        return symbol != null && TINTS.containsKey(symbol);
    }

    /** Draws the medallion with its symbol, {@code size} across, around x, y. Nothing for "" or an unknown one. */
    public static void paint(GraphicsContext g, String symbol, double x, double y, double size, Color metal) {
        if (!known(symbol) || size <= 0) {
            return;
        }
        Affine t = g.getTransform();
        double onScreen = size * Math.sqrt(Math.abs(t.getMxx() * t.getMyy() - t.getMxy() * t.getMyx()));
        boolean simple = onScreen < SIMPLE;
        double rim = simple ? 0.84 : FIELD;
        SkyboundArt.local(g, x, y, size / 2);
        SkyboundArt.disk(g, 0, 0, 1, metal.interpolate(NIGHT, .78));
        Color light = metal.interpolate(Color.WHITE, .72);
        SkyboundArt.disk(g, 0, 0, .955, simple ? metal.interpolate(Color.WHITE, .45)
                : SkyboundArt.gradient(.1, 0, .9, 1, light, metal, metal.interpolate(NIGHT, .45), metal, light));
        Color field = metal.interpolate(NIGHT, .86);
        SkyboundArt.disk(g, 0, 0, rim, NIGHT);
        SkyboundArt.disk(g, 0, 0, rim - .035, simple ? field
                : SkyboundArt.gradient(.3, 0, .7, 1, field, metal.interpolate(NIGHT, .68)));
        g.scale(rim, rim);
        Color tint = TINTS.get(symbol);
        draw(g, symbol, new Ink(tint, tint.interpolate(NIGHT, simple ? .8 : .42), tint.interpolate(Color.WHITE, .6),
                simple));
        g.restore();
    }

    /** The same as a square picture, kept for the next time; for models and buttons. On the JavaFX thread only. */
    public static Image picture(String symbol, Color metal, int size) {
        return COINS.computeIfAbsent(new Coin(symbol, metal, size), coin -> {
            Canvas c = new Canvas(size, size);
            paint(c.getGraphicsContext2D(), symbol, size / 2., size / 2., size, metal);
            SnapshotParameters clear = new SnapshotParameters();
            clear.setFill(Color.TRANSPARENT);
            return c.snapshot(clear, null);
        });
    }

    /** The colours of one drawing: the figure, its shaded side and lines, its lit side; {@code simple} when small. */
    private record Ink(Color main, Color shade, Color light, boolean simple) { }

    /** A figure around the origin inside a circle of radius 1. */
    private static void draw(GraphicsContext g, String symbol, Ink ink) {
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        switch (symbol) {
            case "feather" -> feather(g, ink);
            case "star" -> star(g, ink);
            case "moon" -> moon(g, ink);
            case "shield" -> shield(g, ink);
            case "snowflake" -> snowflake(g, ink);
            case "flame" -> flame(g, ink);
            case "lightning" -> lightning(g, ink);
            case "wings" -> wings(g, ink);
            case "eye" -> eye(g, ink);
            default -> crown(g, ink);
        }
    }

    private static void line(GraphicsContext g, Color c, double width, double... p) {
        g.setStroke(c);
        g.setLineWidth(width);
        g.beginPath();
        g.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) {
            g.lineTo(p[i], p[i + 1]);
        }
        g.stroke();
    }

    private static void feather(GraphicsContext g, Ink ink) {
        g.save();
        g.rotate(36);
        g.scale(ink.simple ? 1.25 : 1.08, 1);
        g.setFill(ink.main);
        g.beginPath(); // slim and bent, with a gap in each vane where the barbs part
        g.moveTo(.20, -.92);
        g.bezierCurveTo(-.10, -.80, -.30, -.52, -.31, -.16);
        g.lineTo(-.10, -.02);
        g.lineTo(-.31, .02);
        g.bezierCurveTo(-.30, .26, -.20, .44, -.03, .54);
        g.bezierCurveTo(.12, .48, .23, .36, .27, .20);
        g.lineTo(.10, .16);
        g.lineTo(.31, .02);
        g.bezierCurveTo(.40, -.34, .36, -.66, .20, -.92);
        g.closePath();
        g.fill();
        line(g, ink.main, ink.simple ? .13 : .08, -.03, .45, -.12, .92);
        if (ink.simple) {
            line(g, ink.shade, .09, -.03, .40, .10, -.45);
        } else {
            line(g, ink.shade, .05, -.04, .54, .03, .08, .15, -.64);
            for (int i = 0; i < 3; i++) {
                double y = -.46 + .16 * i;
                line(g, ink.shade, .03, .11 - .03 * i, y + .10, -.12 - .05 * i, y - .10);
                line(g, ink.shade, .03, .11 - .03 * i, y + .10, .30, y - .06);
            }
            line(g, ink.shade, .03, .01, .30, -.18, .16);
        }
        g.restore();
    }

    private static void star(GraphicsContext g, Ink ink) {
        double[] p = new double[20];
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? .86 : ink.simple ? .40 : .36;
            p[2 * i] = r * Math.sin(Math.PI * i / 5);
            p[2 * i + 1] = .05 - r * Math.cos(Math.PI * i / 5);
        }
        SkyboundArt.polygon(g, ink.main, p);
        if (!ink.simple) {
            for (int i = 0; i < 20; i += 4) { // every ray has a shaded side
                SkyboundArt.polygon(g, ink.shade.interpolate(ink.main, .45), 0, .05, p[i], p[i + 1], p[i + 2],
                        p[i + 3]);
            }
        }
    }

    private static void moon(GraphicsContext g, Ink ink) {
        g.save();
        g.rotate(-28);
        g.setFill(ink.main);
        g.beginPath();
        g.moveTo(.30, -.76);
        g.bezierCurveTo(-.36, -.98, -.94, -.52, -.90, .06);
        g.bezierCurveTo(-.86, .66, -.24, .98, .34, .74);
        g.bezierCurveTo(-.14, .62, -.36, .30, -.34, -.04);
        g.bezierCurveTo(-.32, -.38, -.08, -.66, .30, -.76);
        g.closePath();
        g.fill();
        g.restore();
        if (!ink.simple) {
            SkyboundArt.disk(g, -.52, .10, .09, ink.shade.interpolate(ink.main, .5));
            SkyboundArt.disk(g, -.38, .42, .06, ink.shade.interpolate(ink.main, .5));
        }
        double r = ink.simple ? .30 : .27;
        double in = r * .30;
        SkyboundArt.polygon(g, ink.main, .34, -.12 - r, .34 + in, -.12 - in, .34 + r, -.12, .34 + in, -.12 + in, .34,
                -.12 + r, .34 - in, -.12 + in, .34 - r, -.12, .34 - in, -.12 - in);
    }

    private static void shield(GraphicsContext g, Ink ink) {
        g.setFill(ink.main);
        shieldHalf(g, -1, 1);
        g.setFill(ink.simple ? ink.shade.interpolate(ink.main, .30) : ink.shade.interpolate(ink.main, .35));
        shieldHalf(g, 1, 1);
        if (ink.simple) {
            line(g, ink.main, .15, 0, -.74, .60, -.58, .56, -.02, .38, .42, 0, .74);
        } else {
            g.setFill(ink.shade);
            shieldHalf(g, -1, .74);
            g.setFill(ink.shade.interpolate(NIGHT, .45));
            shieldHalf(g, 1, .74);
            line(g, ink.light, .11, -.32, .16, 0, -.12, .32, .16);
            line(g, ink.light, .11, -.32, -.14, 0, -.42, .32, -.14);
        }
    }

    private static void shieldHalf(GraphicsContext g, double side, double k) {
        g.beginPath();
        g.moveTo(0, -.84 * k);
        g.quadraticCurveTo(side * .34 * k, -.62 * k, side * .70 * k, -.62 * k);
        g.bezierCurveTo(side * .74 * k, .10 * k, side * .50 * k, .60 * k, 0, .86 * k);
        g.closePath();
        g.fill();
    }

    private static void snowflake(GraphicsContext g, Ink ink) {
        for (int i = 0; i < 6; i++) {
            g.save();
            g.rotate(60 * i);
            if (ink.simple) {
                line(g, ink.main, .15, 0, 0, 0, -.82);
                line(g, ink.main, .13, -.23, -.70, 0, -.46, .23, -.70);
            } else {
                line(g, ink.main, .085, 0, 0, 0, -.86);
                line(g, ink.main, .075, -.22, -.78, 0, -.58, .22, -.78);
                line(g, ink.main, .065, -.17, -.50, 0, -.34, .17, -.50);
            }
            g.restore();
        }
    }

    private static void flame(GraphicsContext g, Ink ink) {
        g.setFill(ink.main);
        g.beginPath();
        g.moveTo(.06, -.94);
        g.bezierCurveTo(.12, -.52, .62, -.30, .62, .24);
        g.bezierCurveTo(.62, .62, .34, .86, 0, .86);
        g.bezierCurveTo(-.36, .86, -.64, .62, -.62, .20);
        g.bezierCurveTo(-.60, -.06, -.46, -.22, -.42, -.46);
        g.bezierCurveTo(-.30, -.38, -.22, -.28, -.19, -.14);
        g.bezierCurveTo(-.02, -.36, .08, -.62, .06, -.94);
        g.closePath();
        g.fill();
        g.setFill(ink.simple ? ink.shade : Color.web("#FFF3C4"));
        g.beginPath();
        g.moveTo(.08, -.10);
        g.bezierCurveTo(.12, .14, .34, .24, .32, .48);
        g.bezierCurveTo(.30, .68, .16, .76, .01, .76);
        g.bezierCurveTo(-.18, .76, -.32, .64, -.30, .44);
        g.bezierCurveTo(-.28, .22, .04, .16, .08, -.10);
        g.closePath();
        g.fill();
    }

    private static void lightning(GraphicsContext g, Ink ink) {
        SkyboundArt.polygon(g, ink.main, .26, -.90, -.52, .12, -.06, .12, -.24, .90, .54, -.20, .08, -.20);
        if (!ink.simple) {
            SkyboundArt.polygon(g, ink.shade.interpolate(ink.main, .45), .54, -.20, .08, -.20, -.06, .12, -.24, .90);
            SkyboundArt.polygon(g, ink.main, .40, -.13, .13, -.13, .00, .19, -.10, .58);
        }
    }

    private static void wings(GraphicsContext g, Ink ink) {
        for (int side = -1; side <= 1; side += 2) {
            g.save();
            g.scale(side, 1);
            g.setFill(ink.main);
            g.beginPath(); // the front edge up to the tip, then back along the ends of the feathers
            g.moveTo(.07, .42);
            g.lineTo(.07, .02);
            g.bezierCurveTo(.16, -.40, .46, -.62, .92, -.58);
            for (double[] p : FEATHER_ENDS) {
                g.quadraticCurveTo(p[0], p[1], p[2], p[3]);
                g.lineTo(p[4], p[5]);
            }
            g.quadraticCurveTo(.36, .58, .07, .42);
            g.closePath();
            g.fill();
            if (!ink.simple) {
                for (double[] p : FEATHER_ENDS) { // the feathers part from there to the shoulder
                    line(g, ink.shade, .04, p[2], p[3], .20 + p[2] * .25, p[3] * .55 + .02);
                }
                line(g, ink.shade, .04, .17, .28, .17, .04, .30, -.18, .50, -.32);
            }
            g.restore();
        }
    }

    /** For every feather of the right wing: the bend of its lower edge, the gap beside it, the next one's end. */
    private static final double[][] FEATHER_ENDS = {{.86, -.28, .60, -.22, .88, -.18}, {.78, .06, .50, .06, .74, .14},
        {.62, .32, .38, .30, .54, .42}};

    private static void eye(GraphicsContext g, Ink ink) {
        g.setFill(ink.main);
        g.beginPath(); // the corner at the beak hangs lower
        g.moveTo(-.88, .30);
        g.quadraticCurveTo(-.30, -.54, .86, -.24);
        g.quadraticCurveTo(.58, .64, -.12, .58);
        g.quadraticCurveTo(-.56, .54, -.88, .30);
        g.closePath();
        g.fill();
        line(g, ink.main, ink.simple ? .19 : .15, -.80, -.16, -.24, -.60, .78, -.58); // the stern brow
        if (ink.simple) {
            SkyboundArt.disk(g, .08, .08, .29, NIGHT);
        } else {
            SkyboundArt.disk(g, .08, .08, .37, ink.shade);
            SkyboundArt.disk(g, .08, .08, .30, Color.web("#FFA437"));
            SkyboundArt.disk(g, .08, .08, .19, NIGHT);
            SkyboundArt.disk(g, .00, -.02, .07, ink.light);
        }
    }

    private static void crown(GraphicsContext g, Ink ink) {
        SkyboundArt.polygon(g, ink.main, -.58, .56, -.76, -.34, -.34, .02, 0, -.62, .34, .02, .76, -.34, .58, .56);
        double r = ink.simple ? .15 : .12;
        SkyboundArt.disk(g, -.76, -.38, r, ink.light);
        SkyboundArt.disk(g, 0, -.68, r, ink.light);
        SkyboundArt.disk(g, .76, -.38, r, ink.light);
        if (!ink.simple) {
            SkyboundArt.polygon(g, ink.shade, -.62, .36, .62, .36, .58, .58, -.58, .58);
            SkyboundArt.disk(g, 0, .47, .07, ink.light);
            SkyboundArt.disk(g, -.32, .47, .05, ink.main);
            SkyboundArt.disk(g, .32, .47, .05, ink.main);
            g.setStroke(ink.light);
            g.setLineWidth(.05);
            g.strokeArc(-.60, -.02, 1.2, .40, 200, 140, ArcType.OPEN);
        } else {
            line(g, ink.shade, .09, -.52, .33, .52, .33);
        }
    }
}
