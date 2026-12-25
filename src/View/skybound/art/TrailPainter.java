package View.skybound.art;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws one particle of a movement trail: a cloud puff or a wisp of wind (Skyborn), a golden feather or gold dust
 * (Royal Hawk), snowflakes that drift down (Frozen Kingdom), stars that twinkle where they are (Celestial), sparks
 * that rise and cool to ash (Ember Phoenix), leaves that tumble (Emerald Forest). The pictures are made once; a frame
 * only places them, so a full trail stays cheap.
 */
public final class TrailPainter {

    private static final int SIZE = 96;
    private static final int PUFFS = 4;
    /** Clouds have a hint of their player's colour, so each colour has its own pictures. */
    private static final Map<Color, Image[]> CLOUDS = new HashMap<>();
    private static Image feather;
    private static Image grain;
    private static TrailSprites.Sheet frost;
    private static TrailSprites.Sheet stars;
    private static TrailSprites.Sheet embers;
    private static TrailSprites.Sheet leaves;

    private TrailPainter() {
    }

    /**
     * Where the particle appeared is ({@code x}, {@code y}); how it drifts from there follows from its age and seed.
     *
     * @param age 0 when it appears, 1 when it is gone
     * @param size about the radius of a piece's foot, in pixels
     * @param seed any number, the same for one particle's whole life
     */
    public static void paint(GraphicsContext g, Look.Style style, Color own, double x, double y, double size,
                             double age, int seed) {
        if (style == Look.Style.PLAIN || !(age >= 0 && age < 1) || size <= 0) {
            return;
        }
        double before = g.getGlobalAlpha();
        switch (style) {
            case PLAIN -> { }
            case SKYBORN -> cloud(g, own, x, y, size, age, seed, before);
            case ROYAL -> gold(g, x, y, size, age, seed, before);
            case FROZEN -> snow(g, x, y, size, age, seed, before);
            case CELESTIAL -> stardust(g, x, y, size, age, seed, before);
            case EMBER -> sparks(g, x, y, size, age, seed, before);
            case EMERALD -> leaf(g, x, y, size, age, seed, before);
        }
        g.setGlobalAlpha(before);
    }

    private static void cloud(GraphicsContext g, Color own, double x, double y, double size, double age, int seed,
                              double alpha) {
        Image[] pictures = clouds(own);
        double out = 1 - (1 - age) * (1 - age);
        double way = 2 * Math.PI * part(seed, 1);
        double far = size * (0.55 + 0.45 * out); // to the sides, so that a square's mark stays free
        double px = x + Math.cos(way) * far;
        double py = y + Math.sin(way) * far - size * 0.25 * out;
        double shown = alpha * Math.min(1, age / 0.08) * Math.pow(1 - age, 0.8);
        if (Math.floorMod(seed, 4) == 3) {
            double half = size * (0.8 + 0.5 * out);
            g.save();
            g.translate(px, py);
            g.rotate(Math.toDegrees(way) + 50 * age);
            g.setGlobalAlpha(shown);
            g.drawImage(pictures[PUFFS], -half, -half, 2 * half, 2 * half);
            g.restore();
            return;
        }
        double r = size * (0.5 + 0.3 * part(seed, 2)) * (0.8 + 0.6 * out);
        double flip = part(seed, 3) < 0.5 ? -1 : 1;
        g.setGlobalAlpha(0.95 * shown);
        g.drawImage(pictures[(int) (part(seed, 4) * PUFFS)], px - flip * r, py - r, flip * 2 * r, 2 * r);
    }

