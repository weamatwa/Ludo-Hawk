package View.skybound.art;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * The small pictures of the trails of Frozen Kingdom, Celestial, Ember Phoenix and Emerald Forest. Each has a dark rim
 * and a light heart, so that it shows on the light stones of the day and on the dark ones of the night.
 */
final class TrailSprites {

    /** Large enough for a big window, small enough that a thin line survives when it is drawn at 20 pixels. */
    private static final int BIG = 64;
    private static final int SMALL = 24;
    /** Points per pixel and direction, for smooth edges. */
    private static final int FINE = 3;

    /** Empty pixels between two pictures of a sheet, so that none shows at its neighbour's edge. */
    private static final int GAP = 2;

    private TrailSprites() {
    }

    /** All pictures of one trail in a single image: the graphics card then draws a full trail in one go. */
    record Sheet(Image image, int[] left, int[] size) {

        /** Draws picture {@code k} into the square with its middle at (x, y). */
        void draw(GraphicsContext g, int k, double x, double y, double half) {
            g.drawImage(image, left[k], 0, size[k], size[k], x - half, y - half, 2 * half, 2 * half);
        }
    }

    private static Sheet sheet(Image... pictures) {
        int[] left = new int[pictures.length];
        int[] size = new int[pictures.length];
        int wide = 0;
        for (int i = 0; i < pictures.length; i++) {
            left[i] = wide;
            size[i] = (int) pictures[i].getWidth();
            wide += size[i] + GAP;
        }
        WritableImage all = new WritableImage(wide, BIG);
        for (int i = 0; i < pictures.length; i++) {
            all.getPixelWriter().setPixels(left[i], 0, size[i], size[i], pictures[i].getPixelReader(), 0, 0);
        }
        return new Sheet(all, left, size);
    }

    /** What colour a picture has at (u, v), both from -1 to 1; null is empty. */
    private interface Ink {
        Color at(double u, double v);
    }

