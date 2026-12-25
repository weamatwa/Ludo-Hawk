package View.skybound.art.rider;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;

/** Eyes with lids, and a beak that opens. Everything sits on the resting head; the head's own node moves it. */
final class Face {

    private static final class Eye {
        final int side;
        final Affine place = new Affine();
        final Affine look = new Affine();
        final Affine iris = new Affine();
        final Affine pupil = new Affine();
        final Affine upper = new Affine();
        final Affine lower = new Affine();

        Eye(int side) {
            this.side = side;
        }
    }

    private final Group node = new Group();
    private final Eye[] eyes = {new Eye(-1), new Eye(1)};
    private final Affine upperBeak = new Affine();
    private final Affine lowerBeak = new Affine();
    private final Blueprint plan;
    private final BirdShape shape;
    private final double[] m = new double[9];
    private final double[] n = new double[9];
    private final double[] o = new double[9];

    Face(Blueprint plan) {
        this.plan = plan;
        shape = plan.shape;
        Plumage colors = plan.colors;
        PhongMaterial ball = plan.once("white", () -> wet(colors.eyePicture(false)));
        PhongMaterial iris = plan.once("iris", () -> wet(colors.eyePicture(true)));
        PhongMaterial black = plan.once("black", () -> solid(0x0B0A10, .5, 80));
        PhongMaterial glint = plan.once("glint", () -> glow(Color.WHITE));
        PhongMaterial lid = plan.once("lid", () -> solid(colors.lid(), .12, 14));
        PhongMaterial lash = plan.once("lash", () -> solid(0x1A161E, .15, 20));
        for (Eye e : eyes) {
            Group look = new Group(cap(.999, 1, 112, ball), with(cap(.59, 1.012, 0, iris), e.iris),
                    with(cap(.315, 1.022, 0, black), e.pupil));
            look.getTransforms().add(e.look);
            Group light = new Group(spot(-.27, .30, .155, glint), spot(.20, -.24, .075, glint));
            Group eye = new Group(look, light, with(lid(lid, lash, 1), e.upper), with(lid(lid, lash, -1), e.lower));
            eye.getTransforms().add(e.place);
            node.getChildren().add(eye);
        }
        node.getChildren().addAll(with(upper(), upperBeak), with(lower(), lowerBeak));
    }

    Group node() {
        return node;
    }

    private static Group with(Node part, Affine move) {
        Group g = new Group(part);
        g.getTransforms().add(move);
        return g;
    }

    private static PhongMaterial wet(Image picture) {
        PhongMaterial p = new PhongMaterial(Color.WHITE, picture, null, null, null);
        p.setSpecularColor(Color.gray(.35));
        p.setSpecularPower(60);
        return p;
    }

    static PhongMaterial solid(int rgb, double shine, double power) {
        PhongMaterial p = new PhongMaterial(Plumage.color(rgb));
        p.setSpecularColor(Color.gray(shine));
        p.setSpecularPower(power);
        return p;
    }

    /** A surface that shines by itself, for the light in the eye. */
    private static PhongMaterial glow(Color c) {
        WritableImage dot = new WritableImage(1, 1);
        dot.getPixelWriter().setColor(0, 0, c);
        PhongMaterial p = new PhongMaterial(c);
        p.setSelfIlluminationMap(dot);
        return p;
    }

    // ---- shapes --------------------------------------------------------------------------------------------------

    /**
     * A piece of a ball round +z.
     *
     * @param wide how far it reaches from the middle, seen from the front
     * @param degrees the same as an angle, for more than half a ball; 0 to use {@code wide}
     */
    private MeshView cap(double wide, double radius, double degrees, PhongMaterial m) {
        return MeshKit.view(plan.once("cap " + wide, () -> capMesh(wide, radius, degrees)), m);
    }

    private TriangleMesh capMesh(double wide, double radius, double degrees) {
        MeshKit kit = new MeshKit();
        double open = degrees > 0 ? degrees : Math.toDegrees(Math.asin(wide));
        int rings = degrees > 0 ? 7 : wide > .5 ? 4 : 2;
        int around = degrees > 0 ? 20 : 16;
        for (int r = 0; r <= rings; r++) {
            double a = Math.toRadians(open * r / rings);
            for (int i = 0; i <= around; i++) {
                double b = 2 * Math.PI * i / around;
                double x = Math.sin(a) * Math.cos(b);
                double y = Math.sin(a) * Math.sin(b);
                int p = kit.point(x * radius, y * radius, Math.cos(a) * radius, .5 + .5 * x, .5 - .5 * y);
                // looks flatter to the light than it is, so that the white of the eye stays bright at its edge
                double[] flat = V.unit(V.of(x * .55, y * .55 + .12, Math.max(.35, Math.cos(a))));
                kit.normal(p, flat[0], flat[1], flat[2]);
                if (r > 0 && i > 0) {
                    int c = p - around - 1;
                    kit.face(c - 1, p, p - 1);
                    if (r > 1) {
                        kit.face(c - 1, c, p);
                    }
                }
            }
        }
        return kit.sized(shape.eyeRadius).mesh();
    }

