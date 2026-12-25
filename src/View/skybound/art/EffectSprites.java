package View.skybound.art;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.Map;

/** The small pictures {@link EffectArt} is put together from. Each is made once in each colour, then only placed. */
final class EffectSprites {

    /** All point to the right (their tip or head), except the curtain, which hangs down. */
    enum Pic { GLOW, GRAIN, STREAK, STAR, SHARD, EMBER, FEATHER, BOLT, ARC, FLAME, CURTAIN, PHOENIX }

    private record Key(Pic pic, Color tint) { }

    /** Enough for every effect in the colours of four players. */
    static final int MOST = 90;
    private static final Map<Key, Image> MADE = new HashMap<>();

    /** The jagged lines of a big bolt and of a small one: x, y, x, y ... from its foot to its end. */
    private static final double[][] BOLT = {{-0.96, 0, -0.62, 0.2, -0.5, -0.1, -0.08, 0.16, 0.06, -0.2, 0.5, 0.1, 0.96, -0.06},
        {-0.5, -0.1, -0.26, -0.44, 0.02, -0.5}, {0.06, -0.2, 0.3, -0.52, 0.55, -0.56}};
    private static final double[][] ARC = {{-0.92, 0.05, -0.45, -0.3, -0.2, 0.24, 0.25, -0.2, 0.45, 0.16, 0.92, -0.05}};

    private EffectSprites() {
    }

    static Image of(Pic pic, Color tint) {
        Key key = new Key(pic, tint);
        Image had = MADE.get(key);
        if (had == null) {
            if (MADE.size() >= MOST) {
                MADE.clear();
            }
            had = make(pic, tint);
            MADE.put(key, had);
        }
        return had;
    }

    private static Image make(Pic pic, Color tint) {
        return switch (pic) {
            case GLOW -> picture(64, 64, (u, v) -> {
                double in = Math.max(0, 1 - u * u - v * v);
                return argb(tint.interpolate(Color.WHITE, 0.45 * in * in * in), in * in);
            });
            case GRAIN -> picture(32, 32, (u, v) -> {
                double r = Math.hypot(u, v);
                return argb(rim(tint).interpolate(tint.interpolate(Color.WHITE, 0.5), 1 - smooth(0.4, 0.9, r)),
                        1 - smooth(0.72, 1, r));
            });
            case STREAK -> picture(96, 32, (u, v) -> {
                double k = (u + 1) / 2;
                double wide = 0.12 + 0.75 * k * k;
                double end = 1 - smooth(0.86, 1, k);
                double off = Math.abs(v) / wide;
                double ink = Math.max(0, 1 - off * off) * end * k;
                return argb(tint.interpolate(Color.WHITE, 0.85 * smooth(0.55, 0.95, k) * (1 - off * off)), ink);
            });
            case STAR -> star(tint);
            case SHARD -> shard(tint);
            case EMBER -> picture(48, 48, (u, v) -> {
                double r = Math.hypot(u, v * 1.35) * (1 + 0.07 * Math.sin(5 * Math.atan2(v, u) + 1));
                Color c = Color.web("#B3260B").interpolate(tint, 1 - smooth(0.45, 0.72, r))
                        .interpolate(Color.web("#FFF3B8"), 1 - smooth(0, 0.42, r));
                return argb(c, 1 - smooth(0.55, 0.98, r));
            });
            case FEATHER -> feather(tint);
            case BOLT -> bolt(192, tint, BOLT, 0.034);
            case ARC -> bolt(96, tint, ARC, 0.06);
            case FLAME -> flame(tint);
            case CURTAIN -> picture(24, 192, (u, v) -> {
                double k = (v + 1) / 2;
                double across = Math.max(0, 1 - u * u);
                double hang = Math.pow(k, 1.7) * (1 - smooth(0.9, 1, k));
                Color c = Color.web("#8D6BFF").interpolate(tint, smooth(0.2, 0.72, k))
                        .interpolate(Color.web("#EFFFF6"), 0.6 * smooth(0.74, 0.92, k));
                return argb(c, across * across * hang);
            });
            case PHOENIX -> phoenix(tint);
        };
    }

    private static Color rim(Color c) {
        return c.interpolate(Color.web("#2A1A10"), 0.55);
    }