    private static Image picture(int size, Ink ink) {
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) {
            double red = 0;
            double green = 0;
            double blue = 0;
            double sum = 0;
            for (int k = 0; k < FINE * FINE; k++) {
                Color c = ink.at((i % size + (k % FINE + 0.5) / FINE) * 2 / size - 1,
                        (i / size + (k / FINE + 0.5) / FINE) * 2 / size - 1);
                if (c != null) {
                    red += c.getRed() * c.getOpacity();
                    green += c.getGreen() * c.getOpacity();
                    blue += c.getBlue() * c.getOpacity();
                    sum += c.getOpacity();
                }
            }
            if (sum > 0) {
                pixels[i] = (int) Math.round(255 * sum / (FINE * FINE)) << 24 | (int) Math.round(255 * red / sum) << 16
                        | (int) Math.round(255 * green / sum) << 8 | (int) Math.round(255 * blue / sum);
            }
        }
        WritableImage image = new WritableImage(size, size);
        image.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbInstance(), pixels, 0, size);
        return image;
    }

    // ---- ice -------------------------------------------------------------------------------------------------------

    /** Two snowflakes with six arms (one with twigs, one with a plate in the middle), then a splinter of frost. */
    static Sheet frost() {
        Color rim = Color.web("#2C6FB0");
        Color ice = Color.web("#F2FBFF");
        return sheet(
            picture(BIG, (u, v) -> rimmed(flake(u, v, false), 0.09, rim, ice)),
            picture(BIG, (u, v) -> rimmed(flake(u, v, true), 0.09, rim, ice)),
            picture(SMALL, (u, v) -> {
                double d = Math.abs(u) / 0.5 + Math.abs(v) / 0.95 - 1;
                return rimmed(d * 0.45 + 0.24, 0.24, rim, u < 0 ? ice : Color.web("#A9DCF8"));
            }));
    }

    /** How far (u, v) lies from the lines of a snowflake; below 0 on them. */
    private static double flake(double u, double v, boolean plate) {
        double sixth = Math.PI / 3;
        double way = Math.atan2(v, u);
        double off = way - sixth * Math.round(way / sixth);
        double r = Math.hypot(u, v);
        double x = r * Math.cos(off);
        double y = Math.abs(r * Math.sin(off));
        double half = 0.055;
        double arm = line(x, y, 0, 0, 0.82, 0) - half;
        if (plate) {
            double ring = Math.abs(x - 0.4) - half;
            double tip = Math.hypot(x - 0.76, y) - 0.12;
            return Math.min(arm, Math.min(ring, tip));
        }
        double outer = line(x, y, 0.56, 0, 0.78, 0.2) - half;
        double inner = line(x, y, 0.3, 0, 0.46, 0.15) - half;
        return Math.min(arm, Math.min(outer, inner));
    }

    // ---- stars -----------------------------------------------------------------------------------------------------

    /** A star with four long rays, a grain of silver dust and one of violet dust. */
    static Sheet stars() {
        Color night = Color.web("#3B2A92");
        return sheet(
            picture(BIG, (u, v) -> {
                double long4 = Math.sqrt(Math.abs(u)) + Math.sqrt(Math.abs(v));
                double r = Math.hypot(u, v);
                double body = smooth(1.06, 0.9, long4);
                double rim = smooth(1.22, 1.02, long4) * smooth(1, 0.85, r);
                double glow = 0.5 * Math.pow(Math.max(0, 1 - r / 0.75), 1.5);
                return over(Color.web("#6A55E0"), night, Color.web("#FFFDF0"), glow, rim, body);
            }),
            dust(Color.web("#FDFBFF"), night),
            dust(Color.web("#B79BFF"), night));
    }

    private static Image dust(Color heart, Color rim) {
        return picture(SMALL, (u, v) -> {
            double r = Math.hypot(u, v);
            return ink(rim.interpolate(heart, smooth(0.72, 0.42, r)), smooth(1, 0.7, r));
        });
    }

    // ---- fire ------------------------------------------------------------------------------------------------------

    /** A glowing spark with its tail below, the same gone dull red, and a flake of ash and a soft glow. */
    static Sheet embers() {
        return sheet(
            spark(Color.web("#C22B06"), Color.web("#FF8A1C"), Color.web("#FFF3B0")),
            spark(Color.web("#7A1E0A"), Color.web("#CC441A"), Color.web("#FF9040")),
            picture(SMALL, (u, v) -> {
                double way = Math.atan2(v, u);
                double r = Math.hypot(u, v * 1.35) - 0.12 * Math.sin(3 * way + 1) - 0.07 * Math.sin(5 * way);
                return ink(Color.web("#4B474C").interpolate(Color.web("#B9B3B3"), smooth(0.8, 0.2, r + 0.4 * v)),
                        smooth(0.86, 0.72, r));
            }),
            picture(SMALL, (u, v) -> ink(Color.web("#FF7A1E"), Math.pow(Math.max(0, 1 - Math.hypot(u, v)), 1.4))));
    }

    private static Image spark(Color rim, Color fire, Color heart) {
        return picture(BIG / 2, (u, v) -> {
            // a drop: round above, drawn out to a point below
            double k = (v + 0.9) / 1.8;
            double wide = k <= 0 || k >= 1 ? 0 : 0.62 * Math.sqrt(Math.min(1, k * 4.2)) * Math.pow(1 - k, 0.75);
            if (wide <= 0) {
                return null;
            }
            double in = 1 - Math.abs(u) / wide;
            double hot = smooth(0.2, 0.85, in) * smooth(0.75, 0.35, k);
            return ink(rim.interpolate(fire, smooth(0.05, 0.5, in)).interpolate(heart, hot), smooth(0, 0.22, in));
        });
    }

    // ---- leaves ----------------------------------------------------------------------------------------------------

    /** A pointed leaf and a round one: of each the upper side, then the pale lower side. */
    static Sheet leaves() {
        return sheet(
            leaf(0.42, 0.85, Color.web("#0C5A34"), Color.web("#2FAE5E")),
            leaf(0.42, 0.85, Color.web("#3E7A3C"), Color.web("#B5DD8C")),
            leaf(0.6, 0.62, Color.web("#2C6414"), Color.web("#7CC336")),
            leaf(0.6, 0.62, Color.web("#5C7A2A"), Color.web("#DDE99A")));
    }

    /** From its stalk at the left to its tip at the right, with a rib, veins and a dark edge. */
    private static Image leaf(double wide, double bulge, Color dark, Color green) {
        Color vein = green.interpolate(Color.web("#F6FFD8"), 0.75);
        return picture(BIG, (u, v) -> {
            double bent = v - 0.1 * (1 - u * u);
            double side = Math.abs(bent);
            double k = (u + 0.62) / 1.56;
            double half = k <= 0 || k >= 1 ? 0 : wide * Math.sin(Math.PI * Math.pow(k, bulge)) * (1.12 - 0.35 * k);
            if (side > half) {
                return u > -0.96 && u < -0.4 && side < 0.05 ? dark : null;
            }
            double edge = smooth(0.13, 0.05, half - side);
            double ribs = Math.abs(Math.sin((u - 0.75 * side) * 10.5));
            double line = Math.max(smooth(0.06, 0.03, side), 0.55 * smooth(0.3, 0.1, ribs)) * (1 - edge);
            Color blade = green.interpolate(dark, bent > 0 ? 0.32 : 0);
            return blade.interpolate(dark, edge).interpolate(vein, 0.85 * line);
        });
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    /** Light where {@code d} is below 0, then a rim of the given width. */
    private static Color rimmed(double d, double width, Color rim, Color heart) {
        return d > width ? null : d < 0 ? heart : rim;
    }

    /** Three layers, the last on top. */
    private static Color over(Color a, Color b, Color c, double alphaA, double alphaB, double alphaC) {
        double all = 1 - (1 - alphaA) * (1 - alphaB) * (1 - alphaC);
        if (all <= 0) {
            return null;
        }
        Color low = a.interpolate(b, alphaB / Math.max(1e-6, 1 - (1 - alphaA) * (1 - alphaB)));
        return ink(low.interpolate(c, alphaC / all), all);
    }

    private static Color ink(Color c, double alpha) {
        return alpha <= 0 ? null : Color.color(c.getRed(), c.getGreen(), c.getBlue(), Math.min(1, alpha));
    }

    private static double line(double x, double y, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double k = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
        return Math.hypot(x - ax - k * dx, y - ay - k * dy);
    }

    /** From 0 at {@code from} to 1 at {@code to}, whichever is larger. */
    private static double smooth(double from, double to, double x) {
        double k = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }
}
