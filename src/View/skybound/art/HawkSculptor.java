package View.skybound.art;

import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.LightBase;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static java.lang.Math.*;

/**
 * The hawk as a 3D model: a feathered body, a head that turns, a tail that fans, wings of single feathers on three
 * bones, and legs whose claws open and close. One unit is about the length of its body; it looks along +X and up is
 * -Y. {@link #pose} bends it; the model itself knows nothing about where it flies.
 */
public final class HawkSculptor {

    /**
     * How the hawk holds itself.
     *
     * @param beat the wing beat, 0 to 1: up in the first half, down in the second
     * @param effort how far the wings beat, 0 (gliding) to 1
     * @param fold 0 wings spread, 1 wings against the body
     * @param reach the legs: 0 tucked under the tail, 1 stretched down
     * @param grip the claws: 0 open, 1 closed
     * @param tail 0 narrow, 1 a wide fan (braking)
     * @param headTurn -1 to 1, left or right
     * @param raise 0 to 1: the wings beat higher, which keeps a piece in the claws in sight
     * @param pitch how far the body is raised, in degrees; stretched legs stay upright under it
     */
    public record Pose(double beat, double effort, double fold, double reach, double grip, double tail,
                       double headTurn, double raise, double pitch) { }

    private static final Color DARK = Color.web("#19110F");
    private static final Color BROWN = Color.web("#3B2419");
    private static final Color RUST = Color.web("#8A4526");
    private static final Color BUFF = Color.web("#D9A468");
    private static final Color CREAM = Color.web("#F6E4C0");
    private static final Color SKIN = Color.web("#D9A02A");

    /** The body as oval rings from the tail to the neck: {x, middle y, half height, half width}. */
    private static final double[][] BODY = {{-.42, .03, .03, .045}, {-.34, .02, .075, .095}, {-.22, .01, .125, .145},
            {-.06, .01, .170, .185}, {.10, .005, .195, .205}, {.23, -.015, .185, .190}, {.33, -.045, .150, .155},
            {.41, -.07, .125, .128}, {.46, -.08, .112, .115}};

    private static final int KINDS = 6;
    private static final int PRIMARY = 0;
    private static final int SECONDARY = 1;
    private static final int COVERT = 2;
    private static final int SHOULDER = 3;
    private static final int UNDER = 4;
    private static final int TAIL = 5;

    /** The points of one feather, and the part of its length and half width they are at. */
    private static final double[][] OUTLINE = {{0, -.35}, {0, .35}, {.3, -.95}, {.3, .95}, {.66, -.92}, {.66, .92},
            {.92, -.5}, {.92, .5}, {1, 0}};
    private static final int[] FEATHER_FACES = {0, 1, 2, 2, 1, 3, 2, 3, 4, 4, 3, 5, 4, 5, 6, 6, 5, 7, 6, 7, 8};

    private final Group root = new Group();
    private final Group head = new Group();
    private final Rotate headTurn = new Rotate(0, Rotate.Y_AXIS);
    /** Keeps the head nearly level when the body is raised, as birds of prey do. */
    private final Rotate headLevel = new Rotate(0, Rotate.Z_AXIS);
    private final Feathers[] wings = {new Feathers(), new Feathers()};
    private final Feathers tail = new Feathers();
    private final Tube[] arms = {new Tube(4), new Tube(4)};
    private final List<Leg> legs = new ArrayList<>();
    private Pose shown;

    public HawkSculptor() {
        PhongMaterial plumage = matte(featherPicture());
        PhongMaterial body = matte(bodyPicture());
        root.getChildren().add(loft(BODY, body));
        for (int i = 0; i < 2; i++) {
            root.getChildren().addAll(wings[i].view(plumage), arms[i].view(solid(BROWN, 6)));
        }
        root.getChildren().add(tail.view(plumage));
        buildHead();
        for (int side = -1; side <= 1; side += 2) {
            legs.add(new Leg(side));
        }
        pose(new Pose(.25, 0, 0, 0, 0, .3, 0, 0, 0));
    }

    public Group node() {
        return root;
    }

    /** Where a held piece hangs, between the claws, for a leg reach of 1. */
    public static double gripDepth() {
        return .56;
    }

