package View.skybound.art.rider;

import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

/**
 * Body, neck and head in one smooth skin. It is made of slices from the belly to the crown; each slice moves as a stiff
 * whole, so the neck bends without seams. JavaFX takes long to draw a mesh after its points have changed, so only the
 * slices of the neck move by points; the body and the head are carried by their nodes.
 */
final class Skin {

    static final int AROUND = 36;
    private static final int UNDER = 7;
    private static final int LEVEL = 25;
    private static final int CROWN = 9;
    static final int SLICES = UNDER + LEVEL + CROWN;

    private final BirdShape shape;
    private final double[][] middle;
    /** How much each slice follows the neck, the head and the chest. */
    private final double[] neck;
    private final double[] head;
    private final double[] chest;
    private final float[] rest;
    private final float[] restNormal;
    private final float[] points;
    private final float[] normals;
    /** Length along the skin from the belly, 0 to 1; pictures use it as their height. */
    final double[] along;
    double length;
    /** The first slice that belongs to the head, and the first one that bends. */
    private int crown;
    private int bendFrom;
    private MeshKit[] kits;
    private TriangleMesh trunk;
    private TriangleMesh skull;
    private double shownChest;
    private double shownFall;
    private final double[] turn = new double[9];
    private final double[] whole = new double[9];
    /** The turn and shift of the body, the head and the collar after the last pose. */
    final double[] bodyTurn = new double[9];
    final double[] bodyAt = new double[3];
    final double[] headTurn = new double[9];
    final double[] headAt = new double[3];
    final double[] collarTurn = new double[9];
    final double[] collarAt = new double[3];