    private static void gold(GraphicsContext g, double x, double y, double size, double age, int seed, double alpha) {
        makeGold();
        double in = Math.min(1, age / 0.06);
        double fall = size * (0.25 * age + 0.75 * age * age);
        for (int i = 0; i < 3; i++) {
            double way = 2 * Math.PI * part(seed, 10 + i);
            double far = size * (0.25 + 0.75 * part(seed, 20 + i)) * (0.7 + 0.5 * age);
            double twinkle = 0.75 + 0.25 * Math.sin(age * 16 + 7 * part(seed, 30 + i));
            double r = size * (0.09 + 0.09 * part(seed, 40 + i)) * (1 - 0.5 * age);
            g.setGlobalAlpha(alpha * in * twinkle * (1 - age * age));
            g.drawImage(grain, x + Math.cos(way) * far - r, y + Math.sin(way) * far + fall - r, 2 * r, 2 * r);
        }
        if (Math.floorMod(seed, 3) != 0) {
            return;
        }
        // it rocks from side to side and turns its edge to the eye now and then, as a falling feather does
        double turn = 2 * Math.PI * part(seed, 5);
        double rock = Math.sin(turn + 7 * age);
        double half = size * (0.78 + 0.27 * part(seed, 6));
        g.save();
        g.translate(x + size * 0.4 * (Math.cos(turn) + rock * 0.7), y + size * 0.3 * Math.sin(turn) + 1.2 * fall);
        g.rotate(360 * part(seed, 7) + 40 * rock);
        g.scale(1, 0.65 + 0.35 * Math.cos(turn + 6 * age));
        g.setGlobalAlpha(alpha * in * (1 - age * age * age));
        g.drawImage(feather, -half, -half, 2 * half, 2 * half);
        g.restore();
    }

    /** Snowflakes sink slowly and evenly, sway a little and turn; splinters of frost glint around them. */
    private static void snow(GraphicsContext g, double x, double y, double size, double age, int seed, double alpha) {
        makeFrost();
        double in = Math.min(1, age / 0.08);
        for (int i = 0; i < 2; i++) {
            double way = 2 * Math.PI * part(seed, 10 + i);
            double far = size * (0.45 + 0.6 * part(seed, 20 + i));
            double glint = Math.pow(0.5 + 0.5 * Math.sin(age * 15 + 7 * part(seed, 30 + i)), 2);
            double r = size * (0.12 + 0.08 * part(seed, 40 + i)) * (0.55 + 0.45 * glint);
            place(g, frost, 2, x + Math.cos(way) * far, y + Math.sin(way) * far * 0.8 + size * 0.5 * age, r, 0, 1,
                    alpha * in * (0.4 + 0.6 * glint) * (1 - age * age));
        }
        if (Math.floorMod(seed, 3) == 2) {
            return;
        }
        double way = 2 * Math.PI * part(seed, 5);
        double far = size * (0.35 + 0.45 * part(seed, 6));
        double sway = size * 0.2 * Math.sin(way + 5 * age);
        double r = size * (0.32 + 0.2 * part(seed, 7));
        double spin = (part(seed, 8) < 0.5 ? -1 : 1) * 80 * age;
        place(g, frost, Math.floorMod(seed, 3), x + Math.cos(way) * far + sway,
                y + Math.sin(way) * far * 0.7 - size * 0.15 + size * 0.95 * age, r, 60 * part(seed, 9) + spin, 1,
                alpha * in * (1 - Math.pow(age, 3)));
    }

    /** Stars flare up and go out where they are, while dust circles slowly outwards around them. */
    private static void stardust(GraphicsContext g, double x, double y, double size, double age, int seed,
                                 double alpha) {
        makeStars();
        double in = Math.min(1, age / 0.06);
        double out = 1 - (1 - age) * (1 - age);
        for (int i = 0; i < 4; i++) {
            double way = 2 * Math.PI * (part(seed, 10) + i / 4.0) + 1.5 * out + 0.6 * part(seed, 20 + i);
            double far = size * (0.3 + 0.5 * part(seed, 30 + i) + 0.35 * out);
            double r = size * (0.055 + 0.065 * part(seed, 40 + i));
            double twinkle = 0.7 + 0.3 * Math.sin(age * 14 + 7 * part(seed, 50 + i));
            place(g, stars, 1 + i % 2, x + Math.cos(way) * far, y + Math.sin(way) * far, r, 0, 1,
                    alpha * in * twinkle * (1 - age * age));
        }
        if (Math.floorMod(seed, 2) != 0) {
            return;
        }
        // it opens, twinkles once more and closes: its size does it, so it also shows without colour
        double way = 2 * Math.PI * part(seed, 5);
        double far = size * (0.3 + 0.5 * part(seed, 6));
        double open = Math.sin(Math.PI * Math.pow(age, 0.6)) * (0.72 + 0.28 * Math.cos(4 * Math.PI * age));
        double r = size * (0.5 + 0.35 * part(seed, 7)) * open;
        if (r > 0) {
            place(g, stars, 0, x + Math.cos(way) * far, y + Math.sin(way) * far, r, 0, 1, alpha * in);
        }
    }

