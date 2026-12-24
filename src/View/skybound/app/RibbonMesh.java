package View.skybound.app;

import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

import java.util.Random;

/** The shapes and pictures of the Sky Chronicle: the ribbon, the light curtain under it, the gem and the ring. */
final class RibbonMesh {

    static final double WIDTH = 92;
    private static final double THICK = 15;
    private static final int SIDES = 12;
    private static final double CURTAIN = 330;

    private RibbonMesh() {
    }

    /** The band through knots {@code from} to {@code to}, an oval in cross-section, lying flat across its lane. */
    static MeshView band(RibbonPath path, int from, int to) {
        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        int rings = to - from + 1;
        for (int i = 0; i <= SIDES; i++) {
            mesh.getTexCoords().addAll((float) i / SIDES, 0.5f);
        }
        for (int r = 0; r < rings; r++) {
            int k = from + r;
            double x = path.x(path.knots().get(k).roll());
            double y = -RibbonPath.HEIGHT * path.knots().get(k).value();
            double[] t = tangent(path, k);
            // up from the band, in the plane of its lane
            double ux = t[1];
            double uy = -t[0];
            for (int i = 0; i < SIDES; i++) {
                double a = 2 * Math.PI * i / SIDES;
                double across = Math.cos(a) * WIDTH / 2;
                double up = Math.sin(a) * THICK / 2;
                mesh.getPoints().addAll((float) (x + ux * up), (float) (y + uy * up), (float) across);
                double nz = Math.cos(a) / WIDTH;
                double nu = Math.sin(a) / THICK;
                double n = Math.hypot(nz, nu);
                mesh.getNormals().addAll((float) (ux * nu / n), (float) (uy * nu / n), (float) (nz / n));
            }
        }
        for (int r = 0; r + 1 < rings; r++) {
            for (int i = 0; i < SIDES; i++) {
                int a = r * SIDES + i;
                int b = r * SIDES + (i + 1) % SIDES;
                quad(mesh, a, b, a + SIDES, b + SIDES, i, i + 1, i, i + 1);
            }
        }
        MeshView v = new MeshView(mesh);
        v.setCullFace(CullFace.NONE);
        return v;
    }

    /** The direction of the line at a knot: halfway between the pieces before and after it. */
    private static double[] tangent(RibbonPath path, int k) {
        double[] a = direction(path, Math.max(0, k - 1), k);
        double[] b = direction(path, k, Math.min(path.knots().size() - 1, k + 1));
        double x = a[0] + b[0];
        double y = a[1] + b[1];
        double n = Math.hypot(x, y);
        return n < 1e-9 ? new double[]{1, 0} : new double[]{x / n, y / n};
    }

    private static double[] direction(RibbonPath path, int a, int b) {
        if (a == b) {
            return new double[]{0, 0};
        }
        double x = path.x(path.knots().get(b).roll()) - path.x(path.knots().get(a).roll());
        double y = -RibbonPath.HEIGHT * (path.knots().get(b).value() - path.knots().get(a).value());
        double n = Math.hypot(x, y);
        return new double[]{x / n, y / n};
    }

    /** The light falling from the band, see-through and fading out below. */
    static MeshView curtain(RibbonPath path, int from, int to) {
        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        mesh.getNormals().addAll(0, -1, 0);
        for (int k = from; k <= to; k++) {
            float x = (float) path.x(path.knots().get(k).roll());
            float y = (float) (-RibbonPath.HEIGHT * path.knots().get(k).value());
            mesh.getPoints().addAll(x, y, 0, x, (float) (y + CURTAIN), 0);
            float u = (float) ((x + RibbonPath.LENGTH / 2) / RibbonPath.LENGTH * 3);
            mesh.getTexCoords().addAll(u, 0.01f, u, 0.99f);
        }
        for (int i = 0; i + 1 <= to - from; i++) {
            int a = i * 2;
            int[][] t = {{a, a + 1, a + 2}, {a + 2, a + 1, a + 3}};
            for (int[] f : t) {
                mesh.getFaces().addAll(f[0], 0, f[0], f[1], 0, f[1], f[2], 0, f[2]);
            }
        }
        MeshView v = new MeshView(mesh);
        v.setCullFace(CullFace.NONE);
        v.setMouseTransparent(true);
        return v;
    }