    /** A five-pointed star, each ray half in light and half in shade. */
    private static Image star(Color tint) {
        Color dark = rim(tint);
        Color light = tint.interpolate(Color.WHITE, 0.6);
        return picture(96, 96, (u, v) -> {
            double turn = Math.atan2(v, u) / (2 * Math.PI) * 5;
            double off = turn - Math.round(turn); // -0.5 to 0.5 around the nearest ray
            double r = Math.hypot(u, v);
            double a = Math.abs(off) * 2 * Math.PI / 5;
            // the edge is the straight line from a tip (1, 0) to the notch beside it
            double nx = 0.42 * Math.cos(Math.PI / 5);
            double ny = 0.42 * Math.sin(Math.PI / 5);
            double edge = 0.94 * ny / (Math.sin(a) * (1 - nx) + Math.cos(a) * ny);
            double gap = edge - r;
            Color c = (off < 0 ? light : tint).interpolate(dark, 1 - smooth(0.03, 0.09, gap));
            return argb(c, smooth(-0.01, 0.025, gap));
        });
    }

    /** A long crystal with a bright ridge, a pale side and a deeper one. */
    private static Image shard(Color tint) {
        Color deep = Color.web("#2F6FB0");
        Color light = Color.web("#F4FDFF");
        return picture(128, 128, (u, v) -> {
            double wide = u < -0.35 ? 0.3 * (u + 0.95) / 0.6 : 0.3 * (0.96 - u) / 1.31;
            double gap = wide - Math.abs(v);
            boolean upper = v < 0.09 * (u + 0.35);
            Color c = (upper ? light : tint).interpolate(deep, upper ? 0.1 : 0.12 + 0.3 * Math.max(0, v / 0.3));
            if (Math.abs(v - 0.09 * (u + 0.35)) < 0.022 || Math.abs(u + 0.35 + Math.abs(v) * 0.5) < 0.02) {
                c = Color.WHITE;
            }
            return argb(c.interpolate(deep, 1 - smooth(0.012, 0.05, gap)), smooth(-0.005, 0.02, gap));
        });
    }

    /** From its quill at the left to its tip at the right, slightly bent, with a gap here and there. */
    private static Image feather(Color tint) {
        Color dark = tint.interpolate(Color.web("#1C1208"), 0.55);
        Color light = tint.interpolate(Color.WHITE, 0.72);
        return picture(128, 128, (u, v) -> {
            double mid = v - 0.2 * (1 - u * u) + 0.06;
            double side = Math.abs(mid);
            double k = (u + 0.6) / 1.54;
            // narrow and downy below, broad above, with a blunt tip
            double wide = k <= 0 || k >= 1 ? 0 : 0.36 * Math.pow(k, 0.55) * Math.sqrt(1 - Math.pow(k, 5));
            double barb = 0.5 + 0.5 * Math.sin((u - side * 1.1) * 38);
            double vane = wide <= 0 ? 0 : 1 - smooth(wide - 0.04, wide, side + (k < 0.25 ? 0.1 : 0.03) * barb
                    + (Math.abs(k - 0.62) < 0.02 && mid > 0 ? 0.2 * side : 0));
            double shaft = u < -0.95 || u > 0.8 ? 0 : 1 - smooth(0.012, 0.036, side);
            double at = wide <= 0 ? 1 : Math.min(1, side / wide);
            Color c = tint.interpolate(dark, 0.95 * at * at * at + 0.16 * barb)
                    .interpolate(light, Math.max(0.9 * shaft, mid < 0 ? 0.42 * (1 - at) : 0.12 * (1 - at)));
            return argb(c, Math.max(vane, shaft));
        });
    }

    /** A white line in its colour, with a soft edge that shows on bright stone too. */
    private static Image bolt(int size, Color tint, double[][] lines, double thick) {
        Color deep = tint.interpolate(Color.web("#1B1050"), 0.55);
        return picture(size, size, (u, v) -> {
            double near = 9;
            for (int l = 0; l < lines.length; l++) {
                double[] p = lines[l];
                for (int i = 0; i + 3 < p.length; i += 2) {
                    double thin = l == 0 ? 1 - 0.45 * (i / (double) p.length) : 0.55;
                    near = Math.min(near, toLine(u, v, p[i], p[i + 1], p[i + 2], p[i + 3]) / (thick * thin));
                }
            }
            Color c = Color.WHITE.interpolate(tint, smooth(0.7, 1.4, near)).interpolate(deep, smooth(1.6, 3, near));
            return argb(c, near < 1.6 ? 1 : 0.75 * Math.exp(-(near - 1.6) / 1.7) * (1 - smooth(0.9, 1, Math.max(
                    Math.abs(u), Math.abs(v)))));
        });
    }

