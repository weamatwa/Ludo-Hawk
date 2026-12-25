package View.skybound.art.rider;

import java.util.Arrays;
import javafx.scene.paint.Material;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

/** Collects points and triangles, gives them soft normals and turns every triangle outwards. */
final class MeshKit {

    float[] points = new float[3 * 256];
    float[] normals = new float[3 * 256];
    float[] uv = new float[2 * 256];
    int[] corners = new int[3 * 512];
    int count;
    int used;
    private int[] faces;

    int point(double x, double y, double z, double u, double v) {
        if (3 * count + 3 > points.length) {
            points = Arrays.copyOf(points, points.length * 2);
            normals = Arrays.copyOf(normals, points.length);
            uv = Arrays.copyOf(uv, uv.length * 2);
        }
        points[3 * count] = (float) x;
        points[3 * count + 1] = (float) y;
        points[3 * count + 2] = (float) z;
        uv[2 * count] = (float) u;
        uv[2 * count + 1] = (float) v;
        return count++;
    }

    void normal(int i, double x, double y, double z) {
        normals[3 * i] = (float) x;
        normals[3 * i + 1] = (float) y;
        normals[3 * i + 2] = (float) z;
    }

    void face(int a, int b, int c) {
        corner(a);
        corner(b);
        corner(c);
    }

    void corner(int a) {
        if (used == corners.length) {
            corners = Arrays.copyOf(corners, corners.length * 2);
        }
        corners[used++] = a;
    }

    void quad(int a, int b, int c, int d) {
        face(a, b, c);
        face(a, c, d);
    }

    /** The size and direction of a triangle, as the cross product of its sides. */
    private double[] facing(int f) {
        double[][] p = new double[3][];
        for (int i = 0; i < 3; i++) {
            int at = 3 * corners[f + i];
            p[i] = V.of(points[at], points[at + 1], points[at + 2]);
        }
        return V.cross(V.sub(p[1], p[0]), V.sub(p[2], p[0]));
    }

    /** Soft normals from the triangles since {@code from}; points in the same place are not joined. */
    void soften(int from) {
        for (int f = from; f < used; f += 3) {
            double[] n = facing(f);
            for (int i = 0; i < 3; i++) {
                for (int k = 0; k < 3; k++) {
                    normals[3 * corners[f + i] + k] += (float) n[k];
                }
            }
        }
        for (int f = from; f < used; f++) {
            int at = 3 * corners[f];
            double[] n = V.unit(V.of(normals[at], normals[at + 1], normals[at + 2]));
            normal(corners[f], n[0], n[1], n[2]);
        }
    }

    /** Turns triangles that look against their normals. */
    void orient() {
        for (int f = 0; f < used; f += 3) {
            double[] n = facing(f);
            double with = 0;
            for (int i = 0; i < 3; i++) {
                for (int k = 0; k < 3; k++) {
                    with += n[k] * normals[3 * corners[f + i] + k];
                }
            }
            if (with < 0) {
                int keep = corners[f + 1];
                corners[f + 1] = corners[f + 2];
                corners[f + 2] = keep;
            }
        }
    }

    /** JavaFX can only move points that belong to a triangle: a lone one at a tip gets a triangle without a size. */
    private void useEveryPoint() {
        boolean[] seen = new boolean[count];
        for (int i = 0; i < used; i++) {
            seen[corners[i]] = true;
        }
        for (int i = 0; i < count; i++) {
            if (!seen[i]) {
                face(i, i, i);
            }
        }
    }

    /**
     * A round tube through the given joints, closed at both ends.
     *
     * @param flat how wide it is compared to its height
     */
    void tube(double[][] joints, double[] radius, int sides, double flat) {
        int from = used;
        int first = count;
        double[] side = V.of(1, 0, 0);
        for (int r = 0; r < joints.length; r++) {
            double[] along = V.unit(V.sub(joints[Math.min(r + 1, joints.length - 1)], joints[Math.max(0, r - 1)]));
            // the frame is carried along the tube, so that it never twists
            side = V.unit(V.add(side, along, -V.dot(side, along)));
            double[] up = V.cross(along, side);
            for (int i = 0; i < sides; i++) {
                double a = 2 * Math.PI * i / sides;
                double[] p = V.add(V.add(joints[r], side, Math.cos(a) * radius[r] * flat), up, Math.sin(a) * radius[r]);
                // never the same place twice: JavaFX loses the light on a triangle without a size in the picture
                point(p[0], p[1], p[2], (double) i / sides, r / (joints.length - 1.0));
            }
        }
        for (int r = 0; r + 1 < joints.length; r++) {
            for (int i = 0; i < sides; i++) {
                int a = first + r * sides + i;
                int b = first + r * sides + (i + 1) % sides;
                quad(a, b, b + sides, a + sides);
            }
        }
        soften(from);
    }

    /** Another size, in the points themselves: under a scaled node JavaFX takes the light away with the size. */
    MeshKit sized(double times) {
        for (int i = 0; i < 3 * count; i++) {
            points[i] *= (float) times;
        }
        return this;
    }

    /** Finishes the triangles; after this only {@link #mesh} may be called, as often as needed. */
    MeshKit ready() {
        orient();
        useEveryPoint();
        faces = new int[3 * used];
        for (int i = 0; i < used; i++) {
            Arrays.fill(faces, 3 * i, 3 * i + 3, corners[i]);
        }
        return this;
    }

    /** A new mesh of its own. */
    TriangleMesh mesh() {
        if (faces == null) {
            ready();
        }
        TriangleMesh m = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        m.getPoints().setAll(points, 0, 3 * count);
        m.getNormals().setAll(normals, 0, 3 * count);
        m.getTexCoords().setAll(uv, 0, 2 * count);
        m.getFaces().setAll(faces);
        return m;
    }

    MeshView view(Material material) {
        return view(mesh(), material);
    }

    static MeshView view(TriangleMesh mesh, Material material) {
        MeshView v = new MeshView(mesh);
        v.setMaterial(material);
        return v;
    }
}
