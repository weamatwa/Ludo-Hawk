package View.skybound.art.rider;

import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

/**
 * Body, neck and head in one smooth skin. It is made of slices from the belly to the crown; each slice moves as a stiff
 * whole, so the neck bends without seams and a pose costs one short loop.
 */
final class Skin {

    static final int AROUND = 36;
    private static final int UNDER = 7;
    private static final int LEVEL = 25;
    private static final int CROWN = 9;
    static final int SLICES = UNDER + LEVEL + CROWN;

    private final BirdShape shape;
    private final double[][] middle = new double[SLICES][];
    /** How much each slice follows the neck, the head and the chest. */
    private final double[] neck = new double[SLICES];
    private final double[] head = new double[SLICES];
    private final double[] chest = new double[SLICES];
    private final float[] rest = new float[SLICES * (AROUND + 1) * 3];
    private final float[] restNormal = new float[rest.length];
    private final float[] points = new float[rest.length];
    private final float[] normals = new float[rest.length];
    /** Length along the skin from the belly, 0 to 1; pictures use it as their height. */
    final double[] along = new double[SLICES];
    double length;
    private TriangleMesh mesh;
    private final double[] turn = new double[9];
    private final double[] bend = new double[9];
    private final double[] body = new double[9];
    /** The head's and the collar's turn and shift after the last pose. */
    final double[] headTurn = new double[9];
    final double[] headAt = new double[3];
    final double[] collarTurn = new double[9];
    final double[] collarAt = new double[3];

    Skin(BirdShape shape) {
        this.shape = shape;
        double[] foot = V.of(0, shape.low, shape.lowZ);
        for (int s = 0; s < SLICES; s++) {
            double up = 0;
            double[] o;
            if (s < UNDER) {
                o = foot;
                up = -90 + 78.0 * s / (UNDER - 1);
            } else if (s < UNDER + LEVEL) {
                double y = V.mix(shape.low, shape.head[1], (s - UNDER + .5) / LEVEL);
                o = V.of(0, y, shape.middle(y));
            } else {
                o = V.of(0, shape.head[1], shape.middle(shape.head[1]));
                up = 6 + 84.0 * (s - UNDER - LEVEL) / (CROWN - 1);
            }
            middle[s] = o;
            double top = s >= UNDER + LEVEL ? 9 : o[1];
            neck[s] = V.soft(shape.neck, shape.nape + .06, top);
            head[s] = V.soft(shape.nape - .12, shape.nape + .10, top);
            chest[s] = s < UNDER ? 0 : V.soft(.45, .80, top) * V.soft(shape.collar + .10, shape.collar - .16, top);
            for (int i = 0; i <= AROUND; i++) {
                double[] p = shape.surface(o, V.aim(180 + 360.0 * i / AROUND, up));
                double[] n = shape.normal(p);
                for (int k = 0; k < 3; k++) {
                    rest[at(s, i) + k] = (float) p[k];
                    restNormal[at(s, i) + k] = (float) n[k];
                }
            }
            if (s > 0) {
                // measured on the side, where it is never pinched
                double[] step = V.sub(rest(s, AROUND / 4), rest(s - 1, AROUND / 4));
                length += Math.sqrt(V.dot(step, step));
                along[s] = length;
            }
        }
        for (int s = 0; s < SLICES; s++) {
            along[s] /= length;
        }
    }

    private static int at(int slice, int i) {
        return 3 * (slice * (AROUND + 1) + i);
    }

    private double[] rest(int s, int i) {
        int at = at(s, i);
        return V.of(rest[at], rest[at + 1], rest[at + 2]);
    }

    /** The resting skin under a point of the picture: {@code u} once around from the back, {@code v} from the belly. */
    void place(double u, double v, double[] out) {
        int s = 0;
        while (s < SLICES - 2 && along[s + 1] < v) {
            s++;
        }
        double t = V.clamp((v - along[s]) / (along[s + 1] - along[s]));
        double a = V.clamp(u) * AROUND;
        int i = Math.min(AROUND - 1, (int) a);
        double f = a - i;
        for (int k = 0; k < 3; k++) {
            out[k] = V.mix(V.mix(rest[at(s, i) + k], rest[at(s, i + 1) + k], f),
                    V.mix(rest[at(s + 1, i) + k], rest[at(s + 1, i + 1) + k], f), t);
        }
    }