    private MeshView spot(double x, double y, double wide, PhongMaterial m) {
        MeshView v = cap(wide, 1.03, 0, m);
        double z = Math.sqrt(1 - x * x - y * y);
        double[] t = new double[9];
        V.turn(t, Math.toDegrees(-Math.asin(y)), Math.toDegrees(Math.atan2(x, z)), 0);
        v.getTransforms().add(affine(new Affine(), t, 0, 0, 0, 1));
        return v;
    }

    /**
     * A lid: a shell that turns about the eye's level axis. At rest its edge crosses the middle of the eye.
     *
     * @param way 1 for the upper lid, -1 for the lower
     */
    private Group lid(PhongMaterial skin, PhongMaterial lash, int way) {
        return new Group(MeshKit.view(plan.once("lid " + way, () -> lidMesh(way)), skin),
                MeshKit.view(plan.once("rim " + way, () -> rimMesh(way)), lash));
    }

    private TriangleMesh lidMesh(int way) {
        MeshKit kit = new MeshKit();
        int across = 12;
        int deep = 5;
        for (int r = 0; r <= deep; r++) {
            double a = Math.toRadians(way * 120.0 * r / deep);
            for (int i = 0; i <= across; i++) {
                double b = Math.toRadians(-90 + 180.0 * i / across);
                double x = Math.sin(b);
                double y = Math.cos(b) * Math.sin(a);
                double z = Math.cos(b) * Math.cos(a);
                int p = kit.point(1.075 * x, 1.075 * y, 1.075 * z, (double) i / across, (double) r / deep);
                kit.normal(p, x, y, z);
                if (r > 0 && i > 0) {
                    kit.quad(p - across - 2, p - across - 1, p, p - 1);
                }
            }
        }
        return kit.sized(shape.eyeRadius).mesh();
    }

    /** The dark line of lashes along a lid. */
    private TriangleMesh rimMesh(int way) {
        double[][] rim = new double[11][];
        double[] thick = new double[rim.length];
        for (int i = 0; i < rim.length; i++) {
            double b = Math.toRadians(-84 + 168.0 * i / (rim.length - 1));
            rim[i] = V.of(1.07 * Math.sin(b), 0, 1.07 * Math.cos(b));
            thick[i] = (way > 0 ? .062 : .034) * (.35 + .65 * Math.cos(b));
        }
        MeshKit edge = new MeshKit();
        edge.tube(rim, thick, 5, 1);
        return edge.sized(shape.eyeRadius).mesh();
    }

    /** One half of the beak along +z, its root a little inside the head. {@code way} 1 is the upper one. */
    private TriangleMesh half(int way, double length, double high, double wide, double bend, double hook) {
        MeshKit kit = new MeshKit();
        int rows = 11;
        int across = 10;
        boolean strong = shape.rider == Rider.CARDINAL || shape.rider == Rider.PEACOCK;
        for (int inside = 0; inside < 2; inside++) {
            int from = kit.used;
            for (int r = 0; r <= rows; r++) {
                double s = Math.pow((double) r / rows, .85);
                double thin = strong ? Math.sqrt(Math.max(0, 1 - Math.pow(s, 1.7)))
                        : Math.pow(1 - s, .72) * .92 + .08 * Math.sqrt(1 - s);
                double w = Math.max(.0012, wide * thin);
                double h = Math.max(.0012, high * thin);
                double y = -bend * s * s - hook * Math.pow(s, 5);
                for (int i = 0; i <= across; i++) {
                    double a = Math.PI * i / across;
                    double up = inside == 0 ? Math.pow(Math.sin(a), .85) * h : -.10 * h * Math.sin(a);
                    int p = kit.point(Math.cos(a) * w, y + way * up, s * length, inside == 0 ? .25 : .75, s);
                    if (r > 0 && i > 0) {
                        // outer and inner side, upper and lower beak: each turns the triangles the other way
                        if ((inside == 0) != (way > 0)) {
                            kit.quad(p - across - 2, p - 1, p, p - across - 1);
                        } else {
                            kit.quad(p - across - 2, p - across - 1, p, p - 1);
                        }
                    }
                }
            }
            kit.soften(from);
        }
        return kit.mesh();
    }