    /** The light the model is painted for: a warm sun from the upper left and a cool one from below. */
    public static List<LightBase> lights() {
        DirectionalLight sun = new DirectionalLight(Color.web("#D9CDB8"));
        sun.setDirection(new Point3D(.5, .75, .6));
        DirectionalLight sky = new DirectionalLight(Color.web("#3E4E60"));
        sky.setDirection(new Point3D(-.8, -.1, .4));
        return List.of(sun, sky, new AmbientLight(Color.gray(.34)));
    }

    // ---- bending -------------------------------------------------------------------------------------------------

    public void pose(Pose p) {
        headTurn.setAngle(55 * p.headTurn());
        Pose still = new Pose(p.beat(), p.effort(), p.fold(), p.reach(), p.grip(), p.tail(), 0, p.raise(), p.pitch());
        if (still.equals(shown)) {
            return; // sitting: only the head moves, and the feathers need no work
        }
        shown = still;
        double lift = sin(2 * PI * p.beat()) * p.effort();
        // the outer wing follows the arm a little later, which makes the beat look soft
        double late = sin(2 * PI * p.beat() - .9) * p.effort();
        for (int i = 0; i < 2; i++) {
            wing(i, i == 0 ? -1 : 1, lift, late, p.fold(), p.raise());
        }
        tail(p.tail());
        headLevel.setAngle(.85 * max(0, p.pitch()));
        for (Leg l : legs) {
            l.bend(p.reach(), p.grip(), rad(p.pitch()) * p.reach());
        }
    }

    private void wing(int index, int side, double lift, double late, double fold, double raise) {
        double open = 1 - fold;
        double[] rise = {rad(14 + 26 * raise + 42 * lift) * open, rad(5 + 24 * raise + 24 * lift + 26 * late) * open,
                rad(-3 + 14 * raise + 52 * late) * open};
        // half folded, the wing sweeps back; the last part of the way lays every feather along the body
        double lay = fold * fold * (3 - 2 * fold);
        double[] plan = {rad(mix(-16, -50, fold)), rad(mix(30, 14, fold)), rad(mix(-6, -62, fold))};
        double[] length = {.27, .33, .25};
        double[][] joint = new double[4][];
        joint[0] = new double[]{.20, -.075, .10 * side};
        for (int i = 0; i < 3; i++) {
            double[] d = along(plan[i], rise[i], side);
            joint[i + 1] = new double[]{joint[i][0] + d[0] * length[i], joint[i][1] + d[1] * length[i],
                    joint[i][2] + d[2] * length[i]};
        }
        double[][] bones = {joint[0], lerp(joint[1], flank(-.02, 60, -.02, side), lay),
                lerp(joint[2], flank(.22, 88, -.02, side), lay), lerp(joint[3], flank(.02, 92, -.02, side), lay)};
        arms[index].set(bones, new double[]{.045, .032, .024, .008});

        Feathers f = wings[index];
        f.begin();
        // the long outer feathers fan out from the hand like fingers
        for (int i = 0; i < 10; i++) {
            double k = i / 9.0;
            double a = rad(-93 + 88 * pow(k, 1.05) - 40 * fold * k);
            place(f, PRIMARY, lerp(joint[2], joint[3], .94 * k), along(a, rise[2] + rad(5) * k * open, side),
                    normal(rise[2], side), .54 + .15 * sin(PI * min(1, k * .7)), mix(.056 - .012 * k, .036, lay),
                    .004 + .0022 * i, .05 * open * (1 + late) * k, lay, side, .03 - .012 * i, 98 - 3.2 * i,
                    .46 + .022 * i, .012 + .0016 * i);
        }
        for (int i = 0; i < 12; i++) {
            double k = i / 11.0;
            double r = mix(rise[1], rise[2], max(0, k - .6));
            place(f, SECONDARY, lerp(joint[1], joint[2], k), along(rad(-96 + 3 * k - 12 * fold), r * .5, side),
                    normal(r, side), .50 + .04 * k * k, .054, .001 + .0018 * i, .015, lay, side, .10 - .012 * i,
                    88 - 4 * i, .40, .024 + .0012 * i);
        }
        for (int i = 0; i < 8; i++) {
            double k = i / 7.0;
            place(f, SECONDARY, lerp(joint[0], joint[1], k), along(rad(mix(-99, -96, k) + 6 * fold), 0, side),
                    normal(rise[0] * .6, side), .45 + .05 * k, .058, -.002 + .0015 * i, .01, lay, side, .06 - .01 * i,
                    50 - 3 * i, .34, .040 + .001 * i);
        }
        // three rows of smaller feathers over them, like roof tiles, and one row below
        row(f, joint, rise, side, fold, lay, COVERT, 24, .31, .040, .018, .02, .15);
        row(f, joint, rise, side, fold, lay, SHOULDER, 24, .20, .038, .030, .03, .21);
        row(f, joint, rise, side, fold, lay, SHOULDER, 24, .13, .036, .040, .05, .26);
        row(f, joint, rise, side, fold, lay, UNDER, 22, .31, .036 * (1 - .8 * lay), -.018, -.03, .12);
        // the feathers of the back that close the gap between the wing and the body
        for (int i = 0; i < 7; i++) {
            double[] at = flank(.23 - .045 * i, 34 + 3 * i, .012, side);
            f.add(COVERT, at, unit(new double[]{-1, .10, (.16 - .03 * i) * side}), new double[]{0, -.9, .43 * side},
                    .25, .05, .012 + .002 * (7 - i), .01);
        }
        f.end();
    }