    private static void quad(TriangleMesh m, int a, int b, int c, int d, int ta, int tb, int tc, int td) {
        m.getFaces().addAll(a, a, ta, b, b, tb, c, c, tc, b, b, tb, d, d, td, c, c, tc);
    }

    /** An eight-sided gem around the origin. */
    static MeshView gem(double radius) {
        TriangleMesh m = new TriangleMesh();
        float r = (float) radius;
        float h = r * 1.45f;
        m.getTexCoords().addAll(0.5f, 0.5f);
        m.getPoints().addAll(0, -h, 0, r, 0, 0, 0, 0, r, -r, 0, 0, 0, 0, -r, 0, h, 0);
        for (int i = 0; i < 4; i++) {
            int a = 1 + i;
            int b = 1 + (i + 1) % 4;
            m.getFaces().addAll(0, 0, a, 0, b, 0, 5, 0, b, 0, a, 0);
        }
        for (int i = 0; i < 8; i++) {
            m.getFaceSmoothingGroups().addAll(0); // flat facets
        }
        MeshView v = new MeshView(m);
        v.setCullFace(CullFace.NONE);
        return v;
    }

    /** A ring around the direction of the game. */
    static MeshView ring(double radius, double thick) {
        int n = 56;
        int s = 10;
        TriangleMesh m = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        m.getTexCoords().addAll(0.5f, 0.5f);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            for (int j = 0; j < s; j++) {
                double b = 2 * Math.PI * j / s;
                double out = radius + Math.cos(b) * thick;
                m.getPoints().addAll((float) (Math.sin(b) * thick), (float) (Math.cos(a) * out),
                        (float) (Math.sin(a) * out));
                m.getNormals().addAll((float) Math.sin(b), (float) (Math.cos(a) * Math.cos(b)),
                        (float) (Math.sin(a) * Math.cos(b)));
            }
        }
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < s; j++) {
                int a = i * s + j;
                int b = i * s + (j + 1) % s;
                int c = (i + 1) % n * s + j;
                int d = (i + 1) % n * s + (j + 1) % s;
                quad(m, a, b, c, d, 0, 0, 0, 0);
            }
        }
        MeshView v = new MeshView(m);
        v.setCullFace(CullFace.NONE);
        return v;
    }

    /** The colours around the band: the player's own, or with {@code trim} along both edges. */
    static Image bandPicture(Color c, Color trim) {
        int w = 192;
        WritableImage img = new WritableImage(w, 4);
        PixelWriter p = img.getPixelWriter();
        for (int x = 0; x < w; x++) {
            // 1 at the two edges of the band, 0 in the middle of its upper and lower side
            double edge = Math.abs(Math.cos(2 * Math.PI * x / w));
            Color body = c.interpolate(Color.WHITE, 0.16 * (1 - edge));
            Color at = trim != null && edge > 0.80 ? trim : body;
            for (int y = 0; y < 4; y++) {
                p.setColor(x, y, at);
            }
        }
        return img;
    }

    /** Upright rays of uneven strength that fade out below. */
    static Image curtainPicture(Color c, double strength) {
        int w = 512;
        int h = 96;
        Random r = new Random(7);
        double[] wave = new double[]{r.nextDouble() * 6, r.nextDouble() * 6, r.nextDouble() * 6};
        WritableImage img = new WritableImage(w, h);
        PixelWriter p = img.getPixelWriter();
        for (int x = 0; x < w; x++) {
            double a = 2 * Math.PI * x / w;
            double ray = 0.72 + 0.28 * (Math.sin(a * 7 + wave[0]) * 0.5 + Math.sin(a * 17 + wave[1]) * 0.3
                    + Math.sin(a * 31 + wave[2]) * 0.2);
            for (int y = 0; y < h; y++) {
                double down = 1 - (double) y / (h - 1);
                p.setColor(x, y, new Color(c.getRed(), c.getGreen(), c.getBlue(),
                        Ease.clamp(strength * ray * Math.pow(down, 1.7))));
            }
        }
        return img;
    }
}
