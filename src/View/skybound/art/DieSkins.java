package View.skybound.art;

import View.skybound.art.Look.Style;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 * The finished materials of both dice in one style, made once and shared. The pixels are worked out on a background
 * thread ({@link #prepare}); only the short step of putting them into pictures happens on the JavaFX thread.
 */
public final class DieSkins {

    private static final int[][] FACES = {new int[6], DieShape.values(6), DieShape.values(3)};

    /** Pixels waiting to become pictures: three bump maps, then the step and multiplier dice of each style. */
    private static final FutureTask<int[][]> BUMPS = new FutureTask<>(() -> new int[][]{
            DieShape.bump(FACES[0]), DieShape.bump(FACES[1]), DieShape.bump(FACES[2])});
    private static final Map<Style, FutureTask<int[][]>> PIXELS = new EnumMap<>(Style.class);
    private static final Map<Style, DieSkins> READY = new EnumMap<>(Style.class);
    private static Image[] bumps;
    private static boolean started;

    static {
        for (Style s : Style.values()) {
            PIXELS.put(s, new FutureTask<>(() -> new int[][]{
                    DieShape.skin(FACES[0], false, s), DieShape.skin(FACES[1], false, s),
                    DieShape.skin(FACES[0], true, s), DieShape.skin(FACES[1], true, s),
                    DieShape.skin(FACES[2], true, s)}));
        }
    }

    public final PhongMaterial stepBlank;
    public final PhongMaterial step;
    public final PhongMaterial multiplierBlank;
    /** The multiplier die with 1 to 6. */
    public final PhongMaterial ultra;
    /** The multiplier die with 1 to 3. */
    public final PhongMaterial boost;

    private DieSkins(int[][] skins, Style style) {
        stepBlank = DieShape.material(DieShape.image(skins[0]), bumps[0], false, style);
        step = DieShape.material(DieShape.image(skins[1]), bumps[1], false, style);
        multiplierBlank = DieShape.material(DieShape.image(skins[2]), bumps[0], true, style);
        ultra = DieShape.material(DieShape.image(skins[3]), bumps[1], true, style);
        boost = DieShape.material(DieShape.image(skins[4]), bumps[2], true, style);
    }

    /** Starts working out every style in the background, so that no turn has to wait. JavaFX thread. */
    public static void prepare() {
        if (started) {
            return;
        }
        started = true;
        List<FutureTask<int[][]>> work = List.copyOf(PIXELS.values());
        Thread t = new Thread(() -> {
            BUMPS.run();
            work.forEach(FutureTask::run);
        }, "dice skins");
        t.setDaemon(true);
        t.start();
    }

    /** Whether {@link #of} answers at once; if not, the work goes on in the background. JavaFX thread. */
    public static boolean isReady(Style style) {
        prepare();
        return READY.containsKey(style) || BUMPS.isDone() && PIXELS.get(style).isDone();
    }

    /** The materials of {@code style}. JavaFX thread. */
    public static DieSkins of(Style style) {
        DieSkins done = READY.get(style);
        if (done == null) {
            if (bumps == null) {
                int[][] b = finish(BUMPS);
                bumps = new Image[]{DieShape.image(b[0]), DieShape.image(b[1]), DieShape.image(b[2])};
            }
            done = new DieSkins(finish(PIXELS.get(style)), style);
            READY.put(style, done);
            PIXELS.remove(style);
        }
        return done;
    }

    /** What the background thread worked out, or does it here if it has not begun. */
    private static int[][] finish(FutureTask<int[][]> task) {
        task.run();
        try {
            return task.get();
        } catch (InterruptedException | ExecutionException e) {
            throw new IllegalStateException("Dice could not be painted", e);
        }
    }

    // ---- the paint of the bought styles --------------------------------------------------------------------------

    /** Cuts through a crystal face: direction and distance of straight lines. */
    private static final double[][] CUTS = {{0.35, 0.30}, {1.25, -0.34}, {2.15, 0.42}, {2.85, -0.52}};

    /** The colours of one die: the face, its outer part, the fine line round it, a pip and the pip's own rim. */
    record Paint(Color body, Color rim, Color line, Color pip, Color bowl) { }

    private static final Paint SKYBORN_STEP = paint("#EDF7FF", "#BFDDF4", "#FFFFFF", "#123C96", "#081F5C");
    private static final Paint SKYBORN_MULTIPLIER = paint("#1746A6", "#0D2C74", "#8FD8FF", "#F2FBFF", "#A9DBFA");
    private static final Paint ROYAL_STEP = paint("#FDF4DF", "#F0DFBB", "#C48F2C", "#17120E", "#000000");
    private static final Paint ROYAL_MULTIPLIER = paint("#1D1A18", "#0B0A0A", "#D9A63C", "#F3CB68", "#B07F28");
    private static final Paint FROZEN_STEP = paint("#CDEBF3", "#B4DDE9", "#FFFFFF", "#063444", "#021A24");
    private static final Paint FROZEN_MULTIPLIER = paint("#0D4C60", "#093646", "#BDEFF8", "#FFFFFF", "#BFE6EE");
    private static final Paint CELESTIAL_STEP = paint("#EFEAFC", "#D5C9F2", "#7C62C6", "#24135E", "#120736");
    private static final Paint CELESTIAL_MULTIPLIER = paint("#17123F", "#0B0826", "#A796F0", "#FFF0B8", "#D9B766");
    private static final Paint EMBER_STEP = paint("#EFE5DB", "#D8C9BC", "#C4511F", "#2B0D06", "#120402");
    private static final Paint EMBER_MULTIPLIER = paint("#251B18", "#110C0B", "#E8641C", "#FFEBB5", "#F2B45A");
    private static final Paint EMERALD_STEP = paint("#F0DDB6", "#DDBF8A", "#1F7A4B", "#0C3321", "#041A0F");
    private static final Paint EMERALD_MULTIPLIER = paint("#17442F", "#0C2B1C", "#C9A95B", "#FBF3D2", "#D3C08A");
    private static final Color GLOW = Color.web("#6CC4FF");
    private static final Color DEEP_GLOW = Color.web("#4FA8F5");
    private static final Color SHADE = Color.web("#8DBFE8");
    private static final Color DEEP_SHADE = Color.web("#071C52");
    private static final Color DEEP_VEIN = Color.web("#8FCBFF");

    private static Paint paint(String body, String rim, String line, String pip, String bowl) {
        return new Paint(Color.web(body), Color.web(rim), Color.web(line), Color.web(pip), Color.web(bowl));
    }

    /** The colours of a bought style. */
    static Paint paint(Style style, boolean multiplier) {
        return switch (style) {
            case PLAIN -> throw new IllegalArgumentException("The plain dice have their own paint");
            case SKYBORN -> multiplier ? SKYBORN_MULTIPLIER : SKYBORN_STEP;
            case ROYAL -> multiplier ? ROYAL_MULTIPLIER : ROYAL_STEP;
            case FROZEN -> multiplier ? FROZEN_MULTIPLIER : FROZEN_STEP;
            case CELESTIAL -> multiplier ? CELESTIAL_MULTIPLIER : CELESTIAL_STEP;
            case EMBER -> multiplier ? EMBER_MULTIPLIER : EMBER_STEP;
            case EMERALD -> multiplier ? EMERALD_MULTIPLIER : EMERALD_STEP;
        };
    }

    /**
     * One point of a face.
     *
     * @param face which of the six faces, so that no two neighbours have the same cracks or stars
     * @param x -1 to 1 across the face, like {@code y}
     * @param pip distance to the nearest pip, negative inside
     * @param edge distance to the fine line that runs round the face
     */
    static Color colour(Style style, boolean multiplier, int face, int value, double x, double y, double pip,
                        double edge, double soft) {
        Paint p = paint(style, multiplier);
        double out = DieShape.unit((Math.max(Math.abs(x), Math.abs(y)) - 0.35) / 0.6);
        Color c = p.body.interpolate(p.rim, out * out);
        // nothing is drawn close to a pip, so it stays easy to count
        double free = DieShape.unit((pip - 0.03) / 0.09);
        double line = 0.014;
        switch (style) {
            case PLAIN -> { }
            case SKYBORN -> {
                c = crystal(c, multiplier, x, y, free, soft);
                double glow = Math.exp(-Math.pow(edge / 0.075, 2)) * (multiplier ? 0.42 : 0.5);
                c = c.interpolate(multiplier ? DEEP_GLOW : GLOW, glow);
            }
            case ROYAL -> {
                Color ink = p.line.interpolate(p.body, multiplier ? 0.5 : 0.52);
                c = c.interpolate(ink, feather(value, x, y, soft));
                line = 0.02;
            }
            case FROZEN -> c = DieSurface.ice(c, multiplier, face, x, y, free, soft);
            case CELESTIAL -> c = DieSurface.sky(c, multiplier, face, value, x, y, free, soft);
            case EMBER -> c = DieSurface.lava(c, multiplier, face, x, y, free, soft);
            case EMERALD -> c = DieSurface.wood(c, multiplier, face, value, x, y, free, soft);
        }
        c = c.interpolate(p.line, 1 - DieShape.step(edge - line, soft));
        if (style == Style.ROYAL && !multiplier) {
            c = c.interpolate(p.line, 1 - DieShape.step(pip - 0.045, soft));
        }
        Color bowl = p.pip.interpolate(p.bowl, Math.max(0, 1 + pip / 0.09) * 0.45);
        return c.interpolate(bowl, 1 - DieShape.step(pip, soft));
    }

    /** Flat cuts, each a little lighter or darker than the next, with a thin bright vein between them. */
    private static Color crystal(Color c, boolean deep, double x, double y, double free, double soft) {
        int cell = 0;
        double vein = 9;
        for (double[] cut : CUTS) {
            double d = x * Math.cos(cut[0]) + y * Math.sin(cut[0]) - cut[1];
            cell = cell * 2 + (d > 0 ? 1 : 0);
            vein = Math.min(vein, Math.abs(d));
        }
        double tone = (cell * 7 % 5 - 2) / 2.0;
        c = c.interpolate(tone > 0 ? Color.WHITE : deep ? DEEP_SHADE : SHADE,
                Math.abs(tone) * (deep ? 0.2 : 0.3) * free);
        return c.interpolate(deep ? DEEP_VEIN : Color.WHITE,
                (1 - DieShape.step(vein - 0.004, soft)) * (deep ? 0.45 : 0.8) * free);
    }

    /**
     * How much of a feather lies on this point: one in each corner that holds no pip, its tip outward. Slim and drawn
     * in a faint ink, because a round bright one would look like a pip on a small die.
     */
    private static double feather(int value, double x, double y, double soft) {
        if (value >= 4 || value >= 2 && x * y < 0) {
            return 0;
        }
        double along = (Math.abs(x) + Math.abs(y)) / Math.sqrt(2);
        double across = (Math.abs(x) - Math.abs(y)) / Math.sqrt(2);
        double t = (along - 0.4) / 0.56;
        if (t < -0.25 || t > 1) {
            return 0;
        }
        double shaft = 1 - DieShape.step(Math.abs(across) - 0.012, soft);
        if (t < 0) {
            return shaft;
        }
        double half = 0.085 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.8)), 0.7);
        double vane = 1 - DieShape.step(Math.abs(across) - half, soft);
        // the barbs leave the shaft at an angle; the shaft itself is a gap with a line in it
        double barb = Math.abs(((along - Math.abs(across) * 0.9) / 0.09 % 1 + 1) % 1 - 0.5);
        double gap = Math.max(DieShape.unit((0.14 - barb) / 0.06) * DieShape.unit(Math.abs(across) / 0.04),
                1 - DieShape.unit((Math.abs(across) - 0.014) / 0.012));
        return vane * (1 - 0.85 * gap);
    }

    /** The same decoration for the flat painted die, on a face from -40 to 40. */
    static void engrave(GraphicsContext g, Style style, boolean multiplier, int value) {
        g.save();
        switch (style) {
            case PLAIN -> { }
            case SKYBORN -> cutCorners(g, multiplier);
            case ROYAL -> feathers(g, multiplier ? ROYAL_MULTIPLIER.line : ROYAL_STEP.line, value);
            case FROZEN -> DieSurface.frost(g, multiplier);
            case CELESTIAL -> DieSurface.stars(g, multiplier, value);
            case EMBER -> DieSurface.cracks(g, multiplier, value);
            case EMERALD -> DieSurface.leaves(g, multiplier, value);
        }
        g.restore();
    }

    /** The corners cut off, as on a gem. */
    private static void cutCorners(GraphicsContext g, boolean multiplier) {
        g.setStroke(multiplier ? DEEP_VEIN : SHADE);
        g.setGlobalAlpha(g.getGlobalAlpha() * 0.45);
        g.setLineWidth(1);
        for (int k = 0; k < 4; k++) {
            g.strokeLine(-38, -12, -12, -38);
            g.rotate(90);
        }
    }

    private static void feathers(GraphicsContext g, Color ink, int value) {
        g.setStroke(ink);
        g.setGlobalAlpha(g.getGlobalAlpha() * 0.5);
        for (int k = 0; k < 4; k++) {
            // k 0 is the corner at the lower right, then clockwise
            if (value < 2 || value < 4 && k % 2 == 0) {
                g.save();
                g.rotate(45);
                g.setLineWidth(1);
                g.strokeLine(12, 0, 38, 0);
                for (int b = 0; b < 5; b++) {
                    double reach = 4 - 0.6 * Math.abs(b - 1.5);
                    g.strokeLine(18 + b * 3.4, 0, 18 + b * 3.4 + reach * 0.8, reach);
                    g.strokeLine(18 + b * 3.4, 0, 18 + b * 3.4 + reach * 0.8, -reach);
                }
                g.restore();
            }
            g.rotate(90);
        }
    }
}