    /**
     * One wing feather: where the spread wing has it, blended by {@code lay} with its place on the folded wing, given
     * by where it starts on the body's side ({@code x}, {@code around} in degrees from the back), its length there and
     * how far off the body it lies.
     */
    private static void place(Feathers f, int kind, double[] at, double[] dir, double[] up, double length, double half,
                              double above, double curl, double lay, int side, double x, double around,
                              double foldedLength, double off) {
        if (lay <= 0) {
            f.add(kind, at, dir, up, length, half, above, curl);
            return;
        }
        double[] from = flank(x, around, off, side);
        double[] to = flank(x - foldedLength, mix(around, 40, .55), off, side);
        double t = rad(around);
        double[] out = {0, -cos(t), sin(t) * side};
        f.add(kind, lerp(at, from, lay), unit(lerp(dir, unit(sub(to, from)), lay)), unit(lerp(up, out, lay)),
                mix(length, foldedLength, lay), half, above * (1 - lay), curl * (1 - lay));
    }

    private static void row(Feathers f, double[][] joint, double[] rise, int side, double fold, double lay, int kind,
                            int n, double len, double width, double above, double ahead, double foldedX) {
        for (int i = 0; i < n; i++) {
            double k = 3.0 * i / (n - 1);
            int s = min(2, (int) k);
            double part = k - s;
            double r = rise[s] + (s < 2 ? (rise[s + 1] - rise[s]) * max(0, part - .5) : 0);
            double a = (s < 2 ? -95 : -92 + 50 * part) - 14 * fold;
            double[] dir = along(rad(a), r * .6, side);
            // it starts a little in front of the bone, so the bone never shows from above
            double[] at = lerp(joint[s], joint[s + 1], part);
            for (int c = 0; c < 3; c++) {
                at[c] -= dir[c] * ahead;
            }
            double l = len * (s == 2 ? 1 - .45 * part : 1);
            place(f, kind, at, dir, normal(r, side), l, width, above + .0006 * (i % 2), .012 * signum(above), lay, side,
                    foldedX - .05 * abs(k / 1.5 - 1), 100 - 24 * k, len, above > 0 ? .034 + above * .5 : .006);
        }
    }

    /** A point on the body's side: {@code x} along it, {@code around} degrees from the back, {@code off} its skin. */
    private static double[] flank(double x, double around, double off, int side) {
        int i = 0;
        while (i < BODY.length - 2 && BODY[i + 1][0] < x) {
            i++;
        }
        double k = max(0, min(1, (x - BODY[i][0]) / (BODY[i + 1][0] - BODY[i][0])));
        double a = rad(around);
        return new double[]{x, mix(BODY[i][1], BODY[i + 1][1], k) - cos(a) * (mix(BODY[i][2], BODY[i + 1][2], k) + off),
                sin(a) * (mix(BODY[i][3], BODY[i + 1][3], k) + off) * side};
    }

    private void tail(double spread) {
        tail.begin();
        int n = 9;
        for (int i = 0; i < n; i++) {
            double k = 2.0 * i / (n - 1) - 1;
            double a = k * rad(13 + 30 * spread);
            double[] dir = {-cos(a), .04, sin(a)};
            tail.add(TAIL, new double[]{-.36, .0, k * .035}, dir, new double[]{0, -1, 0}, .40 - .03 * k * k, .062,
                    .010 - .009 * abs(k), .02);
        }
        for (int i = 0; i < 7; i++) {
            double k = i / 3.0 - 1;
            double a = k * rad(9 + 20 * spread);
            tail.add(COVERT, new double[]{-.27, -.055, k * .05}, new double[]{-cos(a), .20, sin(a)},
                    new double[]{0, -1, 0}, .24, .042, .012, .01);
        }
        tail.end();
    }