    /** A feather of fire: nearly white along its quill, its edge licking like flames. */
    private static Image flame(Color tint) {
        return picture(256, 96, (u, v) -> {
            double k = (u + 1) / 2;
            double mid = v - 0.22 * Math.sin(Math.PI * k) * k;
            double side = Math.abs(mid);
            // barbs of fire that lean towards the tip, longer in the outer half
            double turn = k * 7 - side * 1.8 + (mid < 0 ? 0.4 : 0);
            double saw = turn - Math.floor(turn);
            double lick = 0.13 * Math.sin(Math.PI * k) * smooth(0.25, 0.6, k) * (smooth(0, 0.75, saw)
                    - smooth(0.75, 1, saw));
            double wide = 0.5 * Math.pow(Math.max(0, Math.sin(Math.PI * Math.pow(k, 0.9))), 0.75) * (1.08 - 0.3 * k)
                    + lick;
            double at = wide <= 0.02 ? 2 : side / wide;
            Color c = Color.web("#FFF2B0").interpolate(Color.web("#FFC02E"), smooth(0, 0.3, at + 0.35 * k))
                    .interpolate(tint, smooth(0.25, 0.75, at + 0.3 * k * k))
                    .interpolate(Color.web("#A81E0C"), smooth(0.62, 1.02, at));
            return argb(c, (1 - smooth(0.68, 1.02, at)) * smooth(0, 0.05, k) * (1 - 0.35 * smooth(0.75, 1, k)));
        });
    }

    /** Body, neck and head of the phoenix, looking to the right; the wings and the tail are feathers of fire. */
    private static Image phoenix(Color tint) {
        // circles along the body: x, y, radius
        double[][] body = {{0, 0.86, 0.05}, {0, 0.55, 0.2}, {0, 0.25, 0.27}, {-0.02, -0.02, 0.21}, {-0.05, -0.27, 0.12},
            {-0.03, -0.5, 0.095}, {0.05, -0.65, 0.12}, {0.13, -0.68, 0.085}};
        return picture(256, 256, (u, v) -> {
            double in = -9;
            for (int i = 0; i + 1 < body.length; i++) {
                double[] a = body[i];
                double[] b = body[i + 1];
                double k = along(u, v, a[0], a[1], b[0], b[1]);
                double r = a[2] + (b[2] - a[2]) * k;
                in = Math.max(in, r - Math.hypot(u - a[0] - (b[0] - a[0]) * k, v - a[1] - (b[1] - a[1]) * k));
            }
            // the hooked beak
            double k = (u - 0.18) / 0.22;
            double beak = k < 0 || k > 1 ? -9 : 0.055 * Math.sqrt(1 - k) - Math.abs(v + 0.675 - 0.075 * k * k);
            if (beak > in && beak > -0.01) {
                return argb(Color.web("#FFE9A8").interpolate(Color.web("#B4570A"), 1 - smooth(0, 0.03, beak)),
                        smooth(-0.01, 0.01, beak));
            }
            double eye = Math.hypot(u - 0.1, v + 0.69);
            if (eye < 0.034) {
                return argb(Color.web("#4A0E05").interpolate(Color.WHITE, 1 - smooth(0.004, 0.012,
                        Math.hypot(u - 0.108, v + 0.7))), 1);
            }
            // small scales of light on the breast
            double scale = v < -0.2 ? 0 : 0.5 + 0.5 * Math.sin(v * 46 + 5 * Math.cos(u * 21));
            Color c = Color.web("#A81E0C").interpolate(tint, smooth(0, 0.05, in))
                    .interpolate(Color.web("#FFC02E"), smooth(0.03, 0.13, in))
                    .interpolate(Color.web("#FFF4C4"), smooth(0.1, 0.24, in) * (1 - 0.45 * scale));
            return argb(c, smooth(-0.01, 0.02, in));
        });
    }

    private static double along(double x, double y, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        return Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
    }

    private static double toLine(double x, double y, double ax, double ay, double bx, double by) {
        double k = along(x, y, ax, ay, bx, by);
        return Math.hypot(x - ax - (bx - ax) * k, y - ay - (by - ay) * k);
    }

    /** What colour a picture has at (u, v), both from -1 to 1. */
    private interface Dot {
        int at(double u, double v);
    }

    private static Image picture(int w, int h, Dot dot) {
        int[] pixels = new int[w * h];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = dot.at((i % w + 0.5) * 2 / w - 1, (i / w + 0.5) * 2 / h - 1);
        }
        WritableImage image = new WritableImage(w, h);
        image.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        return image;
    }

    static double smooth(double from, double to, double x) {
        double k = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    private static int argb(Color c, double alpha) {
        return (int) Math.round(255 * Math.max(0, Math.min(1, alpha))) << 24 | (int) Math.round(255 * c.getRed()) << 16
                | (int) Math.round(255 * c.getGreen()) << 8 | (int) Math.round(255 * c.getBlue());
    }
}
