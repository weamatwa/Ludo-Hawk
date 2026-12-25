package View.skybound.art.rider;

import java.util.stream.IntStream;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** The colours and the painted pictures of a bird. The main colour is the player's, the others belong to the bird. */
final class Plumage {

    /** The columns of the feather picture. */
    static final int PRIMARY = 0;
    static final int SECONDARY = 1;
    static final int COVERT = 2;
    static final int SMALL = 3;
    static final int TAIL = 4;
    static final int CREST = 5;
    static final int TRAIN = 6;
    static final int DOWN = 7;
    static final int KINDS = 8;

    static final int GOLD = 0xD9A94E;
    private static final int INK = 0x1C1B24;
    private static final int CREAM = 0xFBEBD0;

    private final Rider rider;
    final int own;
    final int light;
    final int deep;
    /** A neighbouring hue, for a shimmer of a second colour. */
    final int shimmer;

    Plumage(Rider rider, Color color) {
        this.rider = rider;
        Color c = color == null ? Color.GRAY : color;
        double h = c.getHue();
        double s = c.getSaturation();
        double b = c.getBrightness();
        boolean red = rider == Rider.CARDINAL;
        own = pack(Color.hsb(h, Math.min(1, s * (red ? 1.16 : 1.02)), Math.min(1, b * (red ? 1.08 : 1.14) + .05)));
        // a light red turns pink; towards orange it stays a red
        light = pack(Color.hsb(red ? h + 9 : h, s * (red ? .95 : .72), Math.min(1, b * 1.25 + (red ? .12 : .20))));
        deep = pack(Color.hsb(h, Math.min(1, s * 1.08), b * .72));
        // a green or blue peacock shines towards blue; a warm one would turn poisonous
        shimmer = pack(Color.hsb(h + (rider == Rider.PEACOCK ? h > 90 && h < 215 ? 26 : 5 : rider == Rider.KINGFISHER ? -16 : 8), s,
                Math.min(1, b * 1.25 + .10)));
    }

    static int pack(Color c) {
        return (int) Math.round(c.getRed() * 255) << 16 | (int) Math.round(c.getGreen() * 255) << 8
                | (int) Math.round(c.getBlue() * 255);
    }

    static Color color(int rgb) {
        return Color.rgb(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255);
    }

