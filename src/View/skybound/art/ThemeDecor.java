package View.skybound.art;

import View.skybound.art.IslandSculptor.Mesh;
import java.util.Random;
import javafx.scene.Group;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;

import static View.skybound.art.IslandSculptor.TAU;
import static View.skybound.art.SkyboundArt.hex;
import static java.lang.Math.cos;
import static java.lang.Math.sin;
import static java.lang.Math.sqrt;

/**
 * What a board theme hangs on the rim of a 3D island: icicles, glowing crystals, or flowers. All of it is below the
 * marble's edge, so nothing covers a socket, a piece or what the pieces at home have grown.
 */
final class ThemeDecor {

    private static Mesh ice;
    private static Mesh crystals;
    private static Mesh[] flowers;

    private ThemeDecor() {
    }

    static Group of(Scenery s) {
        Group g = new Group();
        switch (s.theme()) {
        case "frost" -> {
            if (ice == null) {
                ice = new Mesh();
                Random random = new Random(31);
                for (int i = 0; i < 44; i++) {
                    double a = TAU * (i + .6 * random.nextDouble()) / 44;
                    double long1 = .035 + .085 * random.nextDouble() * random.nextDouble() + (i % 5 == 0 ? .04 : 0);
                    spike(ice, .402 * cos(a), .078, .402 * sin(a), 0, 1, 0, .0085, long1, 5);
                }
            }
            g.getChildren().add(ice.view(shining(hex("E4F5FF"), hex(s.night() ? "4C7894" : "7C9CB4"), 40)));
        }
        case "stars" -> {
            if (crystals == null) {
                crystals = new Mesh();
                Random random = new Random(12);
                for (int i = 0; i < 9; i++) {
                    double a = TAU * (i + .5 * random.nextDouble()) / 9;
                    for (int k = 0; k < 3; k++) {
                        double b = a + (k - 1) * .055;
                        double big = k == 1 ? 1 : .62;
                        // they lean outward and hang under the rim
                        spike(crystals, .375 * cos(b), .10, .375 * sin(b), .62 * cos(b), .72, .62 * sin(b),
                                .017 * big, .115 * big, 6);
                    }
                }
            }
            g.getChildren().add(crystals.view(shining(hex("6FC8F4"), hex(s.night() ? "4AA8E0" : "3C84B8"), 30)));
        }
        default -> {
            if (flowers == null) {
                flowers = new Mesh[]{new Mesh(), new Mesh(), new Mesh()};
                Random random = new Random(8);
                for (int i = 0; i < 66; i++) {
                    double a = TAU * (i / 3 + .5 * random.nextDouble()) / 22;
                    double y = .068 + .034 * random.nextDouble();
                    double r = .412 - .1 * (y - .068);
                    double size = .009 + .006 * random.nextDouble();
                    // a flower is a small double cone: at this size nobody sees more
                    spike(flowers[i % 3], r * cos(a), y, r * sin(a), cos(a), 0, sin(a), size, size, 6);
                }
            }
            String[] c = {"FFC95C", "F4705C", "E0648E"};
            for (int i = 0; i < 3; i++) {
                g.getChildren().add(flowers[i].view(shining(hex(c[i]), hex(c[i]).deriveColor(0, 1, .35, 1), 0)));
            }
        }
        }
        g.getChildren().forEach(n -> ((javafx.scene.shape.MeshView) n).setCullFace(CullFace.NONE));
        return g;
    }

    private static PhongMaterial shining(Color c, Color own, int shine) {
        PhongMaterial m = new PhongMaterial(c);
        WritableImage light = new WritableImage(4, 4);
        for (int i = 0; i < 16; i++) {
            light.getPixelWriter().setColor(i % 4, i / 4, own);
        }
        m.setSelfIlluminationMap(light);
        if (shine > 0) {
            m.setSpecularColor(Color.gray(.5));
            m.setSpecularPower(shine);
        }
        return m;
    }

    /** A pointed stone with {@code n} sides, from its foot along the direction (dx, dy, dz). */
    private static void spike(Mesh m, double x, double y, double z, double dx, double dy, double dz, double radius,
                              double length, int n) {
        double d = sqrt(dx * dx + dy * dy + dz * dz);
        dx /= d;
        dy /= d;
        dz /= d;
        // two directions across the axis: any vector that is not along it gives them
        double ax = Math.abs(dx) < .9 ? 1 : 0;
        double ay = 1 - ax;
        double ux = dy * 0 - dz * ay;
        double uy = dz * ax - dx * 0;
        double uz = dx * ay - dy * ax;
        double l = sqrt(ux * ux + uy * uy + uz * uz);
        ux /= l;
        uy /= l;
        uz /= l;
        double vx = uy * dz - uz * dy;
        double vy = uz * dx - ux * dz;
        double vz = ux * dy - uy * dx;
        double[][] rows = {{0, .75}, {.22, 1}, {1, 0}};
        // every side has its own corners, so its light is flat like a cut stone's
        for (int i = 0; i < n; i++) {
            int[] at = new int[6];
            for (int j = 0; j < 3; j++) {
                for (int k = 0; k < 2; k++) {
                    double a = TAU * (i + k) / n;
                    double r = radius * rows[j][1];
                    double t = length * rows[j][0];
                    at[2 * j + k] = m.point(x + dx * t + r * (cos(a) * ux + sin(a) * vx),
                            y + dy * t + r * (cos(a) * uy + sin(a) * vy), z + dz * t + r * (cos(a) * uz + sin(a) * vz),
                            .5, .5);
                }
            }
            m.face(at[0], at[2], at[3]);
            m.face(at[0], at[3], at[1]);
            m.face(at[2], at[4], at[3]);
        }
    }
}
