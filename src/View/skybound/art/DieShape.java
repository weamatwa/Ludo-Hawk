package View.skybound.art;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

/**
 * A die as a real 3D model: a cube with rounded edges, two half edges wide, and a texture with one cell per face.
 * Shape and pips are plain numbers, so a test can check which value is on which face without a window.
 */
public final class DieShape {

    public static final int UP = 0;
    public static final int DOWN = 1;
    public static final int FRONT = 2;
    public static final int BACK = 3;
    public static final int RIGHT = 4;
    public static final int LEFT = 5;

    /** The texture is a grid of faces, in the order of the constants above. */
    public static final int COLUMNS = 3;
    public static final int ROWS = 2;

    /** Outward direction, then the directions of the texture's x and y, for every face (y points down). */
    private static final double[][] FACES = {
            {0, -1, 0, 1, 0, 0, 0, 0, -1}, {0, 1, 0, 1, 0, 0, 0, 0, 1}, {0, 0, -1, 1, 0, 0, 0, 1, 0},
            {0, 0, 1, -1, 0, 0, 0, 1, 0}, {1, 0, 0, 0, 0, 1, 0, 1, 0}, {-1, 0, 0, 0, 0, -1, 0, 1, 0}};

    private static final double ROUND = 0.3;
    private static final int ARC = 5;
    private static final double PIP = 0.165;
    private static final double SPREAD = 0.47;
    /** Width of a face on the painted texture. */
    static final int PX = 160;

    public final float[] points;
    public final float[] normals;
    public final float[] texCoords;
    /** Point, normal and texture index of each corner, three corners per triangle. */
    public final int[] faces;