    private Group upper() {
        double hook = shape.rider == Rider.CARDINAL ? .035 : shape.rider == Rider.PEACOCK ? .025 : 0;
        return new Group(MeshKit.view(plan.once("upper", () -> half(1, shape.beakLength + .06, shape.beakHigh,
                shape.beakWide, shape.beakBend, hook)), plan.once("horn", () -> horn(true))),
                MeshKit.view(plan.once("nostrils", this::nostrils), plan.once("dark", () -> solid(0x17141A, .1, 10))));
    }

    private PhongMaterial horn(boolean upper) {
        PhongMaterial m = new PhongMaterial(Color.WHITE, plan.colors.beakPicture(upper), null, null, null);
        m.setSpecularColor(Color.gray(upper ? .42 : .35));
        m.setSpecularPower(32);
        return m;
    }

    private TriangleMesh nostrils() {
        MeshKit kit = new MeshKit();
        for (int side = -1; side <= 1; side += 2) {
            double z = .06 + shape.beakLength * .16;
            double x = side * shape.beakWide * .66;
            double y = shape.beakHigh * .52;
            kit.tube(new double[][]{{x, y, z - .014}, {x, y + .001, z}, {x * .97, y, z + .018}},
                    new double[]{.002, .008, .002}, 6, 1);
        }
        return kit.mesh();
    }

    private Group lower() {
        return new Group(MeshKit.view(plan.once("lower", () -> half(-1, (shape.beakLength + .06) * .95,
                shape.beakHigh * .52, shape.beakWide * .90, shape.beakBend * .92, 0)),
                plan.once("lower horn", () -> horn(false))),
                MeshKit.view(plan.once("tongue", this::tongue), plan.once("red", () -> solid(0xE0707A, .25, 20))));
    }

    private TriangleMesh tongue() {
        MeshKit kit = new MeshKit();
        double l = Math.min(.30, shape.beakLength * .62);
        double drop = shape.beakBend * Math.pow(l / shape.beakLength, 2);
        kit.tube(new double[][]{{0, .004, .02}, {0, .012, l * .5}, {0, .010 - drop, l * .85}, {0, .006 - drop, l}},
                new double[]{.010, .012, .010, .002}, 8, 2.0);
        return kit.mesh();
    }

    // ---- feeling -------------------------------------------------------------------------------------------------

    void pose(double[] f) {
        double size = f[Feelings.EYE];
        for (Eye e : eyes) {
            // both eyes look more ahead than their place on the head, so that a viewer in front meets them
            V.turn(m, -shape.eyeUp * .5, e.side * shape.eyeYaw * .56, 0);
            affine(e.place, m, e.side * shape.eye[0], shape.eye[1], shape.eye[2], size);
            V.turn(m, f[Feelings.GAZE] * -.6, 0, 0);
            affine(e.look, m, 0, 0, 0, 1);
            narrow(e.iris, .45 + .55 * f[Feelings.PUPIL]);
            narrow(e.pupil, f[Feelings.PUPIL]);
            double tilt = e.side * f[Feelings.FROWN];
            lid(e.upper, f[Feelings.LID], tilt);
            lid(e.lower, f[Feelings.UNDER_LID], tilt * .25);
        }
        double open = Math.max(0, f[Feelings.BEAK]) * (shape.beakLength > .5 ? .72 : 1);
        double[] b = shape.beak;
        V.turn(m, 4 - 9 * open, 0, 0);
        affine(upperBeak, m, 0, b[1], b[2] - .06, 1);
        V.turn(m, 4 + 21 * open, 0, 0);
        affine(lowerBeak, m, 0, b[1] - .002, b[2] - .06, 1);
    }

    /** Makes a cap on the eyeball smaller and keeps it lying on the ball. */
    private void narrow(Affine a, double p) {
        a.setMxx(p);
        a.setMyy(p);
        a.setMzz(p * p);
        a.setTz((1 - p * p) * 1.012 * shape.eyeRadius);
    }

    private void lid(Affine a, double edge, double roll) {
        V.turn(m, 0, 0, roll);
        V.turn(n, -edge, 0, 0);
        V.times(m, n, o);
        affine(a, o, 0, 0, 0, 1);
    }

    static Affine affine(Affine a, double[] t, double x, double y, double z, double size) {
        a.setToTransform(t[0] * size, t[1] * size, t[2] * size, x, t[3] * size, t[4] * size, t[5] * size, y,
                t[6] * size, t[7] * size, t[8] * size, z);
        return a;
    }
}