    /** A direction in the wing's plane: {@code plan} turns it forward, {@code rise} lifts its outward part. */
    private static double[] along(double plan, double rise, int side) {
        return new double[]{sin(plan), -cos(plan) * sin(rise), cos(plan) * cos(rise) * side};
    }

    private static double[] normal(double rise, int side) {
        return new double[]{0, -cos(rise), -sin(rise) * side};
    }

    // ---- feathers ------------------------------------------------------------------------------------------------

    /** Many feathers in one mesh; their number and order never change, only their places. */
    private static final class Feathers {
        final TriangleMesh mesh = new TriangleMesh();
        float[] points = new float[0];
        final List<Float> grow = new ArrayList<>();
        int at;
        boolean built;

        MeshView view(PhongMaterial m) {
            MeshView v = new MeshView(mesh);
            v.setMaterial(m);
            v.setCullFace(CullFace.NONE);
            return v;
        }

        void begin() {
            at = 0;
        }

        void add(int kind, double[] root, double[] dir, double[] up, double length, double half, double above,
                 double curl) {
            double[] side = cross(dir, up);
            double n = max(1e-9, sqrt(side[0] * side[0] + side[1] * side[1] + side[2] * side[2]));
            int first = at / 3;
            for (double[] o : OUTLINE) {
                double l = o[0] * length;
                double w = o[1] * half / n;
                double h = above + curl * o[0] * o[0] * length + half * .16 * (1 - abs(o[1]));
                for (int i = 0; i < 3; i++) {
                    float v = (float) (root[i] + dir[i] * l + side[i] * w + up[i] * h);
                    if (built) {
                        points[at] = v;
                    } else {
                        grow.add(v);
                    }
                    at++;
                }
                if (!built) {
                    mesh.getTexCoords().addAll((float) ((kind + .5 + .46 * o[1]) / KINDS), (float) (.01 + .98 * o[0]));
                }
            }
            if (!built) {
                for (int i = 0; i < FEATHER_FACES.length; i += 3) {
                    int a = first + FEATHER_FACES[i];
                    int b = first + FEATHER_FACES[i + 1];
                    int c = first + FEATHER_FACES[i + 2];
                    mesh.getFaces().addAll(a, a, b, b, c, c);
                    mesh.getFaceSmoothingGroups().addAll(1);
                }
            }
        }

        void end() {
            if (!built) {
                points = new float[grow.size()];
                for (int i = 0; i < points.length; i++) {
                    points[i] = grow.get(i);
                }
                grow.clear();
                mesh.getPoints().setAll(points);
                built = true;
            } else {
                mesh.getPoints().set(0, points, 0, points.length);
            }
        }
    }

    /** A round bone through a few joints that can move. */
    private static final class Tube {
        static final int SIDES = 8;
        final TriangleMesh mesh = new TriangleMesh();
        final float[] points;

        Tube(int rings) {
            points = new float[rings * SIDES * 3];
            mesh.getTexCoords().addAll(0, 0);
            mesh.getPoints().addAll(points, 0, points.length);
            for (int r = 0; r + 1 < rings; r++) {
                for (int i = 0; i < SIDES; i++) {
                    int a = r * SIDES + i;
                    int b = r * SIDES + (i + 1) % SIDES;
                    mesh.getFaces().addAll(a, 0, b, 0, a + SIDES, 0, b, 0, b + SIDES, 0, a + SIDES, 0);
                    mesh.getFaceSmoothingGroups().addAll(1, 1);
                }
            }
        }

        MeshView view(PhongMaterial m) {
            MeshView v = new MeshView(mesh);
            v.setMaterial(m);
            v.setCullFace(CullFace.NONE);
            return v;
        }

