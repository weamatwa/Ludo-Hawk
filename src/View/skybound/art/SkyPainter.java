package View.skybound.art;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import static View.skybound.art.SkyboundArt.CREAM;
import static View.skybound.art.SkyboundArt.GOLD;
import static View.skybound.art.SkyboundArt.INK;
import static View.skybound.art.SkyboundArt.WHITE;
import static View.skybound.art.SkyboundArt.disk;
import static View.skybound.art.SkyboundArt.fade;
import static View.skybound.art.SkyboundArt.gradient;
import static View.skybound.art.SkyboundArt.hex;
import static java.lang.Math.PI;
import static java.lang.Math.abs;
import static java.lang.Math.ceil;
import static java.lang.Math.cos;
import static java.lang.Math.floor;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.sin;

/** Builds static sky textures and paints the moving silhouettes above them. */
final class SkyPainter {
    /** Inputs that affect the cached textures. */
    private record Key(int width, int height, boolean night, boolean low) {
    }

    /** The pictures of one look for one window size. */
    private static final class Kept {
        Key key;
        List<Image> layers;
        Key eveningKey;
        final Image[] evenings = new Image[2];
        /** The soft lights of a theme's sky. */
        Image glow;
    }

    /** The usual sky stays while a theme is shown, so going back to the menu does not paint it again. */
    private final Kept usual = new Kept();
    private Kept themed = new Kept();

    void forgetTheme() {
        themed = new Kept();
        prepared = null;
        preparedKey = null;
    }

    /** The parts of a theme's sky that need no graphics card: its lights and its cloud banks. */
    private record Parts(Image glow, List<Image> banks) {
        static Parts of(Key key, Scenery theme) {
            List<Image> banks = new ArrayList<>();
            for (int i = 0; i < (key.low ? 1 : 3); i++) {
                banks.add(themedBank(key, i, theme.sky()));
            }
            return new Parts(ThemeArt.glow(theme), banks);
        }
    }

    private CompletableFuture<Parts> prepared;
    private Key preparedKey;

    /** Whether the theme's sky is worked out for this size; starts that in the background when it is not. */
    boolean ready(int width, int height, boolean low, Scenery theme) {
        Key key = new Key(width, height, theme.night(), low);
        return key.equals(themed.key) || parts(key, theme).isDone();
    }