    Skin(BirdShape shape) {
        this.shape = shape;
        middle = new double[SLICES][];
        neck = new double[SLICES];
        head = new double[SLICES];
        chest = new double[SLICES];
        along = new double[SLICES];
        rest = new float[SLICES * (AROUND + 1) * 3];
        restNormal = new float[rest.length];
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
            for (int i = 0; i <= AROUND / 2; i++) {
                double[] p = shape.surface(o, V.aim(180 + 360.0 * i / AROUND, up));
                double[] n = shape.normal(p);
                for (int k = 0; k < 3; k++) {
                    // the other half is the same in the mirror
                    int sign = k == 0 ? -1 : 1;
                    rest[at(s, i) + k] = (float) p[k];
                    restNormal[at(s, i) + k] = (float) n[k];
                    rest[at(s, AROUND - i) + k] = (float) (sign * p[k]);
                    restNormal[at(s, AROUND - i) + k] = (float) (sign * n[k]);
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
            if (neck[s] == 0 && head[s] == 0) {
                bendFrom = s + 1;
            }
            if (neck[s] < 1 || head[s] < 1) {
                crown = s + 1;
            }
        }
        points = rest.clone();
        normals = restNormal.clone();
        kits = new MeshKit[]{part(0, crown), part(crown, SLICES - 1)};
    }

    /** Another skin of the same shape that bends by itself. */
    Skin(Skin like) {
        shape = like.shape;
        middle = like.middle;
        neck = like.neck;
        head = like.head;
        chest = like.chest;
        along = like.along;
        rest = like.rest;
        restNormal = like.restNormal;
        crown = like.crown;
        bendFrom = like.bendFrom;
        kits = like.kits;
        points = rest.clone();
        normals = restNormal.clone();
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

    /** The part that stands on the legs and the part that goes with the head; they share one slice. */
    MeshView[] views(PhongMaterial material) {
        MeshView[] v = {kits[0].view(material), kits[1].view(material)};
        trunk = (TriangleMesh) v[0].getMesh();
        skull = (TriangleMesh) v[1].getMesh();
        return v;
    }

    private MeshKit part(int from, int to) {
        MeshKit kit = new MeshKit();
        for (int s = from; s <= to; s++) {
            for (int i = 0; i <= AROUND; i++) {
                int at = at(s, i);
                int p = kit.point(rest[at], rest[at + 1], rest[at + 2], (double) i / AROUND, along[s]);
                kit.normal(p, restNormal[at], restNormal[at + 1], restNormal[at + 2]);
                if (s > from && i > 0) {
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
        return kit.ready();
    }

    /**
     * Bends the neck and finds where the body, the head and the collar go.
     *
     * @param wide how much the body's node is stretched sideways by breathing, and {@code deep} forward; the top of
     *     the neck takes it back, so that it always meets the head
     */
    void pose(double[] f, double wide, double deep) {
        V.turn(bodyTurn, f[Feelings.LEAN], 0, 0);
        // the body leans over its legs
        double hip = .34;
        bodyAt[1] = hip - bodyTurn[4] * hip - f[Feelings.SINK];
        bodyAt[2] = -bodyTurn[7] * hip;
        double chestOut = f[Feelings.CHEST];
        int first = chestOut == shownChest ? bendFrom : 0;
        double x = 0;
        double y = middle[bendFrom - 1][1];
        double z = middle[bendFrom - 1][2];
        for (int s = first; s <= crown; s++) {
            V.turn(turn, f[Feelings.NECK] * neck[s] + f[Feelings.HEAD] * head[s], f[Feelings.YAW] * head[s],
                    f[Feelings.ROLL] * head[s]);
            double[] o = middle[s];
            if (s >= bendFrom) {
                double dy = o[1] - middle[s - 1][1];
                double dz = o[2] - middle[s - 1][2];
                x += turn[1] * dy + turn[2] * dz;
                y += turn[4] * dy + turn[5] * dz;
                z += turn[7] * dy + turn[8] * dz;
            }
            double cy = s < bendFrom ? o[1] : y;
            double cz = s < bendFrom ? o[2] : z;
            double out = 1 + chest[s] * .03 * chestOut;
            double ahead = 1 + chest[s] * .17 * chestOut;
            double backX = 1 / V.mix(1, wide, neck[s]);
            double backZ = 1 / V.mix(1, deep, neck[s]);
            for (int i = 0; i <= AROUND; i++) {
                int at = at(s, i);
                double px = rest[at] * out;
                double py = rest[at + 1] - o[1];
                double pz = rest[at + 2] - o[2];
                pz *= pz > 0 ? ahead : 1;
                points[at] = (float) ((x + turn[0] * px + turn[1] * py + turn[2] * pz) * backX);
                points[at + 1] = (float) (cy + turn[3] * px + turn[4] * py + turn[5] * pz);
                points[at + 2] = (float) ((cz + turn[6] * px + turn[7] * py + turn[8] * pz) * backZ);
                double nx = restNormal[at];
                double ny = restNormal[at + 1];
                double nz = restNormal[at + 2];
                normals[at] = (float) (turn[0] * nx + turn[1] * ny + turn[2] * nz);
                normals[at + 1] = (float) (turn[3] * nx + turn[4] * ny + turn[5] * nz);
                normals[at + 2] = (float) (turn[6] * nx + turn[7] * ny + turn[8] * nz);
            }
            if (s == collarSlice()) {
                // the medallion hangs lower than the chain and is pushed out with the chest
                keep(o, x, cy, cz, collarTurn, collarAt, 1 + .09 * chestOut);
            }
        }
        keep(middle[crown], x, y, z, headTurn, headAt, 1);
        int from = at(first, 0);
        int count = at(crown + 1, 0) - from;
        trunk.getPoints().set(from, points, from, count);
        trunk.getNormals().set(from, normals, from, count);
        shownChest = chestOut;
        layPeak(shape.rider == Rider.CARDINAL ? Math.max(0, -f[Feelings.CREST]) : 0);
    }

    /** The slice that carries the collar; never below the neck, so that it is part of every pose. */
    private int collarSlice() {
        int s = (int) Math.round((shape.collar - shape.low) / (shape.head[1] - shape.low) * LEVEL - .5) + UNDER;
        return Math.max(bendFrom, Math.min(crown, s));
    }

    /** The cardinal's head runs up into its crest; when the crest lies down, this part goes with it. */
    private void layPeak(double fall) {
        if (fall == shownFall) {
            return;
        }
        shownFall = fall;
        // the slice shared with the neck stays: the peak is far above it
        int from = at(crown + 1, 0);
        for (int at = from; at < rest.length; at += 3) {
            double bow = Feathering.bow(rest[at + 1], fall);
            points[at + 1] = (float) (rest[at + 1] - .75 * bow);
            points[at + 2] = (float) (rest[at + 2] - bow);
        }
        skull.getPoints().set(from - at(crown, 0), points, from, rest.length - from);
    }

    /** Remembers the turn and shift that carry a resting point with a slice of the leaning body. */
    private void keep(double[] o, double x, double y, double z, double[] turnOut, double[] shift, double push) {
        V.times(bodyTurn, turn, whole);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                turnOut[3 * r + c] = whole[3 * r + c] * (c == 2 ? push : 1);
            }
            shift[r] = bodyTurn[3 * r] * x + bodyTurn[3 * r + 1] * y + bodyTurn[3 * r + 2] * z + bodyAt[r]
                    - whole[3 * r + 1] * o[1] - whole[3 * r + 2] * o[2];
        }
    }

    float[] points() {
        return points;
    }
}