    static int mix(int a, int b, double t) {
        double k = V.clamp(t);
        int r = (int) Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k);
        int g = (int) Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
        int l = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return r << 16 | g << 8 | l;
    }

    static int shade(int c, double times) {
        return times <= 1 ? mix(0, c, times) : mix(c, 0xFFFFFF, times - 1);
    }

    int lid() {
        return switch (rider) {
            case PEACOCK -> mix(own, shimmer, .5);
            case HOOPOE -> mix(own, deep, .25);
            case KINGFISHER -> mix(own, shimmer, .5);
            case CARDINAL -> mix(own, light, .15);
        };
    }

    int iris() {
        return switch (rider) {
            case PEACOCK -> 0x8A5A22;
            case HOOPOE -> 0x7A3E1C;
            case KINGFISHER -> 0x5A3A24;
            case CARDINAL -> 0x8C3A16;
        };
    }

    /** The upper beak at its root and tip, then the lower beak. */
    int[] beak() {
        return switch (rider) {
            case PEACOCK -> new int[]{0x8E8A7C, 0xD8CDB0, 0xB5AB92};
            case HOOPOE -> new int[]{0x8C6A55, 0x2E2A30, 0x4A3E3E};
            case KINGFISHER -> new int[]{0x2A2C3A, 0x15161F, 0xE2673A};
            case CARDINAL -> new int[]{0xE85A2C, 0xF98A48, 0xDB4F27};
        };
    }

    int legs() {
        return switch (rider) {
            case PEACOCK -> 0x9A8670;
            case HOOPOE -> 0x8A6F62;
            case KINGFISHER -> 0xE0603A;
            case CARDINAL -> 0xB0604A;
        };
    }

    // ---- body ----------------------------------------------------------------------------------------------------

    /** The colour of the resting skin at a point. */
    int body(BirdShape b, double px, double y, double z) {
        double x = Math.abs(px);
        double front = z - b.middle(Math.min(y, b.head[1]));
        double ex = x - b.eye[0];
        double ey = y - b.eye[1];
        double ez = z - b.eye[2];
        double r = b.eyeRadius;
        double bx = z - b.beak[2];
        double by = y - b.beak[1];
        double nearBeak = Math.sqrt(x * x + by * by + bx * bx);
        int c;
        switch (rider) {
            case PEACOCK -> {
                double up = V.soft(.72, 1.25, y);
                c = mix(own, shimmer, .15 + .55 * up);
                c = mix(c, deep, .55 * V.soft(.75, .42, y));
                c = mix(c, mix(GOLD, own, .35), .75 * V.soft(.02, -.16, front) * V.soft(1.05, .85, y));
                double patch = V.far(ex * .8, ez * .55);
                c = mix(c, 0xFFF9EC, V.soft(1.45 * r, 1.25 * r, V.far(patch, (ey - .95 * r) * 1.5)));
                c = mix(c, 0xFFF9EC, V.soft(1.45 * r, 1.25 * r, V.far(patch, (ey + 1.0 * r) * 1.35)));
                double stripe = Math.abs(ey - .10 * (z - b.eye[2]));
                c = mix(c, INK, V.soft(.42 * r, .28 * r, stripe) * V.soft(-.14, -.08, ez) * V.soft(.0, .02, x));
            }
            case HOOPOE -> {
                c = mix(own, light, .20 + .35 * V.soft(.55, 1.2, y) * V.soft(-.1, .15, front));
                c = mix(c, CREAM, .85 * V.soft(.74, .50, y) * V.soft(-.12, .04, front));
                double bars = Math.sin(y * 52);
                int back = mix(INK, CREAM, V.soft(-.2, .2, bars));
                c = mix(c, back, V.soft(-.09, -.13, front) * V.soft(.92, .84, y));
                c = mix(c, CREAM, .55 * V.soft(1.7 * r, 1.1 * r, V.far(V.far(ex, ey + .9 * r), ez * .7)));
            }
            case KINGFISHER -> {
                int warm = 0xE58A3A;
                double side = Math.atan2(x, front);
                double chestEdge = .95 + .25 * V.soft(.5, .9, y);
                c = mix(own, shimmer, .5 * V.soft(.9, 1.7, y));
                c = mix(c, mix(warm, 0xF6B065, .5 * V.soft(.6, .4, y)), V.soft(chestEdge + .06, chestEdge - .06, side)
                        * V.soft(1.02, .96, y));
                // pale spots over the crown
                double dots = Math.sin(z * 58) * Math.sin(x * 58) * V.soft(1.50, 1.58, y);
                c = mix(c, shade(light, 1.35), .8 * V.soft(.45, .7, dots));
                double chin = V.soft(1.27, 1.22, y + .10 * V.soft(.05, .30, x)) * V.soft(.94, .99, y);
                c = mix(c, 0xFFF8EA, chin * V.soft(1.75, 1.6, side));
                // a warm spot before the eye and a warm cheek behind it
                c = mix(c, warm, V.soft(.10, .075, V.far(V.far(x - .135, y - 1.43), .6 * (z - .36))));
                c = mix(c, warm, V.soft(.125, .10, V.far(.8 * (z - .02), 1.35 * (y - 1.31))) * V.soft(.15, .2, x));
                c = mix(c, 0xFFF8EA, V.soft(.10, .08, V.far(.8 * (z + .14), 1.1 * (y - 1.27))) * V.soft(.12, .17, x));
            }
            case CARDINAL -> {
                c = mix(own, light, .30 * V.soft(.55, 1.1, y) * V.soft(-.05, .2, front));
                c = mix(c, deep, .55 * V.soft(.0, -.2, front));
                double mask = V.far(V.far(x * .82, by * (by < 0 ? .78 : 1.25)), bx * .75);
                c = mix(c, INK, V.soft(.205, .180, mask));
            }
            default -> throw new IllegalStateException();
        }
        // a soft dark ring that frames the eye
        double round = Math.sqrt(ex * ex + ey * ey + ez * ez);
        c = mix(c, mix(INK, deep, .35), .80 * V.soft(1.20 * r, 1.06 * r, round));
        // painted shade: under the body, and the dark corner where the beak starts
        c = shade(c, 1 - .26 * V.soft(.55, .30, y));
        return shade(c, 1 - .30 * V.soft(b.beakWide * 1.5, b.beakWide * .9, nearBeak));
    }

    /** The picture round the skin: colours, with rows of small feathers that lie over each other. */
    Image bodyPicture(BirdShape b, Skin skin) {
        int w = 416;
        int h = 512;
        // the colours change slowly: every second point is enough, and the strength of the grain with them
        int cw = w / 2 + 1;
        int ch = h / 2 + 1;
        int[] base = new int[cw * ch];
        float[] strong = new float[cw * ch];
        IntStream.range(0, ch).parallel().forEach(row -> {
            double[] p = new double[3];
            for (int col = 0; col < cw; col++) {
                skin.place((double) col / (cw - 1), (double) row / (ch - 1), p);
                base[row * cw + col] = body(b, p[0], p[1], p[2]);
                // the feathers fade towards the face and leave the skin round the eye smooth
                double bare = V.soft(1.25, 1.6, V.far(V.far(Math.abs(p[0]) - b.eye[0], p[1] - b.eye[1]),
                        p[2] - b.eye[2]) / b.eyeRadius);
                strong[row * cw + col] = (float) ((1 - .72 * V.soft(b.collar - .1, b.head[1], p[1])) * bare);
            }
        });
        int[] pixels = new int[w * h];
        IntStream.range(0, h).parallel().forEach(row -> {
            double y = (row + .5) / h * (ch - 1);
            int r = Math.min(ch - 2, (int) y);
            for (int col = 0; col < w; col++) {
                double x = (col + .5) / w * (cw - 1);
                int at = r * cw + Math.min(cw - 2, (int) x);
                double fx = x - (int) x;
                int c = mix(mix(base[at], base[at + 1], fx), mix(base[at + cw], base[at + cw + 1], fx), y - r);
                double grain = scale((col + .5) / w, (1 - (row + .5) / h) * skin.length, b.feather);
                pixels[row * w + col] = 0xFF000000 | shade(c, 1 + grain * strong[at]);
            }
        });
        return image(w, h, pixels);
    }

    /** Light and shade of the feather rows, about -0.2 to 0.1. {@code down} is the way from the crown. */
    private static double scale(double u, double down, double size) {
        double step = size * .82;
        int around = 30;
        int first = (int) Math.floor(down / step) - 1;
        for (int row = first; row <= first + 2; row++) {
            double s = (down - row * step) / (step * 1.9);
            if (s < 0 || s > 1) {
                continue;
            }
            double cell = u * around + (row & 1) * .5;
            double t = 2 * (cell - Math.floor(cell)) - 1;
            double past = Math.max(0, (s - .45) / .55);
            double edge = Math.sqrt(Math.max(0, 1 - past * past));
            if (Math.abs(t) > edge) {
                continue;
            }
            double rim = V.soft(.70, 1, Math.max(Math.abs(t) / Math.max(.05, edge) * .95, s));
            double under = V.soft(.66, .40, s);
            // no two feathers are quite alike, and fine barbs run out from the shaft
            double own = .05 * Math.sin(row * 12.99 + Math.floor(cell) * 78.23);
            double barbs = .022 * Math.sin((s * 1.2 - Math.abs(t)) * 26);
            return .075 * rim - .105 * under + own + barbs;
        }
        return -.09;
    }

    // ---- feathers ------------------------------------------------------------------------------------------------

    /** One column for every kind of feather, root at the top, tip at the bottom. */
    Image featherPicture() {
        int w = 72;
        int h = 288;
        int[] pixels = new int[w * KINDS * h];
        IntStream.range(0, h).parallel().forEach(row -> {
            for (int col = 0; col < w * KINDS; col++) {
                double t = 2 * ((col % w + .5) / w - .5) / .92;
                double s = (row + .5) / h;
                int c = feather(col / w, s, Math.max(-1, Math.min(1, t)));
                double barbs = .035 * Math.sin((s + .16 * Math.abs(t)) * 190);
                double shaft = .16 * V.soft(.075, .02, Math.abs(t)) * V.soft(1, .8, s);
                double edge = -.20 * V.soft(.72, 1, Math.abs(t)) + .10 * V.soft(.94, 1, s);
                double root = (col / w == CREST ? -.10 : -.24) * V.soft(.5, 0, s);
                pixels[row * w * KINDS + col] = 0xFF000000 | shade(c, 1 + barbs + shaft + edge + root);
            }
        });
        return image(w * KINDS, h, pixels);
    }

    private int feather(int kind, double s, double t) {
        double a = Math.abs(t);
        return switch (kind) {
            case PRIMARY -> switch (rider) {
                case PEACOCK -> mix(0xB4703A, 0x7A4524, V.soft(.5, 1, s));
                case HOOPOE -> bars(s, 4.6, .02);
                case KINGFISHER -> mix(mix(own, deep, .5), INK, .75 * V.soft(.55, .95, s));
                case CARDINAL -> mix(own, mix(deep, INK, .45), V.soft(.35, .95, s));
            };
            case SECONDARY -> switch (rider) {
                case PEACOCK -> mix(mix(own, deep, .4), GOLD, .85 * V.soft(.86, .93, s));
                case HOOPOE -> bars(s, 3.6, .3);
                case KINGFISHER -> mix(own, shimmer, V.soft(.3, .9, s));
                case CARDINAL -> mix(own, deep, .55 * V.soft(.3, 1, s));
            };
            case COVERT -> switch (rider) {
                case PEACOCK -> mix(mix(own, shimmer, .5), GOLD, .8 * V.soft(.84, .92, s + .06 * a));
                case HOOPOE -> mix(INK, CREAM, V.soft(.70, .76, s));
                case KINGFISHER -> mix(mix(own, shimmer, .55), shade(light, 1.3),
                        .9 * V.soft(.26, .16, V.far(t * .55, (s - .84) * 1.6)));
                case CARDINAL -> mix(own, light, .35 * V.soft(.5, 1, s));
            };
            case SMALL -> switch (rider) {
                case PEACOCK -> mix(shimmer, own, .25);
                case HOOPOE -> mix(own, light, .3);
                case KINGFISHER -> mix(own, shimmer, .35);
                case CARDINAL -> mix(own, light, .18);
            };
            case TAIL -> switch (rider) {
                case PEACOCK -> mix(0x9A5E30, 0x6E3E20, s);
                case HOOPOE -> mix(INK, CREAM, V.soft(.52, .55, s) * V.soft(.74, .71, s));
                case KINGFISHER -> mix(own, shimmer, V.soft(.2, .9, s));
                case CARDINAL -> mix(own, deep, .5 * V.soft(.4, 1, s));
            };
            case CREST -> switch (rider) {
                case PEACOCK -> s < .68 ? mix(INK, own, .35) : mix(shimmer, GOLD, V.soft(.45, .2, V.far(t, (s - .85) * 6.5)));
                case HOOPOE -> mix(mix(mix(own, light, .35), CREAM, .9 * V.soft(.60, .66, s)), INK, V.soft(.74, .765, s));
                case KINGFISHER -> mix(mix(own, shimmer, .4), deep, .6 * V.soft(.6, 1, s));
                case CARDINAL -> mix(own, light, .30 * V.soft(.5, 1, s));
            };
            case TRAIN -> eye(s, t);
            default -> mix(own, light, .5);
        };
    }

    private static int bars(double s, double count, double shift) {
        double wave = Math.sin((s * count + shift) * 2 * Math.PI);
        return mix(INK, CREAM, V.soft(.25, .5, wave));
    }

    /** The eye of a peacock's train: rings of bronze, green and gold round a heart of deep blue. */
    private int eye(double s, double t) {
        double d = V.far(t * .74, (s - .845) * 5.6);
        int c = mix(mix(own, GOLD, .30), mix(own, light, .30), V.soft(.3, .75, s));
        c = mix(c, mix(own, deep, .4), .5 * V.soft(.5, .95, Math.abs(t)));
        c = mix(c, GOLD, V.soft(.72, .68, d));
        c = mix(c, mix(own, shimmer, .5), V.soft(.58, .54, d));
        c = mix(c, 0x35B7C6, V.soft(.44, .40, d));
        return mix(c, 0x1B2468, V.soft(.27, .23, V.far(t * .74, (s - .86) * 5.6)));
    }

    // ---- eye and beak --------------------------------------------------------------------------------------------

    /** The front of the eyeball: its white, or the iris in the middle of the picture. */
    Image eyePicture(boolean coloured) {
        int n = 160;
        int[] pixels = new int[n * n];
        int iris = iris();
        for (int i = 0; i < pixels.length; i++) {
            double x = 2 * (i % n + .5) / n - 1;
            double y = 2 * (i / n + .5) / n - 1;
            double r = V.far(x, y);
            int white = mix(0xFFFFFB, 0xC9CEDC, .55 * V.soft(.75, 1.05, r) + .45 * V.soft(-.1, -.8, y));
            double rays = .10 * Math.sin(Math.atan2(y, x) * 26);
            int c = mix(shade(iris, 1.0 + rays * .5), shade(iris, 1.42), V.soft(-.15, .55, y) * .9);
            c = mix(c, shade(iris, .38), V.soft(.48, .58, r));
            pixels[i] = 0xFF000000 | (coloured ? c : white);
        }
        return image(n, n, pixels);
    }

    /** Left half: the outside, root to tip downwards. Right half: the inside of the mouth. */
    Image beakPicture(boolean upper) {
        int[] c = beak();
        int w = 16;
        int h = 64;
        int[] pixels = new int[w * h];
        for (int i = 0; i < pixels.length; i++) {
            double s = (i / w + .5) / h;
            int out = upper ? mix(c[0], c[1], V.soft(.05, .8, s)) : mix(c[2], shade(c[2], .85), s);
            pixels[i] = 0xFF000000 | (i % w < w / 2 ? out : mix(0xB5404A, 0x7C2A36, s));
        }
        return image(w, h, pixels);
    }

    private static Image image(int w, int h, int[] pixels) {
        WritableImage out = new WritableImage(w, h);
        out.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        return out;
    }
}