    public DieShape() {
        // grid lines across a face: the rounded edge, the flat middle, the other rounded edge
        int n = 2 * (ARC + 1);
        double[] line = new double[n];
        for (int i = 0; i <= ARC; i++) {
            double a = Math.PI / 4 * (ARC - i) / ARC;
            line[i] = -(1 - ROUND) - ROUND * Math.tan(a);
            line[n - 1 - i] = -line[i];
        }
        points = new float[6 * n * n * 3];
        normals = new float[points.length];
        texCoords = new float[6 * n * n * 2];
        faces = new int[6 * (n - 1) * (n - 1) * 2 * 9];
        int at = 0;
        for (int f = 0; f < 6; f++) {
            double[] d = FACES[f];
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    int p = f * n * n + j * n + i;
                    double[] v = new double[3];
                    double[] off = new double[3];
                    double len = 0;
                    for (int k = 0; k < 3; k++) {
                        v[k] = d[k] + line[i] * d[3 + k] + line[j] * d[6 + k];
                        double inner = Math.max(-(1 - ROUND), Math.min(1 - ROUND, v[k]));
                        off[k] = v[k] - inner;
                        v[k] = inner;
                        len += off[k] * off[k];
                    }
                    len = Math.sqrt(len);
                    for (int k = 0; k < 3; k++) {
                        normals[3 * p + k] = (float) (off[k] / len);
                        points[3 * p + k] = (float) (v[k] + ROUND * off[k] / len);
                    }
                    texCoords[2 * p] = (float) ((f % COLUMNS + 0.5 + line[i] * 0.495) / COLUMNS);
                    texCoords[2 * p + 1] = (float) ((f / COLUMNS + 0.5 + line[j] * 0.495) / ROWS);
                }
            }
            // which way round is outward depends on the face's two texture directions
            double turn = d[0] * (d[4] * d[8] - d[5] * d[7]) + d[1] * (d[5] * d[6] - d[3] * d[8])
                    + d[2] * (d[3] * d[7] - d[4] * d[6]);
            for (int j = 0; j < n - 1; j++) {
                for (int i = 0; i < n - 1; i++) {
                    int a = f * n * n + j * n + i;
                    int[] quad = turn > 0 ? new int[]{a, a + 1, a + n + 1, a, a + n + 1, a + n}
                            : new int[]{a, a + n + 1, a + 1, a, a + n, a + n + 1};
                    for (int p : quad) {
                        faces[at++] = p;
                        faces[at++] = p;
                        faces[at++] = p;
                    }
                }
            }
        }
    }

    /** The value on each face: a common die whose opposite faces add up to 7, or 1 to 3 twice for Boost. */
    public static int[] values(int sides) {
        return sides == 3 ? new int[]{1, 1, 2, 2, 3, 3} : new int[]{1, 6, 2, 5, 3, 4};
    }

    /** Which pixels of the texture belong to a pip, for faces {@code px} pixels wide. */
    public static boolean[] pipMask(int[] values, int px) {
        boolean[] mask = new boolean[COLUMNS * ROWS * px * px];
        for (int i = 0; i < mask.length; i++) {
            double[] c = local(i, px);
            mask[i] = pipDistance(values[(int) c[2]], c[0], c[1]) < 0;
        }
        return mask;
    }

    /** Position of a texture pixel on its face, -1 to 1 each way, and the face. */
    private static double[] local(int i, int px) {
        int x = i % (COLUMNS * px);
        int y = i / (COLUMNS * px);
        return new double[]{(x % px + 0.5) / px * 2 - 1, (y % px + 0.5) / px * 2 - 1,
                x / px + COLUMNS * (y / px)};
    }

    /** Distance to the edge of the nearest pip, negative inside; large on a blank face (value 0). */
    private static double pipDistance(int n, double x, double y) {
        double best = 9;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                boolean on = i == 0 ? j == 0 && n % 2 == 1 : j == 0 ? n == 6 : n >= 4 || n >= 2 && i == -j;
                if (on) {
                    best = Math.min(best, Math.hypot(x - i * SPREAD, y - j * SPREAD) - PIP);
                }
            }
        }
        return best;
    }

    // ---- JavaFX --------------------------------------------------------------------------------------------------

    public TriangleMesh mesh() {
        TriangleMesh m = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        m.getPoints().setAll(points);
        m.getNormals().setAll(normals);
        m.getTexCoords().setAll(texCoords);
        m.getFaces().setAll(faces);
        return m;
    }

    /** Ivory with dark pips, or navy with gold pips and a fine gold line for the multiplier die. */
    public static PhongMaterial material(int[] values, boolean navy) {
        return material(values, navy, Look.Style.PLAIN);
    }

    /**
     * The same in the given style. The two dice stay easy to tell apart in every style. This paints the whole texture:
     * use {@link DieSkins} for materials that are kept.
     */
    public static PhongMaterial material(int[] values, boolean navy, Look.Style style) {
        return material(image(skin(values, navy, style)), image(bump(values)), navy, style);
    }

    static PhongMaterial material(Image skin, Image bump, boolean navy, Look.Style style) {
        PhongMaterial m = new PhongMaterial(Color.WHITE);
        m.setDiffuseMap(skin);
        m.setBumpMap(bump);
        // brightness and size of the shine: crystal, lacquer and ice are smooth, stone and wood nearly dull
        double[] shine = switch (style) {
            case PLAIN -> navy ? new double[]{0.5, 38} : new double[]{0.28, 26};
            case SKYBORN, ROYAL -> navy ? new double[]{0.55, 56} : new double[]{0.3, 40};
            case FROZEN, CELESTIAL -> navy ? new double[]{0.5, 60} : new double[]{0.3, 48};
            case EMBER, EMERALD -> navy ? new double[]{0.25, 22} : new double[]{0.16, 18};
        };
        m.setSpecularColor(Color.gray(shine[0]));
        m.setSpecularPower(shine[1]);
        return m;
    }

    /** The colours of the texture, one ARGB number per pixel. Slow, but needs no JavaFX thread. */
    static int[] skin(int[] values, boolean navy, Look.Style style) {
        Color body = navy ? Color.web("#23395A") : Color.web("#FBF5E6");
        Color pip = navy ? Color.web("#E9C46F") : Color.web("#1B2A40");
        Color line = navy ? Color.web("#C79A45") : Color.web("#E6DAC0");
        int[] skin = new int[COLUMNS * ROWS * PX * PX];
        double soft = 1.4 / PX;
        for (int i = 0; i < skin.length; i++) {
            double[] c = local(i, PX);
            int value = values[(int) c[2]];
            double d = pipDistance(value, c[0], c[1]);
            double qx = Math.max(0, Math.abs(c[0]) - 0.52);
            double qy = Math.max(0, Math.abs(c[1]) - 0.52);
            double edge = Math.abs(Math.hypot(qx, qy) - 0.26);
            if (style != Look.Style.PLAIN) {
                skin[i] = argb(DieSkins.colour(style, navy, (int) c[2], value, c[0], c[1], d, edge, soft));
                continue;
            }
            Color col = body.interpolate(line, 1 - step(edge - 0.012, soft));
            // a pip is a shallow bowl: a little darker toward its rim
            Color bowl = pip.interpolate(navy ? Color.web("#9A6F26") : Color.BLACK, Math.max(0, 1 + d / 0.09) * 0.45);
            skin[i] = argb(col.interpolate(bowl, 1 - step(d, soft)));
        }
        return skin;
    }

    /** The bowls of the pips as a bump map; the same for every style. */
    static int[] bump(int[] values) {
        int[] bump = new int[COLUMNS * ROWS * PX * PX];
        for (int i = 0; i < bump.length; i++) {
            double[] c = local(i, PX);
            int value = values[(int) c[2]];
            double d = pipDistance(value, c[0], c[1]);
            double slope = d < 0 && d > -0.09 ? 0.55 * (1 + d / 0.09) : 0;
            double e = 0.004;
            double gx = (pipDistance(value, c[0] + e, c[1]) - d) / e;
            double gy = (pipDistance(value, c[0], c[1] + e) - d) / e;
            bump[i] = argb(Color.color(unit(0.5 - 0.5 * slope * gx), unit(0.5 - 0.5 * slope * gy),
                    unit(0.5 + 0.5 * Math.sqrt(1 - slope * slope))));
        }
        return bump;
    }

    static Image image(int[] argb) {
        WritableImage img = new WritableImage(COLUMNS * PX, ROWS * PX);
        img.getPixelWriter().setPixels(0, 0, COLUMNS * PX, ROWS * PX, PixelFormat.getIntArgbInstance(), argb, 0,
                COLUMNS * PX);
        return img;
    }

    static double step(double d, double soft) {
        return unit(d / soft + 0.5);
    }

    static double unit(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static int argb(Color c) {
        return 0xFF000000 | (int) Math.round(c.getRed() * 255) << 16 | (int) Math.round(c.getGreen() * 255) << 8
                | (int) Math.round(c.getBlue() * 255);
    }
}