        void set(double[][] joint, double[] radius) {
            int at = 0;
            for (int r = 0; r < joint.length; r++) {
                double[] d = sub(joint[min(r + 1, joint.length - 1)], joint[max(0, r - 1)]);
                double[] a = unit(cross(d, abs(d[1]) > .9 * len(d) ? new double[]{1, 0, 0} : new double[]{0, 1, 0}));
                double[] b = unit(cross(d, a));
                for (int i = 0; i < SIDES; i++) {
                    double t = 2 * PI * i / SIDES;
                    for (int k = 0; k < 3; k++) {
                        points[at++] = (float) (joint[r][k] + (a[k] * cos(t) + b[k] * sin(t)) * radius[r]);
                    }
                }
            }
            mesh.getPoints().set(0, points, 0, points.length);
        }
    }

    // ---- head and legs -------------------------------------------------------------------------------------------

    private void buildHead() {
        // flat on top and wide at the brows
        head.getChildren().add(loft(new double[][]{{-.10, .045, .095, .105}, {-.05, .018, .112, .118},
                {.0, .008, .112, .120}, {.05, .010, .100, .108}, {.09, .020, .078, .080}, {.12, .030, .052, .050}},
                matte(headPicture())));
        // a deep hooked beak: yellow at its root, dark over the hook
        head.getChildren().add(loft(new double[][]{{.090, .026, .066, .062}, {.124, .028, .062, .050}}, solid(SKIN, 20)));
        head.getChildren().add(loft(new double[][]{{.120, .026, .061, .048}, {.155, .036, .054, .037},
                {.183, .062, .040, .024}, {.194, .104, .022, .013}, {.186, .142, .004, .004}},
                solid(Color.web("#25262B"), 40)));
        for (int side = -1; side <= 1; side += 2) {
            // the dark stripe behind the eye, the eye, and the heavy brow that makes it frown
            Sphere stripe = ball(head, .000, .016, .090 * side, .036, solid(DARK, 4));
            stripe.setScaleX(1.9);
            stripe.setScaleY(.6);
            stripe.setScaleZ(.85);
            ball(head, .062, .000, .086 * side, .031, solid(Color.web("#F5A300"), 60));
            ball(head, .072, .002, .1015 * side, .0175, solid(Color.web("#0B0A0C"), 90));
            Sphere brow = ball(head, .056, -.032, .084 * side, .038, solid(DARK, 4));
            brow.setScaleX(1.75);
            brow.setScaleY(.36);
            brow.setScaleZ(.9);
            brow.setRotationAxis(Rotate.Z_AXIS);
            brow.setRotate(24);
        }
        head.setTranslateX(.50);
        head.setTranslateY(-.105);
        head.getTransforms().addAll(headLevel, headTurn);
        root.getChildren().add(head);
    }

    private static Sphere ball(Group to, double x, double y, double z, double r, PhongMaterial m) {
        Sphere s = new Sphere(r, 16);
        s.setTranslateX(x);
        s.setTranslateY(y);
        s.setTranslateZ(z);
        s.setMaterial(m);
        to.getChildren().add(s);
        return s;
    }

    private final class Leg {
        final int side;
        final Tube thigh = new Tube(4);
        final Tube shank = new Tube(3);
        final Tube[] toes = new Tube[4];
        final Tube[] claws = new Tube[4];

        Leg(int side) {
            this.side = side;
            PhongMaterial skin = solid(SKIN, 24);
            PhongMaterial horn = solid(Color.web("#1B1B20"), 60);
            root.getChildren().addAll(thigh.view(solid(BUFF, 4)), shank.view(skin));
            for (int i = 0; i < 4; i++) {
                toes[i] = new Tube(4);
                claws[i] = new Tube(4);
                root.getChildren().addAll(toes[i].view(skin), claws[i].view(horn));
            }
        }