    /** Sparks shoot up with a flicker to the sides and slow down; they turn dull red, then grey, and the ash sinks. */
    private static void sparks(GraphicsContext g, double x, double y, double size, double age, int seed,
                               double alpha) {
        makeEmbers();
        double in = Math.min(1, age / 0.05);
        for (int i = 0; i < 3; i++) {
            double quick = 0.5 + 0.85 * part(seed, 10 + i);
            double old = Math.min(1, age * (0.75 + 0.5 * part(seed, 15 + i)));
            double up = size * 1.9 * quick * (1 - Math.pow(1 - old, 2)) - size * 0.5 * old * old;
            double side = size * (1.5 * part(seed, 20 + i) - 0.75);
            double bend = 7 * part(seed, 25 + i) + 6 * old;
            double px = x + side * (1 + 0.35 * old) + size * 0.14 * Math.sin(bend);
            double py = y + size * (0.45 - 0.5 * part(seed, 30 + i)) - up;
            double r = i == 0 ? size * (0.42 + 0.16 * part(seed, 35)) : size * (0.2 + 0.14 * part(seed, 35 + i));
            double lean = 14 * Math.cos(bend) + 12 * side / size;
            double hot = 1 - step(0.35, 0.55, old);
            double ash = step(0.55, 0.75, old);
            if (hot > 0) {
                if (i == 0) {
                    place(g, embers, 3, px, py - 0.25 * r, r * 1.5, 0, 1, 0.55 * alpha * in * hot);
                }
                place(g, embers, 0, px, py, r, lean, 1, alpha * in * hot);
            }
            if (hot < 1 && ash < 1) {
                place(g, embers, 1, px, py, r * 0.7, lean, 1, alpha * (1 - ash) * Math.min(1, 2 * (1 - hot)));
            }
            if (ash > 0) {
                place(g, embers, 2, px, py, Math.min(r * 0.5, size * 0.2), 200 * old, 1,
                        alpha * ash * (1 - step(0.75, 1, old)));
            }
        }
    }

    /** Leaves swing from side to side as they fall and turn over, so that now and then the pale side is up. */
    private static void leaf(GraphicsContext g, double x, double y, double size, double age, int seed, double alpha) {
        makeLeaves();
        double in = Math.min(1, age / 0.07);
        int many = Math.floorMod(seed, 3) == 0 ? 2 : 1;
        for (int i = 0; i < many; i++) {
            double way = 2 * Math.PI * part(seed, 10 + i);
            double turn = 2 * Math.PI * part(seed, 20 + i);
            double over = Math.cos(turn + 8.5 * age);
            double swing = Math.sin(turn + 5.5 * age);
            double half = size * (i == 0 ? 0.5 + 0.22 * part(seed, 30) : 0.34);
            double far = size * (0.35 + 0.45 * part(seed, 40 + i));
            int kind = part(seed, 50 + i) < 0.6 ? 0 : 2;
            double tall = Math.copySign(Math.max(0.18, Math.abs(over)), over);
            place(g, leaves, over > 0 ? kind : kind + 1, x + Math.cos(way) * far + size * 0.32 * swing,
                    y + Math.sin(way) * far * 0.7 - size * 0.25 + size * (0.5 * age + 0.9 * age * age), half,
                    360 * part(seed, 60 + i) + 45 * swing + 70 * age, tall, alpha * in * (1 - Math.pow(age, 4)));
        }
    }

