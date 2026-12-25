package View.skybound.art;

import java.util.List;
import java.util.stream.IntStream;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import static View.skybound.art.SkyboundArt.CREAM;
import static View.skybound.art.SkyboundArt.DARK;
import static View.skybound.art.SkyboundArt.WHITE;
import static View.skybound.art.SkyboundArt.disk;
import static View.skybound.art.SkyboundArt.fade;
import static View.skybound.art.SkyboundArt.gradient;
import static View.skybound.art.SkyboundArt.hex;
import static View.skybound.art.SkyboundArt.polygon;
import static java.lang.Math.PI;
import static java.lang.Math.cos;
import static java.lang.Math.exp;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.sin;

/** What a board theme adds to the sky (far islands, peaks, northern lights, stars), and its small picture. */
public final class ThemeArt {

    /** The usual look, only for its small picture: the game paints it as always, without a scenery. */
    private static final Scenery USUAL = new Scenery("", false,
            new Scenery.Sky(List.of(hex("6394BE"), hex("FFF3DA"), hex("7798B8")), hex("FFFEFB"), hex("93AECB"), .84,
                    CREAM, .93, .8, .2, List.of(), List.of(), WHITE, WHITE),
            new Scenery.Land(hex("FFF7EA"), 0, hex("DCC5A2"), List.of(hex("3C3636"), hex("B79B7C")),
                    List.of(hex("3F6A2A"), hex("9CC860")), 0, List.of(hex("7FC4EE"), hex("E8F8FF")), hex("8FC05C")),
            null);

    private ThemeArt() {
    }

    // ---- the sky -------------------------------------------------------------------------------------------------

    /** The still sky of a theme, in {@code colors} from top to bottom. */
    static void sky(GraphicsContext g, double w, double h, Scenery s, List<Color> colors, boolean evening,
                    Image glow) {
        g.setFill(gradient(0, 0, 0, 1, colors.toArray(Color[]::new)));
        g.fillRect(0, 0, w, h);
        boolean stars = s.theme().equals("stars");
        boolean frost = s.theme().equals("frost");
        if (stars || s.night()) {
            stars(g, w, h, stars ? 420 : 200, (stars ? 1 : .6) * (evening ? .7 : 1), s.night());
        }
        if (stars || frost) {
            g.setImageSmoothing(true);
            g.drawImage(glow, 0, 0, w, h);
        }
        double x = w * s.sky().x();
        double y = h * s.sky().y();
        light(g, x, y, h * (s.theme().equals("sunset") ? .72 : .42), fade(s.sky().glow(), s.sky().glowShare()));
        if (s.theme().equals("sunset") && s.night()) {
            // the sun is down: only its light is left, and a thin moon stands where the moon always is
            moon(g, w * .055, h * .07, h * .034, colors.get(0));
        } else if (stars) {
            moon(g, x, y, h * .044, colors.get(0));
        } else {
            disk(g, x, y, h * (s.theme().equals("sunset") ? .062 : .036), fade(CREAM.interpolate(WHITE, .4), .92));
        }
        switch (s.theme()) {
        case "frost" -> {
            ridge(g, w, h, .345, .15, 3, s.night() ? hex("2C4C68") : hex("D4E3F0"), s.night() ? hex("4E7690") : WHITE);
            ridge(g, w, h, .44, .12, 11, s.night() ? hex("1B3550") : hex("BCD2E5"), s.night() ? hex("3E647E") : WHITE);
        }
        case "sunset" -> {
            Color far = s.night() ? hex("3A2444") : hex("C98F9C");
            for (double[] at : new double[][]{{.205, .115, .030}, {.735, .15, .022}, {.62, .085, .013}, {.93, .60, .034}}) {
                farIsland(g, w * at[0], h * at[1], w * at[2], far.interpolate(colors.get(1), .45));
            }
        }
        default -> {
            if (!evening) {
                double k = s.night() ? .5 : .8;
                line(g, w, h, k, 256, 136, 332, 176, 419, 89, 491, 126, 552, 63);
                line(g, w, h, k, 1440, 332, 1520, 275, 1600, 312, 1710, 284, 1830, 354);
                line(g, w, h, k, 690, 70, 780, 118, 880, 84, 965, 140, 1060, 100);
            }
        }
        }
    }