        void bend(double reach, double grip, double pitch) {
            double[] hip = {-.02, .07, .075 * side};
            double[] knee = lerp(new double[]{-.14, .13, .08 * side}, new double[]{.03, .23, .085 * side}, reach);
            double[] foot = lerp(new double[]{-.33, .13, .055 * side}, new double[]{.0, .43, .075 * side}, reach);
            knee = upright(hip, knee, pitch);
            foot = upright(hip, foot, pitch);
            thigh.set(new double[][]{hip, lerp(hip, knee, .4), lerp(hip, knee, .8), lerp(knee, foot, .18)},
                    new double[]{.095, .100, .072, .034});
            shank.set(new double[][]{lerp(knee, foot, .1), lerp(knee, foot, .6), foot}, new double[]{.032, .027, .031});
            // three toes forward, one back; closing, they bend in under the foot
            double[] turn = {-34, 0, 34, 180};
            for (int i = 0; i < 4; i++) {
                double a = rad(turn[i]);
                double[] out = {cos(a), 0, sin(a)};
                double down = mix(rad(12), rad(48), grip) + (1 - reach) * rad(30);
                double long1 = i == 3 ? .07 : .092;
                double[] p1 = go(foot, out, down, long1, pitch);
                double[] p2 = go(p1, out, down + rad(mix(10, 52, grip)), long1 * .85, pitch);
                double[] p3 = go(p2, out, down + rad(mix(38, 104, grip)), .050, pitch);
                double[] p4 = go(p3, out, down + rad(mix(66, 140, grip)), .050, pitch);
                toes[i].set(new double[][]{foot, lerp(foot, p1, .6), p1, p2}, new double[]{.028, .027, .025, .020});
                claws[i].set(new double[][]{lerp(p1, p2, .9), p2, p3, p4}, new double[]{.015, .019, .013, .001});
            }
        }

        private static double[] go(double[] from, double[] out, double down, double length, double pitch) {
            double[] to = {from[0] + out[0] * cos(down) * length, from[1] + sin(down) * length,
                    from[2] + out[2] * cos(down) * length};
            return upright(from, to, pitch);
        }

        /** {@code p} turned about {@code pivot} against the body's pitch. */
        private static double[] upright(double[] pivot, double[] p, double pitch) {
            double x = p[0] - pivot[0];
            double y = p[1] - pivot[1];
            return new double[]{pivot[0] + x * cos(pitch) - y * sin(pitch), pivot[1] + x * sin(pitch) + y * cos(pitch),
                    p[2]};
        }
    }

    // ---- shapes and pictures -------------------------------------------------------------------------------------

    /** A closed skin over oval rings {x, middle y, half height, half width}; the picture goes once around it. */
    private static MeshView loft(double[][] rings, PhongMaterial m) {
        int n = 28;
        TriangleMesh mesh = new TriangleMesh();
        for (double[] r : rings) {
            double u = (r[0] - rings[0][0]) / (rings[rings.length - 1][0] - rings[0][0]);
            for (int i = 0; i <= n; i++) {
                double a = 2 * PI * i / n; // from the top around
                mesh.getPoints().addAll((float) r[0], (float) (r[1] - cos(a) * r[2]), (float) (sin(a) * r[3]));
                mesh.getTexCoords().addAll((float) max(0, min(1, u)), (float) i / n);
            }
        }
        for (int r = 0; r + 1 < rings.length; r++) {
            for (int i = 0; i < n; i++) {
                int a = r * (n + 1) + i;
                int b = a + n + 1;
                mesh.getFaces().addAll(a, a, b, b, a + 1, a + 1, a + 1, a + 1, b, b, b + 1, b + 1);
                mesh.getFaceSmoothingGroups().addAll(1, 1);
            }
        }
        MeshView v = new MeshView(mesh);
        v.setMaterial(m);
        v.setCullFace(CullFace.NONE);
        return v;
    }

    private static PhongMaterial matte(Image picture) {
        PhongMaterial m = new PhongMaterial(Color.WHITE);
        m.setDiffuseMap(picture);
        m.setSpecularColor(Color.gray(.10));
        m.setSpecularPower(12);
        return m;
    }