    private CompletableFuture<Parts> parts(Key key, Scenery theme) {
        if (!key.equals(preparedKey)) {
            preparedKey = key;
            prepared = CompletableFuture.supplyAsync(() -> Parts.of(key, theme));
        }
        return prepared;
    }

    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 65535) / 65535.;
    }

    /** Smooth value noise shared by cloud density and marble veining. */
    static double noise(double x, double y) {
        int i = (int) floor(x), j = (int) floor(y);
        x -= i;
        y -= j;
        x = x * x * (3 - 2 * x);
        y = y * y * (3 - 2 * y);
        double a = hash(i, j) * (1 - x) + hash(i + 1, j) * x;
        double b = hash(i, j + 1) * (1 - x) + hash(i + 1, j + 1) * x;
        return a * (1 - y) + b * y;
    }

    /** Combine seven octaves, reducing the contribution of finer detail. */
    private static double cloud(double x, double y) {
        double f = 0, a = .53;
        for (int i = 0; i < 7; i++) {
            f += a * noise(x, y);
            x = x * 2.07 + 19;
            y = y * 2.03 - 7;
            a *= .48;
        }
        return f;
    }

    private static double clamp(double f) {
        return max(0, min(1, f));
    }

    /** Blend into the next period over the final fifth so translating the bank loops smoothly. */
    private WritableImage bank(Key key, int layer) {
        int w = max(2, min(960, key.width / 2)), h = max(2, min(540, key.height / 2));
        WritableImage img = new WritableImage(w, h);
        Color light = key.night ? hex("6E87B2") : hex("FFF9EE");
        Color base = key.night ? hex("0F1E3C") : hex("6690BD");
        double[] previous = new double[w];
        for (int y = 0; y < h; y++) {
            double v = (double) y / h;
            double threshold = .62 + layer * .045 - max(0, v - .38) * (.68 - layer * .04);
            for (int x = 0; x < w; x++) {
                double u = (double) x / (w - 1), period = 7 - layer;
                double a = period * u + 5 + layer * 12, b = v * (8 - layer) + 11;
                double f = cloud(a, b);
                if (u > .8) {
                    f += (cloud(a - period, b) - f) * ((u - .8) * 5);
                }
                double density = clamp((f - threshold) * 6);
                double sun = .76 + (f - previous[x]) * 6.4 - max(0, v - .5) * .9;
                previous[x] = f;
                if (density > 0) {
                    img.getPixelWriter().setColor(x, y,
                            fade(base.interpolate(light, clamp(sun)), density * (key.night ? .54 : .8)));
                }
            }
        }
        return img;
    }

    private final java.util.Map<Boolean, List<Image>> pictures = new java.util.HashMap<>();

    /** Three separate clouds, built once for each mode. */
    List<Image> pictures(boolean night) {
        return pictures.computeIfAbsent(night, n -> List.of(picture(n, 0), picture(n, 1), picture(n, 2)));
    }

    /** One cloud: the same noise as the banks inside a flat-bottomed oval, lit from the upper left. */
    private static WritableImage picture(boolean night, int seed) {
        int w = 512, h = 256;
        Color light = night ? hex("8EA3C6") : hex("FFFEFB");
        Color base = night ? hex("1B2D4F") : hex("93AECB");
        int[] pixels = new int[w * h];
        double[] above = new double[w];
        for (int y = 0; y < h; y++) {
            double v = (y + .5) / h * 2 - 1;
            double left = 0;
            for (int x = 0; x < w; x++) {
                double u = (x + .5) / w * 2 - 1;
                double f = cloud(u * 2.6 + 7 + seed * 23, v * 1.7 + 3 + seed * 11);
                double r = u * u + (v > .1 ? 2.6 : 1.15) * (v - .1) * (v - .1);
                double density = clamp((f + .42 - r * 1.05 - .5) * 3.2) * clamp((1 - r) * 4);
                double sun = clamp(.72 - .42 * v + (f - left) * 4 + (f - above[x]) * 4);
                left = f;
                above[x] = f;
                Color c = base.interpolate(light, sun);
                double a = density * density * (3 - 2 * density) * (night ? .8 : .94);
                pixels[y * w + x] = (int) (a * 255) << 24 | (int) (c.getRed() * a * 255) << 16
                        | (int) (c.getGreen() * a * 255) << 8 | (int) (c.getBlue() * a * 255);
            }
        }
        WritableImage img = new WritableImage(w, h);
        img.getPixelWriter().setPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbPreInstance(), pixels, 0,
                w);
        return img;
    }

    private static WritableImage stars(int w, int h) {
        WritableImage img = new WritableImage(w, h);
        Random random = new Random(48);
        for (int i = 0; i < 620; i++) {
            img.getPixelWriter().setColor(random.nextInt(w), random.nextInt(h),
                    fade(WHITE, .24 + random.nextDouble() * .72));
        }
        return img;
    }

    /** Connect successive star positions given as alternating x and y coordinates. */
    private static void constellation(GraphicsContext g, double... points) {
        g.setStroke(fade(GOLD, .32));
        g.setLineWidth(1);
        for (int i = 0; i < points.length; i += 2) {
            if (i > 0) {
                g.strokeLine(points[i - 2], points[i - 1], points[i], points[i + 1]);
            }
            disk(g, points[i], points[i + 1], 2, CREAM);
        }
    }

    /** Fade the glow to transparent at the edge of the disk. */
    private static void light(GraphicsContext g, double x, double y, double r, Color c) {
        disk(g, x, y, r, new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE, new Stop(0, c),
                new Stop(1, fade(c, 0))));
    }

    /**
     * One cloud bank of a theme: the same clouds as {@link #bank} in other colours, worked out on all processor cores
     * and left at half size (the graphics card enlarges it), so a game with a theme starts without a pause.
     */
    private static Image themedBank(Key key, int layer, Scenery.Sky s) {
        int w = max(2, min(960, key.width / 2)), h = max(2, min(540, key.height / 2));
        double[][] f = new double[h][w];
        java.util.stream.IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                double u = (double) x / (w - 1), period = 7 - layer;
                double a = period * u + 5 + layer * 12, b = (double) y / h * (8 - layer) + 11;
                f[y][x] = cloud(a, b);
                if (u > .8) {
                    f[y][x] += (cloud(a - period, b) - f[y][x]) * ((u - .8) * 5);
                }
            }
        });
        int[] pixels = new int[w * h];
        java.util.stream.IntStream.range(0, h).parallel().forEach(y -> {
            double v = (double) y / h;
            double threshold = .62 + layer * .045 - max(0, v - .38) * (.68 - layer * .04);
            for (int x = 0; x < w; x++) {
                double density = clamp((f[y][x] - threshold) * 6);
                if (density > 0) {
                    double sun = clamp(.79 + (f[y][x] - (y == 0 ? 0 : f[y - 1][x])) * 5.4 - max(0, v - .58) * .9);
                    double a = density * s.cloudShare() * 255;
                    pixels[y * w + x] = (int) a << 24 | mix(s.cloudBase().getRed(), s.cloudLight().getRed(), sun, a) << 16
                            | mix(s.cloudBase().getGreen(), s.cloudLight().getGreen(), sun, a) << 8
                            | mix(s.cloudBase().getBlue(), s.cloudLight().getBlue(), sun, a);
                }
            }
        });
        WritableImage img = new WritableImage(w, h);
        img.getPixelWriter().setPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbPreInstance(), pixels, 0,
                w);
        return img;
    }

    private static int mix(double from, double to, double share, double alpha) {
        return (int) ((from + (to - from) * share) * alpha);
    }

    /** A theme's evening is made at half size: it is painted while the game is played, and it is all soft light. */
    private static Image themedSky(int w, int h, Scenery s, List<Color> colors, boolean evening,
            Image glow) {
        Canvas canvas = new Canvas(w, h);
        ThemeArt.sky(canvas.getGraphicsContext2D(), w, h, s, colors, evening, glow);
        return canvas.snapshot(null, null);
    }

    /** Retain only the current viewport to bound memory during resizes. */
    List<Image> layers(int width, int height, boolean night, boolean low, Scenery theme) {
        Kept kept = theme == null ? usual : themed;
        Key key = kept.key;
        Key next = new Key(width, height, night, low);
        // a pixel more or less is the same window: painting the sky takes half a second
        boolean same = key != null && Math.abs(key.width() - width) <= 2 && Math.abs(key.height() - height) <= 2
                && key.night() == night && key.low() == low;
        if (!same) {
            List<Image> images = new ArrayList<>();
            if (theme != null) {
                Parts parts = parts(next, theme).join();
                kept.glow = parts.glow();
                images.add(themedSky(width, height, theme, theme.sky().colors(), false, kept.glow));
                images.addAll(parts.banks());
                kept.layers = List.copyOf(images);
                kept.key = next;
                return kept.layers;
            }
            images.add(background(width, height, night, low));
            Canvas canvas = new Canvas(width, height);
            GraphicsContext g = canvas.getGraphicsContext2D();
            SnapshotParameters transparent = new SnapshotParameters();
            transparent.setFill(Color.TRANSPARENT);
            int count = low ? 1 : 3;
            for (int i = 0; i < count; i++) {
                g.clearRect(0, 0, width, height);
                g.drawImage(bank(next, i), 0, 0, width, height);
                images.add(canvas.snapshot(transparent, null));
            }
            kept.layers = List.copyOf(images);
            kept.key = next;
        }
        return kept.layers;
    }

    /** The shell numbers banks from one, starting with the slowest. */
    double cloudSpeed(int layer) {
        return 2.0 * layer;
    }

    private Image background(int w, int h, boolean night, boolean low) {
        Canvas canvas = new Canvas(w, h);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(gradient(0, 0, 0, 1, hex(night ? "050B1F" : "5790C8"), hex(night ? "1C3157" : "93BDE0"),
                hex(night ? "466288" : "FFE9C6"), hex(night ? "1D3055" : "9DBEDC"), hex(night ? "0A142B" : "5684B4")));
        g.fillRect(0, 0, w, h);
        if (night) {
            g.drawImage(stars(min(1920, w), min(1080, h)), 0, 0, w, h);
            if (!low) {
                g.save();
                g.scale(w / 1920.0, h / 1080.0);
                constellation(g, 256, 136, 362, 176, 449, 89, 541, 126, 602, 63);
                constellation(g, 1440, 332, 1520, 275, 1600, 312, 1710, 284, 1830, 354);
                g.restore();
            }
        }
        // on the side the board's light comes from, above the names, so it never shows through the turn card's glass
        double x = w * .055, y = h * .07;
        light(g, x, y, h * .8, fade(night ? hex("6F8FCB") : hex("FFE7B8"), night ? .2 : .7));
        light(g, x, y, h * (night ? .16 : .36), fade(night ? hex("92ACDC") : CREAM, (night ? .4 : .93)));
        disk(g, x, y, h * .038, fade(CREAM, .9));
        return canvas.snapshot(null, null);
    }

    /**
     * The sky later in the game: a sunset, or all gold. At night it is the first light of the morning instead. The sun
     * stands low on the left by day, where no card covers it. The upper part stays as bright as by day,
     * for the names on it.
     */
    Image evening(int w, int h, boolean night, boolean gold, Scenery theme) {
        Kept kept = theme == null ? usual : themed;
        Image[] evenings = kept.evenings;
        Key next = new Key(w, h, night, false);
        if (!next.equals(kept.eveningKey)) {
            kept.eveningKey = next;
            evenings[0] = null;
            evenings[1] = null;
        }
        int i = gold ? 1 : 0;
        if (evenings[i] == null) {
            evenings[i] = theme == null ? paintEvening(w, h, night, gold)
                    : themedSky(max(2, w / 2), max(2, h / 2), theme, gold ? theme.sky().golden() : theme.sky().evening(), true,
                            kept.glow != null ? kept.glow : ThemeArt.glow(theme));
        }
        return evenings[i];
    }

    private Image paintEvening(int w, int h, boolean night, boolean gold) {
        Canvas canvas = new Canvas(w, h);
        GraphicsContext g = canvas.getGraphicsContext2D();
        String[] c = night
                ? gold ? new String[]{"16224C", "7E5140", "59405A"} : new String[]{"0A1430", "5E3F60", "3A2C50"}
                : gold ? new String[]{"86A8D8", "FFD27C", "CB9462"} : new String[]{"768FD0", "FFAF80", "9A7FAE"};
        g.setFill(gradient(0, 0, 0, 1, hex(c[0]), hex(c[1]), hex(c[2])));
        g.fillRect(0, 0, w, h);
        if (night && !gold) {
            g.setGlobalAlpha(.6);
            g.drawImage(stars(min(1920, w), min(1080, h)), 0, 0, w, h);
            g.setGlobalAlpha(1);
        }
        if (night) { // the moon of the night before, paler
            disk(g, w * .055, h * .07, h * .038, fade(CREAM, gold ? .5 : .75));
        }
        // by day behind the players' dark names; at night their light ones need the dark, so it rises below the board
        double x = w * (night ? .5 : .115);
        double y = h * (night ? 1.01 : .60);
        Color warm = hex(gold ? "FFE9A8" : "FFC98F");
        light(g, x, y, h * (gold ? .95 : .6), fade(warm, night ? .5 : .85));
        light(g, x, y, h * .2, fade(CREAM, night ? .45 : .8));
        disk(g, x, y, h * .06, fade(hex(gold ? "FFF6D8" : "FFE3B8"), .95));
        return canvas.snapshot(null, null);
    }

    /** Compose a still from the same banks without changing the live animation clock. */
    void paint(GraphicsContext g, double w, double h, ArtKit.SkyState s, boolean night, boolean low,
            Scenery theme) {
        List<Image> images = layers((int) ceil(w), (int) ceil(h), night, low, theme);
        g.save();
        g.beginPath();
        g.rect(0, 0, w, h);
        g.clip();
        g.drawImage(images.get(0), -8 + 4 * s.parallaxX(), -8 + 4 * s.parallaxY(), w + 16, h + 16);
        double alpha = g.getGlobalAlpha();
        for (int i = 1; i < images.size(); i++) {
            double depth = (double) i / (images.size() - 1);
            double parallax = 1 - .6 * depth;
            double offset = (s.time() * cloudSpeed(i) + 6 * s.parallaxX() * parallax) % w;
            if (offset < 0) {
                offset += w;
            }
            double y = -5 + 3 * s.parallaxY() * parallax;
            g.setGlobalAlpha(alpha * (1 - s.clearing() * (.45 + .4 * depth)));
            g.drawImage(images.get(i), offset - w, y, w + 1, h + 10);
            g.drawImage(images.get(i), offset, y, w + 1, h + 10);
        }
        g.setGlobalAlpha(alpha);
        if (s.clearing() > 0) {
            light(g, w / 2, h / 2, w * .55, fade(CREAM, .84 * s.clearing()));
        }
        details(g, w, h, s, night, low, theme);
        g.restore();
    }

    /** The shell already applies pace to sky time. Only the silhouettes move on this canvas. */
    void details(GraphicsContext g, double w, double h, ArtKit.SkyState s, boolean night, boolean low,
            Scenery theme) {
        if (low) {
            return;
        }
        double elapsed = s.time();
        g.save();
        // Keep the flock above the top track and its probability labels.
        double flockX = w * (.66 + .012 * sin(elapsed * .1));
        g.setLineWidth(Math.max(1, h * .0015));
        g.setStroke(fade(night ? CREAM : INK, .48));
        for (int i = 0; i < 5; i++) {
            double bx = flockX + w * .021 * (i - 2);
            double by = h * (.013 + .004 * abs(i - 2) + .0015 * cos(elapsed * .32 + i));
            double span = h * (.004 + .005 * hash(i, 7));
            double tip = by - span * (.34 + .2 * sin(elapsed + i));
            g.beginPath();
            g.moveTo(bx - span, tip);
            g.quadraticCurveTo(bx - span * .4, tip, bx, by);
            g.quadraticCurveTo(bx + span * .4, tip, bx + span, tip);
            g.stroke();
        }
        if (s.hawkPass() >= 0) {
            distantHawk(g, w * (1.1 - 1.2 * s.hawkPass()), h * .41, h / 4200, elapsed, night);
        }
        g.restore();
        if (theme != null) {
            g.save();
            ThemeArt.details(g, w, h, elapsed, theme);
            g.restore();
        }
    }

    /** A single silhouette keeps the horizon crossing cheaper than the feathered foreground hawk. */
    private static void distantHawk(GraphicsContext g, double x, double y, double scale, double time, boolean night) {
        g.translate(x, y);
        g.scale(scale, scale);
        g.setFill(fade(night ? CREAM : INK, .65));
        double beat = sin(2 * PI * .55 * time);
        double span = 132 + 30 * beat;
        double sweep = 15 - 22 * beat;
        g.beginPath();
        g.moveTo(-49, 0);
        g.quadraticCurveTo(-42, -12, -22, -11);
        g.quadraticCurveTo(-53, -80, sweep - 14, -span);
        g.lineTo(sweep, -span + 30);
        g.lineTo(sweep + 9, -span + 12);
        g.quadraticCurveTo(41, -60, 23, -11);
        g.lineTo(73, -20);
        g.quadraticCurveTo(83, 0, 73, 20);
        g.lineTo(23, 11);
        g.quadraticCurveTo(41, 60, sweep + 9, span - 12);
        g.lineTo(sweep, span - 30);
        g.lineTo(sweep - 14, span);
        g.quadraticCurveTo(-53, 80, -22, 11);
        g.quadraticCurveTo(-42, 12, -49, 0);
        g.fill();
    }
}
