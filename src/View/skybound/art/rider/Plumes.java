package View.skybound.art.rider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

/**
 * Many single feathers in one mesh. Each is a thin lens with a raised shaft, so it catches light on both faces. The
 * first round of {@link #put} calls builds the mesh, later rounds in the same order only move its points.
 */
final class Plumes {

    /** The outline of a feather. */
    enum Cut { BROAD, POINTED, LEAF, RACKET, TRAIN, SMALL }

    private static final class Form {
        float[] at;
        float[] normal;
        float[] uv;
        int[] corners;
    }

    private static final Form[] FORMS = new Form[Cut.values().length];

    static {
        for (Cut c : Cut.values()) {
            FORMS[c.ordinal()] = form(c);
        }
    }

    private final List<Cut> cuts;
    private final List<Integer> kinds;
    private MeshKit kit;
    private float[] points = new float[0];
    private float[] normals = new float[0];
    private int at;
    private int next;
    private TriangleMesh mesh;

    Plumes() {
        cuts = new ArrayList<>();
        kinds = new ArrayList<>();
    }

    /** The same feathers once more, to be moved on their own. */
    Plumes(Plumes like) {
        cuts = like.cuts;
        kinds = like.kinds;
        points = like.points.clone();
        normals = like.normals.clone();
        kit = like.kit();
    }

    private static double width(Cut c, double s) {
        return switch (c) {
            case BROAD, SMALL -> (.50 + .50 * V.soft(0, .45, s)) * round(s, .66, 2);
            case POINTED -> (.45 + .55 * V.soft(0, .4, s)) * round(s, .42, 1.5);
            case LEAF -> (.30 + .70 * V.soft(0, .6, s)) * round(s, .60, 2);
            case RACKET -> Math.max(.15 * (1 - s * .3) * round(s, .8, 2), s < .68 ? 0 : Math.sqrt(Math.max(0, 1 - Math.pow((s - .84) / .16, 2))));
            case TRAIN -> (.20 + .80 * V.soft(.30, .80, s)) * round(s, .78, 2);
        };
    }

    private static double round(double s, double from, double power) {
        return s <= from ? 1 : Math.pow(Math.max(0, 1 - Math.pow((s - from) / (1 - from), power)), 1 / power);
    }

    private static Form form(Cut cut) {
        double[] rows = switch (cut) {
            case SMALL, LEAF -> new double[]{0, .24, .48, .68, .83, .94, 1};
            case RACKET -> new double[]{0, .40, .68, .70, .755, .84, .925, .98, 1};
            case TRAIN -> new double[]{0, .45, .72, .86, .945, .985, 1};
            default -> new double[]{0, .20, .45, .66, .82, .94, 1};
        };
        MeshKit kit = new MeshKit();
        for (int face = 1; face >= -1; face -= 2) {
            int from = kit.used;
            int across = 2;
            int first = kit.count;
            for (double s : rows) {
                for (int i = 0; i <= across; i++) {
                    double t = 2.0 * i / across - 1;
                    double w = width(cut, s);
                    double h = face * (1 - Math.pow(Math.abs(t), 1.6)) * (.35 + .65 * Math.sqrt(w)) * (s == 1 ? 0 : 1);
                    // the blade is cupped a little, as real feathers are
                    kit.point(t * w, s, h - .55 * t * t * w * w, t, s);
                }
            }
            for (int r = 0; r + 1 < rows.length; r++) {
                for (int i = 0; i < across; i++) {
                    int a = first + r * (across + 1) + i;
                    int b = a + across + 1;
                    if (face > 0) {
                        kit.face(a, a + 1, b + 1);
                    } else {
                        kit.face(a, b + 1, a + 1);
                    }
                    if (r + 2 < rows.length) {
                        if (face > 0) {
                            kit.face(a, b + 1, b);
                        } else {
                            kit.face(a, b, b + 1);
                        }
                    }
                }
            }
            kit.soften(from);
            for (int i = first; i < kit.count; i++) {
                if (kit.normals[3 * i] == 0 && kit.normals[3 * i + 1] == 0 && kit.normals[3 * i + 2] == 0) {
                    kit.normal(i, 0, .7, .7 * face);
                }
            }
        }
        Form f = new Form();
        f.at = Arrays.copyOf(kit.points, 3 * kit.count);
        f.normal = Arrays.copyOf(kit.normals, 3 * kit.count);
        f.uv = Arrays.copyOf(kit.uv, 2 * kit.count);
        f.corners = Arrays.copyOf(kit.corners, kit.used);
        return f;
    }

    void begin() {
        at = 0;
        next = 0;
    }

    /**
     * One feather.
     *
     * @param kind its column in the picture
     * @param up the way its outer face looks; need not be exactly square to {@code dir}
     * @param bend how far the tip bends towards {@code up}, as a part of the length
     */
    void put(Cut cut, int kind, double[] root, double[] dir, double[] up, double length, double half, double thick,
             double bend) {
        double[] y = V.unit(dir);
        double[] x = V.unit(V.cross(y, up));
        double[] z = V.cross(x, y);
        Form f = FORMS[cut.ordinal()];
        if (kit == null) {
            cuts.add(cut);
            kinds.add(kind);
            points = Arrays.copyOf(points, at + f.at.length);
            normals = Arrays.copyOf(normals, at + f.at.length);
        } else if (cuts.get(next) != cut) {
            throw new IllegalStateException("feathers in another order");
        }
        next++;
        for (int i = 0; i < f.at.length; i += 3) {
            double s = f.at[i + 1];
            double a = f.at[i] * half;
            double b = s * length;
            double c = f.at[i + 2] * thick + bend * length * s * s;
            double nx = f.normal[i] / half;
            double nz = f.normal[i + 2] / thick;
            double ny = f.normal[i + 1] / length - 2 * bend * s * nz;
            double n = 1 / Math.sqrt(nx * nx + ny * ny + nz * nz + 1e-12);
            for (int k = 0; k < 3; k++) {
                points[at] = (float) (root[k] + x[k] * a + y[k] * b + z[k] * c);
                normals[at++] = (float) ((x[k] * nx + y[k] * ny + z[k] * nz) * n);
            }
        }
    }

    MeshView view(PhongMaterial material) {
        MeshView v = kit().view(material);
        mesh = (TriangleMesh) v.getMesh();
        return v;
    }

    /** The mesh of the first round. */
    private MeshKit kit() {
        if (kit == null) {
            kit = new MeshKit();
            int p = 0;
            for (int i = 0; i < cuts.size(); i++) {
                Form f = FORMS[cuts.get(i).ordinal()];
                int first = kit.count;
                for (int j = 0; j < f.at.length / 3; j++, p += 3) {
                    int v = kit.point(points[p], points[p + 1], points[p + 2],
                            (kinds.get(i) + .5 + .46 * f.uv[2 * j]) / Plumage.KINDS, .004 + .992 * f.uv[2 * j + 1]);
                    kit.normal(v, normals[p], normals[p + 1], normals[p + 2]);
                }
                for (int c : f.corners) {
                    kit.corner(first + c);
                }
            }
            kit.ready();
        }
        return kit;
    }

    /** Ends a later round. */
    void end() {
        mesh.getPoints().set(0, points, 0, points.length);
        mesh.getNormals().set(0, normals, 0, normals.length);
    }

    float[] points() {
        return points;
    }
}