    MeshView view(PhongMaterial material) {
        MeshKit kit = new MeshKit();
        for (int s = 0; s < SLICES; s++) {
            for (int i = 0; i <= AROUND; i++) {
                int at = at(s, i);
                int p = kit.point(rest[at], rest[at + 1], rest[at + 2], (double) i / AROUND, along[s]);
                kit.normal(p, restNormal[at], restNormal[at + 1], restNormal[at + 2]);
                if (s > 0 && i > 0) {
                    int below = p - AROUND - 1;
                    if (s > 1) {
                        kit.face(below - 1, below, p);
                    }
                    if (s < SLICES - 1) {
                        kit.face(below - 1, p, p - 1);
                    }
                }
            }
        }
        MeshView v = kit.view(material);
        mesh = (TriangleMesh) v.getMesh();
        return v;
    }

    /** The body's own turn and shift for a pose: it leans over its legs. */
    void body(double[] f, double[] turnOut, double[] shift) {
        V.turn(turnOut, f[Feelings.LEAN], 0, 0);
        double hip = .34;
        shift[0] = 0;
        shift[1] = hip - turnOut[4] * hip - f[Feelings.SINK];
        shift[2] = -turnOut[7] * hip;
    }

    void pose(double[] f, double breath) {
        double[] shift = new double[3];
        body(f, body, shift);
        double fall = shape.rider == Rider.CARDINAL ? Math.max(0, -f[Feelings.CREST]) : 0;
        double x = 0;
        double y = 0;
        double z = 0;
        for (int s = 0; s < SLICES; s++) {
            V.turn(bend, f[Feelings.NECK] * neck[s] + f[Feelings.HEAD] * head[s], f[Feelings.YAW] * head[s],
                    f[Feelings.ROLL] * head[s]);
            V.times(body, bend, turn);
            double[] o = middle[s];
            if (s == 0) {
                x = shift[0] + turn[1] * o[1] + turn[2] * o[2];
                y = shift[1] + turn[4] * o[1] + turn[5] * o[2];
                z = shift[2] + turn[7] * o[1] + turn[8] * o[2];
            } else {
                double dy = o[1] - middle[s - 1][1];
                double dz = o[2] - middle[s - 1][2];
                x += turn[1] * dy + turn[2] * dz;
                y += turn[4] * dy + turn[5] * dz;
                z += turn[7] * dy + turn[8] * dz;
            }
            double wide = 1 + chest[s] * (.012 * breath + .03 * f[Feelings.CHEST]);
            double deep = 1 + chest[s] * (.020 * breath + .17 * f[Feelings.CHEST]);
            for (int i = 0; i <= AROUND; i++) {
                int at = at(s, i);
                double px = rest[at] * wide;
                double py = rest[at + 1] - o[1];
                double pz = rest[at + 2] - o[2];
                if (fall > 0) {
                    double bow = Feathering.bow(rest[at + 1], fall);
                    pz -= bow;
                    py -= bow * .5;
                }
                pz *= pz > 0 ? deep : 1;
                points[at] = (float) (x + turn[0] * px + turn[1] * py + turn[2] * pz);
                points[at + 1] = (float) (y + turn[3] * px + turn[4] * py + turn[5] * pz);
                points[at + 2] = (float) (z + turn[6] * px + turn[7] * py + turn[8] * pz);
                double nx = restNormal[at];
                double ny = restNormal[at + 1];
                double nz = restNormal[at + 2];
                normals[at] = (float) (turn[0] * nx + turn[1] * ny + turn[2] * nz);
                normals[at + 1] = (float) (turn[3] * nx + turn[4] * ny + turn[5] * nz);
                normals[at + 2] = (float) (turn[6] * nx + turn[7] * ny + turn[8] * nz);
            }
            if (s >= UNDER && s < UNDER + LEVEL && Math.abs(o[1] - shape.collar) <= .5 * (shape.head[1] - shape.low) / LEVEL + 1e-9) {
                // the medallion hangs lower than the chain and is pushed out with the chest
                double push = 1 + .55 * (.17 * f[Feelings.CHEST] + .02 * breath);
                for (int k = 2; k < 9; k += 3) {
                    turn[k] *= push;
                }
                x -= turn[2] * o[2] * (1 - 1 / push);
                keep(o, x, y, z, collarTurn, collarAt);
            }
        }
        keep(middle[SLICES - 1], x, y, z, headTurn, headAt);
        mesh.getPoints().set(0, points, 0, points.length);
        mesh.getNormals().set(0, normals, 0, normals.length);
    }

    /** Remembers the turn and shift that carry a resting point with this slice. */
    private void keep(double[] o, double x, double y, double z, double[] turnOut, double[] shift) {
        System.arraycopy(turn, 0, turnOut, 0, 9);
        shift[0] = x - turn[1] * o[1] - turn[2] * o[2];
        shift[1] = y - turn[4] * o[1] - turn[5] * o[2];
        shift[2] = z - turn[7] * o[1] - turn[8] * o[2];
    }

    float[] points() {
        return points;
    }
}