    /** One picture of a sheet with its middle at (x, y), turned by degrees and flattened by {@code tall} */
    private static void place(GraphicsContext g, TrailSprites.Sheet sheet, int picture, double x, double y,
                              double half, double angle, double tall, double alpha) {
        g.setGlobalAlpha(Math.max(0, alpha));
        if (angle == 0 && tall == 1) {
            sheet.draw(g, picture, x, y, half);
            return;
        }
        g.save();
        g.translate(x, y);
        g.rotate(angle);
        g.scale(1, tall);
        sheet.draw(g, picture, 0, 0, half);
        g.restore();
    }

    private static double step(double from, double to, double x) {
        return Math.max(0, Math.min(1, (x - from) / (to - from)));
    }

    /** A number from 0 to 1 that depends only on the seed and on what it is for. */
    static double part(int seed, int use) {
        int h = seed * 0x9E3779B9 + use * 0x85EBCA6B;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) >>> 1) / (double) (1L << 31);
    }

    // ---- the pictures ----------------------------------------------------------------------------------------------

    /** Makes the pictures now, so that the first move with this trail does not have to wait for them. */
    public static void prepare(Look.Style style, Color own) {
        switch (style) {
            case PLAIN -> { }
            case SKYBORN -> clouds(own);
            case ROYAL -> makeGold();
            case FROZEN -> makeFrost();
            case CELESTIAL -> makeStars();
            case EMBER -> makeEmbers();
            case EMERALD -> makeLeaves();
        }
    }

    private static void makeFrost() {
        if (frost == null) {
            frost = TrailSprites.frost();
        }
    }

    private static void makeStars() {
        if (stars == null) {
            stars = TrailSprites.stars();
        }
    }

    private static void makeEmbers() {
        if (embers == null) {
            embers = TrailSprites.embers();
        }
    }

    private static void makeLeaves() {
        if (leaves == null) {
            leaves = TrailSprites.leaves();
        }
    }

    private static void makeGold() {
        if (feather == null) {
            feather = featherPicture();
            grain = grainPicture();
        }
    }

    private static Image[] clouds(Color own) {
        Image[] had = CLOUDS.get(own);
        if (had != null) {
            return had;
        }
        if (CLOUDS.size() >= 12) {
            CLOUDS.clear(); // never more than a few colours at once
        }
        Image[] made = new Image[PUFFS + 1];
        for (int i = 0; i < PUFFS; i++) {
            made[i] = puffPicture(own, i);
        }
        made[PUFFS] = wispPicture();
        CLOUDS.put(own, made);
        return made;
    }

    /** What colour a picture has at (u, v), both from -1 to 1. */
    private interface Dot {
        int at(double u, double v);
    }

    private static Image picture(Dot dot) {
        int[] pixels = new int[SIZE * SIZE];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = dot.at((i % SIZE + 0.5) * 2 / SIZE - 1, (i / SIZE + 0.5) * 2 / SIZE - 1);
        }
        WritableImage image = new WritableImage(SIZE, SIZE);
        image.getPixelWriter().setPixels(0, 0, SIZE, SIZE, PixelFormat.getIntArgbInstance(), pixels, 0, SIZE);
        return image;
    }

    /** A few round lumps grown together, white where the light falls and blue in the shade below. */
    private static Image puffPicture(Color own, int variant) {
        // most are sky blue; one kind in four has its shade in the player's colour
        Color sky = Color.web("#5C9BE2");
        Color shade = variant == PUFFS - 1 ? own.interpolate(Color.WHITE, 0.25) : sky;
        int lumps = 6;
        double[] cx = new double[lumps];
        double[] cy = new double[lumps];
        double[] cr = new double[lumps];
        for (int i = 0; i < lumps; i++) {
            double a = 2 * Math.PI * (i + 0.6 * part(variant, 50 + i)) / (lumps - 1);
            double far = i == lumps - 1 ? 0 : 0.36 + 0.1 * part(variant, 60 + i);
            cx[i] = Math.cos(a) * far * 1.15;
            cy[i] = Math.sin(a) * far * 0.8;
            cr[i] = i == lumps - 1 ? 0.55 : 0.34 + 0.12 * part(variant, 70 + i);
        }
        return picture((u, v) -> {
            double thick = 0;
            double high = 0;
            for (int i = 0; i < lumps; i++) {
                double dx = (u - cx[i]) / cr[i];
                double dy = (v - cy[i]) / cr[i];
                double in = Math.max(0, 1 - dx * dx - dy * dy);
                thick += in;
                high += in * (-dy * 0.8 - dx * 0.35);
            }
            if (thick <= 0) {
                return 0;
            }
            double light = smooth(-0.55, 0.35, high / (0.35 + thick)) * smooth(0, 0.45, thick);
            return argb(shade.interpolate(Color.WHITE, light), 0.95 * smooth(0, 0.5, thick));
        });
    }

    /** A thin bent stroke of wind, fading at both ends. */
    private static Image wispPicture() {
        Color edge = Color.web("#5C9BE2");
        return picture((u, v) -> {
            double along = Math.max(0, 1 - u * u / 0.9);
            double off = Math.abs(v - 0.34 * (u * u - 0.4)) / (0.03 + 0.12 * along);
            double ink = along * Math.exp(-off * off);
            return argb(edge.interpolate(Color.WHITE, smooth(0.35, 0.9, Math.exp(-off * off))), Math.min(1, 1.3 * ink));
        });
    }

    /** A golden feather from its quill at the left to its tip at the right. */
    private static Image featherPicture() {
        Color dark = Color.web("#8A5510");
        Color mid = Color.web("#E3A72F");
        Color light = Color.web("#FFEFB5");
        return picture((u, v) -> {
            double mirror = v - 0.1 * (1 - u * u); // slightly bent
            double k = (u + 0.55) / 1.5;
            double wide = k <= 0 || k >= 1 ? 0 : 0.36 * Math.pow(Math.sin(Math.PI * Math.pow(k, 0.75)), 0.65);
            double side = Math.abs(mirror);
            double shaft = u < -0.96 || u > 0.85 ? 0 : 1 - smooth(0.012, 0.045, side);
            // the barbs lean towards the tip, with a gap here and there
            double barb = 0.5 + 0.5 * Math.sin((u - side * 0.9) * 42);
            double vane = wide <= 0 ? 0 : 1 - smooth(wide - 0.05, wide, side + 0.035 * barb);
            Color c = mid.interpolate(dark, wide <= 0 ? 1 : 0.75 * Math.pow(side / wide, 3) + 0.22 * barb)
                    .interpolate(light, Math.max(0.85 * shaft, mirror < 0 ? 0.3 * (1 - barb) : 0));
            return argb(c, Math.max(vane, shaft));
        });
    }

    /** One grain of gold: a bright heart in a dark golden rim, so that it shows on light and on dark stone. */
    private static Image grainPicture() {
        Color rim = Color.web("#A86A12");
        Color heart = Color.web("#FFD75E");
        return picture((u, v) -> {
            double r = Math.hypot(u, v);
            return argb(rim.interpolate(heart, 1 - smooth(0.45, 0.9, r)), 1 - smooth(0.75, 1, r));
        });
    }

    private static double smooth(double from, double to, double x) {
        double k = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    private static int argb(Color c, double alpha) {
        return (int) Math.round(255 * alpha) << 24 | (int) Math.round(255 * c.getRed()) << 16
                | (int) Math.round(255 * c.getGreen()) << 8 | (int) Math.round(255 * c.getBlue());
    }
}