    private static double hash(int i, int k) {
        double v = sin(i * 127.1 + k * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static void stars(GraphicsContext g, double w, double h, int count, double share, boolean night) {
        java.util.Random random = new java.util.Random(77);
        for (int i = 0; i < count; i++) {
            double x = random.nextDouble() * w;
            double y = random.nextDouble() * random.nextDouble() * h * .9;
            double big = random.nextDouble();
            double r = h * (.0007 + .0013 * big * big * big);
            g.setFill(fade(i % 7 == 0 ? hex("FFE2B0") : i % 5 == 0 ? hex("BFD4FF") : WHITE,
                    share * (night ? .35 + .65 * big : .5 + .5 * big)));
            g.fillOval(x - r, y - r, 2 * r, 2 * r);
            if (i % 40 == 0) {
                sparkle(g, x, y, h * .008, share * (night ? .8 : .95));
            }
        }
    }

    /** A star with four thin rays. */
    private static void sparkle(GraphicsContext g, double x, double y, double r, double alpha) {
        double s = r * .1;
        polygon(g, fade(WHITE, min(1, alpha)), x, y - r, x + s, y - s, x + r, y, x + s, y + s, x, y + r, x - s, y + s,
                x - r, y, x - s, y - s);
    }

    /** A thin line of stars; the points are places on a picture of 1920 x 1080. */
    private static void line(GraphicsContext g, double w, double h, double alpha, double... p) {
        double a = w / 1920;
        double b = h / 1080;
        g.setLineWidth(max(.8, b));
        for (int i = 0; i < p.length; i += 2) {
            if (i > 0) {
                g.setStroke(fade(WHITE, .45 * alpha));
                g.strokeLine(p[i - 2] * a, p[i - 1] * b, p[i] * a, p[i + 1] * b);
            }
            sparkle(g, p[i] * a, p[i + 1] * b, 8 * b, alpha);
            disk(g, p[i] * a, p[i + 1] * b, 2 * b, fade(WHITE, min(1, alpha * 1.3)));
        }
    }

    /** Northern lights, or the band of the Milky Way: soft, so a small picture is enough. */
    static Image glow(Scenery s) {
        int w = 384;
        int h = 216;
        int[] pixels = new int[w * h];
        boolean frost = s.theme().equals("frost");
        IntStream.range(0, h).parallel().forEach(j -> {
            double v = (j + .5) / h;
            for (int i = 0; i < w; i++) {
                double u = (i + .5) / w;
                double a;
                Color c;
                if (frost) {
                    a = 0;
                    double tall = 0;
                    for (int k = 0; k < 2; k++) {
                        // a curtain: a sharp lower edge that winds, fading upward, with fine folds in it
                        double edge = .30 - .09 * k + .055 * sin(u * 7 + k * 2.1) + .025 * sin(u * 17 + k);
                        double up = (edge - v) / (.24 + .05 * sin(u * 5 + k));
                        double folds = .55 + .45 * IslandTextures.noise(u * 60 + 4 * sin(u * 9), k, 256);
                        double here = up < 0 ? exp(up * 40) : max(0, 1 - up) * (1 - up);
                        a += here * folds * (k == 0 ? 1 : .7);
                        tall = max(tall, up);
                    }
                    c = hex("5FE8B0").interpolate(hex("A78CFF"), max(0, min(1, tall)));
                    a = min(1, a) * (s.night() ? .40 : .20) * min(1, 6 * u) * min(1, 6 * (1 - u));
                } else {
                    double d = (v - (.62 - .55 * u)) / .17; // the band rises to the right
                    double cloud = .5 + .5 * IslandTextures.noise(u * 22, v * 14, 64)
                            + .3 * IslandTextures.noise(u * 60, v * 36, 128);
                    a = exp(-d * d) * max(0, cloud) * (s.night() ? .34 : .42);
                    c = hex("8C7CE8").interpolate(hex("F0D8FF"), max(0, min(1, cloud * exp(-3 * d * d))));
                }
                pixels[j * w + i] = argb(c, a);
            }
        });
        return image(pixels, w, h);
    }

    /** A chain of far peaks with snow on the side of the light, from {@code top} of the height down. */
    private static void ridge(GraphicsContext g, double w, double h, double top, double tall, int seed, Color rock,
                              Color snow) {
        int n = 15;
        double[] x = new double[n + 1];
        double[] y = new double[n + 1];
        java.util.Random random = new java.util.Random(seed);
        for (int i = 0; i <= n; i++) {
            x[i] = w * ((i - .5 + .5 * random.nextDouble()) / (n - 1.0));
            y[i] = h * (top + (i % 2 == 0 ? tall * (.62 + .3 * random.nextDouble()) : tall * .42 * random.nextDouble()));
        }
        double foot = h * (top + 1.5 * tall);
        // the whole range as one shape that melts into the haze below, so no seam shows
        double[] px = java.util.Arrays.copyOf(x, n + 3);
        double[] py = java.util.Arrays.copyOf(y, n + 3);
        px[n + 1] = x[n];
        px[n + 2] = x[0];
        py[n + 1] = foot;
        py[n + 2] = foot;
        g.setFill(haze(h * top, foot, rock));
        g.fillPolygon(px, py, n + 3);
        for (int i = 1; i < n; i += 2) {
            double valley = min(foot, max(y[i - 1], y[i + 1]) + .1 * h * tall);
            g.setFill(haze(h * top, valley, rock.interpolate(snow, .4)));
            g.fillPolygon(new double[]{x[i], x[i - 1], x[i - 1] + .75 * (x[i] - x[i - 1]), x[i]},
                    new double[]{y[i], y[i - 1], valley, y[i] + .45 * (valley - y[i])}, 4);
            // the snow line is ragged
            double a = (y[i + 1] - y[i]) * .55;
            double b = (y[i - 1] - y[i]) * .7;
            double r = (x[i + 1] - x[i]) * .55;
            double l = (x[i] - x[i - 1]) * .7;
            polygon(g, fade(snow, .92), x[i], y[i], x[i] + r, y[i] + a, x[i] + r * .62, y[i] + a * .9, x[i] + r * .45,
                    y[i] + a * 1.25, x[i] + r * .2, y[i] + a * .8, x[i], y[i] + a * 1.35, x[i] - l * .3, y[i] + b * .85,
                    x[i] - l * .5, y[i] + b * 1.2, x[i] - l * .75, y[i] + b * .9, x[i] - l, y[i] + b);
        }
    }

    private static LinearGradient haze(double from, double to, Color c) {
        return new LinearGradient(0, from, 0, to, false, CycleMethod.NO_CYCLE, new Stop(0, c), new Stop(1, fade(c, 0)));
    }

    /** A small island far away in the haze. */
    private static void farIsland(GraphicsContext g, double x, double y, double r, Color c) {
        java.util.Random random = new java.util.Random((long) (r * 7));
        g.setFill(gradient(0, 0, 0, 1, c, fade(c, .25)));
        g.beginPath();
        g.moveTo(x - r, y);
        g.bezierCurveTo(x - .7 * r, y - .42 * r, x - .1 * r, y - .4 * r, x + .15 * r, y - .16 * r);
        g.quadraticCurveTo(x + .6 * r, y - .2 * r, x + r, y);
        for (int i = 1; i < 10; i++) {
            double u = 1 - i / 5.0;
            g.lineTo(x + r * u * .94, y + r * (.16 + .85 * Math.pow(1 - u * u, 1.6) * (.75 + .4 * random.nextDouble())));
        }
        g.closePath();
        g.fill();
    }

    private static void light(GraphicsContext g, double x, double y, double r, Color c) {
        disk(g, x, y, r, new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE, new Stop(0, c),
                new Stop(.4, fade(c, c.getOpacity() * .36)), new Stop(1, fade(c, 0))));
    }

    /** A crescent; {@code dark} is the sky behind it. */
    private static void moon(GraphicsContext g, double x, double y, double r, Color dark) {
        disk(g, x, y, r, fade(dark.interpolate(CREAM, .22), .5));
        g.setFill(fade(CREAM, .95));
        g.beginPath();
        for (int i = 0; i <= 40; i++) {
            double a = -PI / 2 + PI * i / 40;
            g.lineTo(x + r * cos(a), y + r * sin(a));
        }
        for (int i = 40; i >= 0; i--) {
            double a = -PI / 2 + PI * i / 40;
            g.lineTo(x + r * .45 * cos(a), y + r * sin(a));
        }
        g.closePath();
        g.fill();
    }

    /** The small things that move in the sky: snow, falling stars, or warm dust in the light. A few dozen at most. */
    static void details(GraphicsContext g, double w, double h, double time, Scenery s) {
        boolean frost = s.theme().equals("frost");
        if (s.theme().equals("stars")) {
            for (int i = 0; i < 14; i++) {
                double pulse = max(0, sin(time * (.5 + .3 * hash(i, 1)) + i * 2.1));
                sparkle(g, w * hash(i, 2), h * .62 * hash(i, 3) * hash(i, 4), h * (.006 + .008 * hash(i, 5)),
                        .9 * pulse * pulse);
            }
            double turn = time / 9;
            double k = (turn - Math.floor(turn)) * 9 / .9; // one falls every nine seconds
            if (k < 1) {
                int n = (int) Math.floor(turn) & 1023;
                double x = w * (.1 + .7 * hash(n, 6) + .16 * k);
                double y = h * (.04 + .16 * hash(n, 7) + .13 * k);
                g.setStroke(gradient(0, 0, 1, 1, fade(WHITE, 0), fade(WHITE, .9 * sin(PI * k))));
                g.setLineWidth(max(1, h * .002));
                g.strokeLine(x - w * .05, y - h * .04, x, y);
            }
            return;
        }
        Color c = frost ? s.night() ? hex("DCEEFF") : WHITE : s.sky().glow().interpolate(CREAM, .4);
        int count = frost ? 48 : 18;
        for (int i = 0; i < count; i++) {
            double near = hash(i, 8);
            double fall = frost ? .022 + .035 * near : -.006 - .008 * near;
            double y = hash(i, 9) + time * fall;
            y -= Math.floor(y);
            double x = hash(i, 10) + .012 * sin(time * (.4 + .3 * near) + i) + time * .004;
            x -= Math.floor(x);
            double r = h * (frost ? .0012 + .0028 * near : .0012 + .0016 * near);
            g.setFill(fade(c, (.35 + .5 * near) * min(1, 8 * min(y, 1 - y))));
            g.fillOval(x * w - r, y * h - r, 2 * r, 2 * r);
        }
    }

    // ---- pictures by the pixel -----------------------------------------------------------------------------------

    private static int argb(Color c, double a) {
        return (int) (a * 255) << 24 | (int) (c.getRed() * 255) << 16 | (int) (c.getGreen() * 255) << 8
                | (int) (c.getBlue() * 255);
    }

    private static Image image(int[] pixels, int w, int h) {
        WritableImage image = new WritableImage(w, h);
        image.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        return image;
    }

    /** The same picture with its dark parts in the first colour and its bright parts in the second. */
    static Image recolour(Image from, List<Color> to, double gain) {
        int w = (int) from.getWidth();
        int h = (int) from.getHeight();
        int[] pixels = new int[w * h];
        from.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        int[] table = new int[256];
        for (int i = 0; i < 256; i++) {
            table[i] = argb(to.get(0).interpolate(to.get(1), min(1, i / 255.0 * gain)), 0);
        }
        IntStream.range(0, pixels.length).parallel().forEach(i -> {
            int p = pixels[i];
            pixels[i] = p & 0xff000000
                    | table[(77 * (p >> 16 & 255) + 150 * (p >> 8 & 255) + 29 * (p & 255)) >> 8];
        });
        return image(pixels, w, h);
    }

    /** The soft lights of the small pictures, each 384 x 216. */
    private static final java.util.Map<String, Image> previewGlow = new java.util.concurrent.ConcurrentHashMap<>();

    // ---- the small picture for the store -------------------------------------------------------------------------

    /**
     * An island under the sky of {@code theme}, filling {@code w} x {@code h} from the corner of the context. Cheap
     * enough to paint while scrolling. "" and unknown names show the usual look.
     */
    public static void preview(GraphicsContext g, String theme, double w, double h) {
        Scenery s = Scenery.of(theme, "stars".equals(theme)); // Starlit Isles is best known by its night
        s = s == null ? USUAL : s;
        Scenery shown = s;
        g.save();
        g.beginPath();
        g.rect(0, 0, w, h);
        g.clip();
        if (s == USUAL) {
            g.setFill(gradient(0, 0, 0, 1, s.sky().colors().toArray(Color[]::new)));
            g.fillRect(0, 0, w, h);
            light(g, w * .8, h * .2, h * .5, fade(CREAM, .9));
            disk(g, w * .8, h * .2, h * .06, CREAM);
        } else {
            sky(g, w, h, s, s.sky().colors(), true, previewGlow.computeIfAbsent(s.theme(), t -> glow(shown)));
        }
        double k = min(w / 300, h / 190);
        puffs(g, w, h, s, .80, 5, .55);
        g.translate(w / 2, h * .47);
        g.scale(k, k);
        g.save();
        g.translate(-104, 14);
        g.scale(.3, .3);
        island(g, s, false);
        g.restore();
        g.save();
        g.translate(108, -14);
        g.scale(.22, .22);
        island(g, s, false);
        g.restore();
        island(g, s, true);
        g.scale(1 / k, 1 / k);
        g.translate(-w / 2, -h * .47);
        puffs(g, w, h, s, .98, 9, .9);
        if (s.theme().equals("frost")) {
            details(g, w, h, 3, s);
        }
        g.restore();
    }

    /** A bank of round clouds along the height {@code y}. */
    private static void puffs(GraphicsContext g, double w, double h, Scenery s, double y, int seed, double share) {
        java.util.Random random = new java.util.Random(seed);
        Color base = s.sky().cloudBase().interpolate(s.sky().cloudLight(), s.night() ? .25 : .55);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 13; i++) {
                double x = w * (i + random.nextDouble()) / 13;
                double r = h * (.10 + .09 * random.nextDouble());
                Color c = pass == 0 ? base : s.sky().cloudLight();
                double at = h * y - pass * r * .22 + h * .03 * random.nextDouble();
                g.setFill(new RadialGradient(0, 0, .5, .42, .5, true, CycleMethod.NO_CYCLE,
                        new Stop(0, fade(c, share)), new Stop(.55, fade(c, share * .7)), new Stop(1, fade(c, 0))));
                g.fillOval(x - 1.7 * r, at - r, 3.4 * r, 2 * r);
            }
        }
    }

    /** An island seen from the side, about 150 wide, its top at 0. */
    private static void island(GraphicsContext g, Scenery s, boolean large) {
        Scenery.Land land = s.land();
        Color dark = land.rock().get(0);
        Color lit = land.rock().get(1);
        if (s.theme().equals("stars")) {
            light(g, 0, 20, 130, fade(hex("7C8CFF"), .55));
        }
        java.util.Random random = new java.util.Random(4);
        // the cliffs: three rows of broken faces that end in a point, lit from the left
        double[][] rows = {{74, 6}, {58, 34}, {33, 60}, {4, 92}};
        int n = 9;
        double[][] x = new double[4][n + 1];
        double[][] y = new double[4][n + 1];
        for (int j = 0; j < 4; j++) {
            for (int i = 0; i <= n; i++) {
                double u = 2.0 * i / n - 1;
                double wild = j == 0 || j == 3 ? 0 : 1;
                x[j][i] = rows[j][0] * sin(u * PI / 2) + wild * 7 * (random.nextDouble() - .5) + 3 * j;
                y[j][i] = rows[j][1] + 11 * cos(u * PI / 2) * (j == 0 ? 1 : .8) + wild * 11 * (random.nextDouble() - .5);
            }
        }
        for (int j = 0; j < 3; j++) {
            for (int i = 0; i < n; i++) {
                double side = 1 - (double) i / n;
                Color a = dark.interpolate(lit, min(1, .12 + .75 * side * (1 - .22 * j) + .22 * random.nextDouble()));
                Color b = dark.interpolate(lit, min(1, .05 + .6 * side * (1 - .22 * j) + .2 * random.nextDouble()));
                polygon(g, a, x[j][i], y[j][i], x[j][i + 1], y[j][i + 1], x[j + 1][i], y[j + 1][i]);
                polygon(g, b, x[j][i + 1], y[j][i + 1], x[j + 1][i + 1], y[j + 1][i + 1], x[j + 1][i], y[j + 1][i]);
            }
        }
        // the rim: grass or snow hanging over the edge
        Color cap = land.cap().get(1);
        g.setFill(gradient(0, 0, 1, 0, cap, land.cap().get(0).interpolate(cap, .35)));
        g.beginPath();
        g.moveTo(-77, 0);
        g.lineTo(-77, 7);
        for (int i = 1; i <= 15; i++) { // rounded tufts of different lengths
            double u = i / 7.5 - 1;
            double at = 77 * sin((u - 1 / 15.0) * PI / 2);
            double long1 = 9 + 9 * random.nextDouble();
            g.quadraticCurveTo(at, 6 + 17 * cos((u - 1 / 15.0) * PI / 2) + long1, 77 * sin(u * PI / 2),
                    6 + 17 * cos(u * PI / 2));
        }
        g.lineTo(77, 0);
        g.closePath();
        g.fill();
        Color under = land.under();
        g.setFill(gradient(0, 0, 1, 0, under.interpolate(WHITE, .3), under, under.interpolate(DARK, .25)));
        g.fillOval(-76, -16, 152, 40);
        g.setFill(SkyboundArt.METAL);
        g.fillOval(-76, -20, 152, 40);
        Color stone = s.night() ? land.stone().interpolate(hex("5C64B0"), .45) : land.stone();
        g.setFill(gradient(0, 0, 1, .4, stone.interpolate(WHITE, .5), stone, stone.interpolate(dark, .18)));
        g.fillOval(-73, -19, 146, 37);
        g.setStroke(fade(dark, .35));
        g.setLineWidth(1);
        g.strokeOval(-63, -16, 126, 31);
        if (!large) {
            tree(g, s, -20, -4, 40);
            tree(g, s, 26, 0, 28);
            return;
        }
        for (double[] at : new double[][]{{-29, -7}, {29, -7}, {-34, 7}, {34, 7}}) {
            g.setFill(SkyboundArt.METAL);
            g.fillOval(at[0] - 13, at[1] - 4.4, 26, 8.8);
            g.setFill(stone.interpolate(dark, .4));
            g.fillOval(at[0] - 11.4, at[1] - 3.4, 22.8, 7);
        }
        // the emblem of nobody: a small gold stone in the middle
        g.setFill(SkyboundArt.METAL);
        g.fillOval(-9, -3.4, 18, 6.6);
        tree(g, s, -52, -5, 44);
        tree(g, s, -8, -13, 25);
        tree(g, s, 8, -13, 19);
        tree(g, s, 55, -6, 30);
        falls(g, s);
        if (s.theme().equals("frost")) {
            g.setFill(gradient(0, 0, 0, 1, WHITE, fade(hex("9CCBEA"), .7)));
            for (int i = 0; i < 13; i++) {
                double u = i / 6.5 - .92;
                double at = 73 * sin(u * PI / 2);
                double top = 20 * cos(u * PI / 2) + 8;
                double l = 9 + 12 * random.nextDouble();
                g.fillPolygon(new double[]{at - 2.4, at + 2.4, at}, new double[]{top, top, top + l}, 3);
            }
        } else if (s.theme().equals("stars")) {
            for (double[] c : new double[][]{{-58, 25, 13, -24}, {-49, 29, 9, -8}, {42, 31, 11, 14}, {52, 26, 15, 28}}) {
                crystal(g, c[0], c[1], c[2], c[3]);
            }
        } else if (s.theme().equals("sunset")) {
            for (int i = 0; i < 16; i++) {
                double u = (i + random.nextDouble()) / 8 - 1;
                disk(g, 75 * sin(u * PI / 2), 15 * cos(u * PI / 2) + 8 * random.nextDouble() + 2, 2.2,
                        i % 3 == 0 ? hex("FFE08A") : i % 3 == 1 ? hex("FF7E6B") : hex("E9679A"));
            }
        }
    }

    private static void crystal(GraphicsContext g, double x, double y, double r, double turn) {
        g.save();
        g.translate(x, y);
        g.rotate(turn);
        light(g, 0, r * .4, r * 1.6, fade(hex("7CE8FF"), .5));
        polygon(g, hex("C8F6FF"), 0, r * 1.5, -r * .34, r * .3, 0, -r * .2);
        polygon(g, hex("6FB4F4"), 0, r * 1.5, r * .34, r * .3, 0, -r * .2);
        g.restore();
    }

    private static void falls(GraphicsContext g, Scenery s) {
        Color deep = s.land().water().get(0);
        Color foam = s.land().water().get(1);
        g.setFill(gradient(0, 0, 0, 1, fade(foam, .95), fade(deep, .85), fade(foam, .15)));
        g.beginPath();
        g.moveTo(8, 18);
        g.lineTo(22, 17);
        g.quadraticCurveTo(26, 50, 25, 82);
        g.lineTo(9, 84);
        g.quadraticCurveTo(11, 50, 8, 18);
        g.closePath();
        g.fill();
        g.setStroke(fade(foam, .75));
        g.setLineWidth(1.1);
        for (int i = 0; i < 3; i++) {
            g.strokeLine(12 + 3.4 * i, 20, 13 + 4 * i, 58 + 8 * i);
        }
        disk(g, 17, 84, 13, new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, fade(foam, .7)), new Stop(1, fade(foam, 0))));
    }

    private static void tree(GraphicsContext g, Scenery s, double x, double y, double h) {
        Color c = s.land().leaves();
        g.setStroke(hex("55412B"));
        g.setLineWidth(h * .08);
        g.strokeLine(x, y, x, y - h * .4);
        if (s.theme().equals("frost")) {
            for (int i = 0; i < 3; i++) {
                double top = y - h * (.62 + .19 * i);
                double r = h * (.30 - .07 * i);
                polygon(g, hex("4F8A8C"), x, top - h * .1, x + r, top + h * .36, x - r, top + h * .36);
                polygon(g, WHITE, x, top - h * .1, x + r * .2, top + h * .12, x - r * .5, top + h * .3, x - r,
                        top + h * .36);
            }
            return;
        }
        for (double[] l : new double[][]{{.19, -.52, .24}, {-.2, -.5, .23}, {0, -.72, .30}}) {
            double r = l[2] * h;
            disk(g, x + l[0] * h, y + l[1] * h, r, gradient(0, 0, .7, 1, c.interpolate(WHITE, .35), c,
                    c.interpolate(DARK, .4)));
        }
    }

    /** Whether {@code theme} is one of the themes here; everything else shows the usual look. */
    static boolean isTheme(String theme) {
        return Scenery.of(theme, false) != null;
    }
}