    private static PhongMaterial solid(Color c, double shine) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSpecularColor(Color.gray(min(.7, shine / 90)));
        m.setSpecularPower(max(4, shine));
        return m;
    }

    /** One column for every kind of feather, root at the top. */
    private static Image featherPicture() {
        int w = 96;
        int h = 256;
        Canvas c = new Canvas(w * KINDS, h);
        GraphicsContext g = c.getGraphicsContext2D();
        feather(g, 0, w, h, BROWN, DARK, 7, DARK, .22);
        feather(g, w, w, h, Color.web("#452B1E"), DARK, 5, Color.web("#7A5A42"), .04);
        feather(g, 2 * w, w, h, Color.web("#3E271B"), DARK, 0, Color.web("#5E4029"), .12);
        feather(g, 3 * w, w, h, Color.web("#55301D"), DARK, 0, Color.web("#6B4028"), .10);
        feather(g, 4 * w, w, h, CREAM, BUFF, 5, BUFF, .06);
        feather(g, 5 * w, w, h, Color.web("#8E3F1E"), DARK, 0, BUFF, .04);
        g.setFill(DARK);
        g.fillRect(5 * w, h * .84, w, h * .07); // the dark band of a red-tailed hawk
        return shot(c);
    }

    private static void feather(GraphicsContext g, int x, int w, int h, Color body, Color bar, int bars, Color tip,
                                double tipShare) {
        g.setFill(body);
        g.fillRect(x, 0, w, h);
        for (int i = 0; i < bars; i++) {
            g.setFill(bar.deriveColor(0, 1, 1, .55));
            g.fillRect(x, h * (.18 + .8 * i / bars), w, h * .045);
        }
        g.setFill(tip);
        g.fillRect(x, h * (1 - tipShare), w, h * tipShare);
        // fine barbs, a darker edge that separates it from its neighbour, and the shaft
        Random r = new Random(x + 5);
        g.setLineWidth(1);
        for (int i = 0; i < 130; i++) {
            double y = r.nextDouble() * h;
            g.setStroke((r.nextBoolean() ? Color.WHITE : Color.BLACK).deriveColor(0, 1, 1, .07));
            g.strokeLine(x + w / 2.0, y, x + (r.nextBoolean() ? 0 : w), y + 26);
        }
        g.setFill(DARK.deriveColor(0, 1, 1, .55));
        g.fillRect(x, 0, w * .09, h);
        g.setFill(Color.WHITE.deriveColor(0, 1, 1, .16));
        g.fillRect(x + w * .88, 0, w * .12, h);
        g.setFill(CREAM.deriveColor(0, 1, 1, .22));
        g.fillRect(x + w * .485, 0, w * .03, h);
    }

    /** Along the body from the tail to the neck, once around it: brown scales above, streaked cream below. */
    private static Image bodyPicture() {
        int w = 512;
        int h = 512;
        Canvas c = new Canvas(w, h);
        GraphicsContext g = c.getGraphicsContext2D();
        plumage(g, w, h, 26, 34, 5, true);
        return shot(c);
    }

    private static Image headPicture() {
        Canvas c = new Canvas(256, 256);
        GraphicsContext g = c.getGraphicsContext2D();
        plumage(g, 256, 256, 14, 26, 9, false);
        return shot(c);
    }

    private static void plumage(GraphicsContext g, int w, int h, int rows, int around, int seed, boolean streaks) {
        Random r = new Random(seed);
        g.setFill(BROWN);
        g.fillRect(0, 0, w, h);
        double sx = (double) w / rows;
        double sy = (double) h / around;
        for (int i = 0; i <= rows; i++) { // from the neck to the tail, so each one lies over the next
            int row = rows - i;
            for (int j = -1; j <= around; j++) {
                double y = (j + (row % 2) * .5) * sy;
                double turn = abs(((y + sy / 2) / h * 2 + 2) % 2 - 1); // 1 on the back, 0 on the belly
                Color back = BROWN.interpolate(RUST, .05 + .3 * r.nextDouble());
                Color belly = CREAM.interpolate(BUFF, .35 * r.nextDouble());
                double k = max(0, min(1, (turn - .38) / .22));
                Color f = belly.interpolate(back, k);
                double x = row * sx - sx * .9;
                g.setFill(f.interpolate(DARK, .38 * k + .08));
                g.fillOval(x - 1, y, sx * 2.1, sy * 1.12);
                g.setFill(f);
                g.fillOval(x + sx * .22, y + sy * .07, sx * 1.9, sy * .98);
                if (streaks && k < .5 && r.nextDouble() < .55) {
                    g.setFill(BROWN.deriveColor(0, 1, 1, .75));
                    g.fillOval(x + sx * .4, y + sy * .42, sx * 1.1, sy * .24);
                }
            }
        }
    }

    private static Image shot(Canvas c) {
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        return c.snapshot(p, null);
    }

    // ---- small vector maths --------------------------------------------------------------------------------------

    private static double rad(double degrees) {
        return toRadians(degrees);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double[] lerp(double[] a, double[] b, double t) {
        return new double[]{mix(a[0], b[0], t), mix(a[1], b[1], t), mix(a[2], b[2], t)};
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double len(double[] a) {
        return sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    private static double[] unit(double[] a) {
        double n = max(1e-9, len(a));
        return new double[]{a[0] / n, a[1] / n, a[2] / n};
    }
}
