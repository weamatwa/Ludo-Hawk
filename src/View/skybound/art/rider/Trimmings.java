package View.skybound.art.rider;

import javafx.scene.Group;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

/** The gold collar with its plain medallion, and the legs. */
final class Trimmings {

    private Trimmings() {
    }

    static MeshView collar(Blueprint plan) {
        return MeshKit.view(plan.once("collar", () -> ring(plan.shape)),
                plan.once("gold", () -> Face.solid(Plumage.GOLD, .85, 26)));
    }

    private static TriangleMesh ring(BirdShape b) {
        MeshKit kit = new MeshKit();
        int n = 32;
        double y = b.collar;
        double thick = b.rider == Rider.PEACOCK ? .016 : .019;
        double[][] ring = new double[n + 1][];
        double[] radius = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double yaw = 360.0 * i / n;
            // the chain hangs lower on the chest than on the nape
            double[] p = b.skin(yaw, y - .045 * Math.cos(Math.toRadians(yaw)));
            ring[i] = V.add(p, b.normal(p), thick * .35);
            radius[i] = thick;
        }
        kit.tube(ring, radius, 7, 1);
        double size = b.rider == Rider.PEACOCK ? .062 : .078;
        double[] top = b.skin(0, y - .045 - size * 1.1);
        double[] out = b.normal(top);
        disc(kit, V.add(top, out, .012), out, size);
        return kit.mesh();
    }

    /** A coin with a raised rim. */
    private static void disc(MeshKit kit, double[] at, double[] out, double size) {
        double[] side = V.unit(V.cross(V.of(0, 1, 0), out));
        double[] up = V.cross(out, side);
        double[][] profile = {{1.0, -.02}, {1.04, .006}, {1.0, .020}, {.90, .024}, {.80, .020}, {.76, .010}, {.40, .016}, {0, .019}};
        int n = 22;
        int from = kit.used;
        int first = kit.count;
        for (double[] p : profile) {
            for (int i = 0; i < n; i++) {
                double a = 2 * Math.PI * i / n;
                double[] q = V.add(V.add(V.add(at, side, Math.cos(a) * p[0] * size), up, Math.sin(a) * p[0] * size), out, p[1]);
                kit.point(q[0], q[1], q[2], .5 + .4 * Math.cos(a) * p[0], .5 + .4 * Math.sin(a) * p[0]);
            }
        }
        for (int r = 0; r + 1 < profile.length; r++) {
            for (int i = 0; i < n; i++) {
                int a = first + r * n + i;
                int b = first + r * n + (i + 1) % n;
                kit.face(a, b, b + n);
                if (r + 2 < profile.length) {
                    kit.face(a, b + n, a + n);
                }
            }
        }
        kit.soften(from);
    }

    static Group legs(Blueprint plan) {
        BirdShape b = plan.shape;
        TriangleMesh[] parts = plan.once("legs", () -> legMeshes(b));
        int down = plan.colors.body(b, .1, b.low + .1, .12);
        return new Group(MeshKit.view(parts[0], plan.once("leg", () -> Face.solid(plan.colors.legs(), .25, 18))),
                MeshKit.view(parts[1], plan.once("claw", () -> Face.solid(0x2B2429, .4, 40))),
                MeshKit.view(parts[2], plan.once("trousers", () -> Face.solid(down, .05, 8))));
    }

    private static TriangleMesh[] legMeshes(BirdShape b) {
        MeshKit skin = new MeshKit();
        MeshKit claws = new MeshKit();
        MeshKit down = new MeshKit();
        double apart = b.rider == Rider.PEACOCK || b.rider == Rider.HOOPOE ? .125 : .155;
        double r = .026;
        double toe = b.rider == Rider.KINGFISHER ? .17 : .20;
        for (int side = -1; side <= 1; side += 2) {
            double x = side * apart;
            double z = -.01;
            skin.tube(new double[][]{{x, b.low + .1, z - .05}, {x, .17, z - .03}, {x, .08, z - .01}, {x, .035, z}},
                    new double[]{r * 1.05, r * .92, r * .95, r * 1.15}, 9, 1);
            double[] yaws = {side * 6 - 34, side * 6, side * 6 + 34, side * 6 + 180};
            for (int i = 0; i < 4; i++) {
                double[] d = V.aim(yaws[i], 0);
                double l = i == 1 ? toe : i == 3 ? toe * .62 : toe * .84;
                double[] o = V.of(x, 0, z);
                double[][] j = new double[6][];
                double[] h = {.036, .046, .030, .036, .025, .020};
                double[] w = {.022, .024, .020, .0225, .018, .012};
                for (int k = 0; k < 6; k++) {
                    j[k] = V.add(o, d, l * k / 5);
                    j[k][1] = h[k];
                }
                skin.tube(j, w, 7, 1.05);
                double[] tip = V.add(o, d, l * .97);
                claws.tube(new double[][]{V.add(tip, V.of(0, .021, 0), 1), V.add(V.add(tip, d, .026), V.of(0, .024, 0), 1),
                    V.add(V.add(tip, d, .055), V.of(0, .006, 0), 1)}, new double[]{.0125, .0095, .001}, 5, 1);
            }
            // short feather trousers, so that a leg grows out of the body
            down.tube(new double[][]{{x * .92, b.low + .20, z - .04}, {x * .98, b.low + .06, z - .04}, {x, b.low - .06, z - .04},
                {x, b.low - .14, z - .035}, {x, b.low - .165, z - .035}}, new double[]{.12, .125, .088, .046, .020}, 14, 1);
        }
        return new TriangleMesh[]{skin.mesh(), claws.mesh(), down.mesh()};
    }
}
