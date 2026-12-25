package View.skybound.art.rider;

import java.util.ArrayList;
import java.util.List;

/**
 * The build of each bird: soft lumps that flow into one skin, and the places of eyes, beak, wings and tail. Resting
 * bird, y up from the ground, looking along +z. Both sides are the same, so everything is given for x &gt;= 0.
 */
final class BirdShape {

    final Rider rider;
    /** The height of the lowest and highest level slice, and where the neck starts and the head begins to turn. */
    double low;
    double lowZ;
    double neck;
    double nape;
    /** The middle of the head. */
    double[] head;
    double eyeRadius;
    double eyeYaw;
    double eyeUp;
    double[] eye;
    double[] eyeOut;
    double beakUp;
    double[] beak;
    double beakLength;
    double beakHigh;
    double beakWide;
    /** How far the beak's tip bends down. */
    double beakBend;
    double shoulder;
    double wingEnd;
    double wingLength;
    double wingWide;
    double collar;
    double feather;
    private final List<double[]> balls = new ArrayList<>();
    private final List<double[]> cones = new ArrayList<>();
    private double[][] spine;

    BirdShape(Rider rider) {
        this.rider = rider;
        switch (rider) {
            case PEACOCK -> peacock();
            case HOOPOE -> hoopoe();
            case KINGFISHER -> kingfisher();
            case CARDINAL -> cardinal();
            default -> throw new IllegalStateException();
        }
        eyeOut = V.aim(eyeYaw, eyeUp);
        eye = V.add(surface(head, eyeOut), eyeOut, -.50 * eyeRadius);
        beak = surface(head, V.aim(0, beakUp));
    }

    private void peacock() {
        low = .36;
        lowZ = -.10;
        neck = .92;
        nape = 1.36;
        spine = new double[][]{{.36, -.10}, {.7, .0}, {.95, .07}, {1.2, .03}, {1.4, .0}, {1.62, .03}};
        head = V.of(0, 1.60, .05);
        ball(0, .62, -.06, .335, .35, .40, 12, .10);
        ball(0, .80, .09, .275, .28, .27, 0, .14);
        ball(0, .52, -.32, .19, .17, .25, 20, .14);
        cone(0, .92, .10, .215, 0, 1.22, .035, .128, .12);
        cone(0, 1.22, .035, .128, 0, 1.52, .02, .112, .08);
        ball(0, 1.60, .06, .175, .160, .195, 0, .07);
        ball(.07, 1.555, .13, .095, .08, .10, 0, .05);
        eyeRadius = .085;
        eyeYaw = 41;
        eyeUp = 12;
        beakUp = -14;
        beakLength = .23;
        beakHigh = .062;
        beakWide = .058;
        beakBend = .05;
        shoulder = .94;
        wingEnd = .30;
        wingLength = .82;
        wingWide = .088;
        collar = 1.09;
        feather = .062;
    }

    private void hoopoe() {
        low = .34;
        lowZ = -.08;
        neck = .92;
        nape = 1.16;
        spine = new double[][]{{.34, -.08}, {.7, .02}, {.95, .05}, {1.1, .03}, {1.32, .03}};
        head = V.of(0, 1.33, .05);
        ball(0, .62, -.03, .315, .36, .33, 10, .10);
        ball(0, .85, .06, .285, .27, .265, 0, .14);
        ball(0, .46, -.24, .17, .17, .22, 25, .14);
        cone(0, .95, .06, .22, 0, 1.22, .035, .155, .12);
        ball(0, 1.34, .05, .225, .215, .245, 0, .09);
        ball(.09, 1.27, .13, .12, .10, .12, 0, .06);
        eyeRadius = .103;
        eyeYaw = 41;
        eyeUp = 10;
        beakUp = -10;
        beakLength = .66;
        beakHigh = .056;
        beakWide = .050;
        beakBend = .20;
        shoulder = .96;
        wingEnd = .24;
        wingLength = .84;
        wingWide = .094;
        collar = 1.115;
        feather = .062;
    }

    private void kingfisher() {
        low = .30;
        lowZ = -.05;
        neck = .86;
        nape = 1.14;
        spine = new double[][]{{.30, -.05}, {.6, .0}, {.9, .03}, {1.1, .03}, {1.36, .03}};
        head = V.of(0, 1.38, .04);
        ball(0, .58, -.02, .385, .37, .375, 6, .10);
        ball(0, .82, .05, .345, .29, .32, 0, .16);
        ball(0, .40, -.22, .20, .15, .20, 25, .14);
        cone(0, .95, .05, .28, 0, 1.2, .04, .26, .12);
        ball(0, 1.41, .02, .335, .305, .365, 0, .10);
        ball(.14, 1.30, .14, .18, .15, .17, 0, .08);
        eyeRadius = .128;
        eyeYaw = 43;
        eyeUp = 9;
        beakUp = -9;
        beakLength = .82;
        beakHigh = .098;
        beakWide = .088;
        beakBend = .015;
        shoulder = .95;
        wingEnd = .22;
        wingLength = .78;
        wingWide = .100;
        collar = 1.075;
        feather = .066;
    }

    private void cardinal() {
        low = .32;
        lowZ = -.06;
        neck = .88;
        nape = 1.12;
        spine = new double[][]{{.32, -.06}, {.6, .0}, {.9, .04}, {1.1, .03}, {1.32, .03}};
        head = V.of(0, 1.32, .04);
        ball(0, .60, -.02, .370, .36, .365, 8, .10);
        ball(0, .84, .06, .335, .28, .31, 0, .16);
        ball(0, .44, -.25, .19, .16, .22, 25, .14);
        cone(0, .95, .06, .27, 0, 1.18, .04, .215, .12);
        ball(0, 1.34, .04, .275, .26, .29, 0, .09);
        ball(.12, 1.25, .13, .15, .13, .15, 0, .07);
        // the skin itself rises into the crest, so that its feathers grow out of a peak and not out of a ball
        cone(0, 1.48, -.01, .13, 0, 1.70, -.12, .030, .12);
        eyeRadius = .115;
        eyeYaw = 42;
        eyeUp = 11;
        beakUp = -13;
        beakLength = .25;
        beakHigh = .108;
        beakWide = .100;
        beakBend = .075;
        shoulder = .95;
        wingEnd = .27;
        wingLength = .80;
        wingWide = .096;
        collar = 1.075;
        feather = .066;
    }

    /** An egg: middle, half sizes, tilt forward in degrees, softness of its joint. */
    private void ball(double x, double y, double z, double rx, double ry, double rz, double tilt, double soft) {
        balls.add(new double[]{x, y, z, rx, ry, rz, Math.sin(Math.toRadians(tilt)), Math.cos(Math.toRadians(tilt)), soft});
    }

    private void cone(double x, double y, double z, double r, double x2, double y2, double z2, double r2, double soft) {
        cones.add(new double[]{x, y, z, r, x2, y2, z2, r2, soft});
    }

    /** About how far a point is from the skin, below 0 inside. */
    double distance(double px, double y, double z) {
        double x = Math.abs(px);
        double d = 9;
        for (double[] b : balls) {
            double dy = y - b[1];
            double dz = z - b[2];
            double ex = (x - b[0]) / b[3];
            double ey = (dy * b[7] + dz * b[6]) / b[4];
            double ez = (dz * b[7] - dy * b[6]) / b[5];
            double k0 = Math.sqrt(ex * ex + ey * ey + ez * ez);
            ex /= b[3];
            ey /= b[4];
            ez /= b[5];
            double k1 = Math.sqrt(ex * ex + ey * ey + ez * ez);
            d = join(d, k1 < 1e-9 ? -b[3] : k0 * (k0 - 1) / k1, b[8]);
        }
        for (double[] c : cones) {
            double ax = c[4] - c[0];
            double ay = c[5] - c[1];
            double az = c[6] - c[2];
            double h = V.clamp(((x - c[0]) * ax + (y - c[1]) * ay + (z - c[2]) * az) / (ax * ax + ay * ay + az * az));
            double qx = x - c[0] - ax * h;
            double qy = y - c[1] - ay * h;
            double qz = z - c[2] - az * h;
            d = join(d, Math.sqrt(qx * qx + qy * qy + qz * qz) - V.mix(c[3], c[7], h), c[8]);
        }
        return d;
    }

    private static double join(double a, double b, double soft) {
        double h = Math.max(0, soft - Math.abs(a - b)) / soft;
        return Math.min(a, b) - h * h * soft * .25;
    }

    /** Where a straight line that comes from outside towards {@code from} meets the skin. */
    double[] surface(double[] from, double[] way) {
        double t = 1.1;
        for (int i = 0; i < 40; i++) {
            double d = distance(from[0] + way[0] * t, from[1] + way[1] * t, from[2] + way[2] * t);
            if (d < 4e-4 || t <= .004) {
                break;
            }
            t = Math.max(.004, t - .85 * d);
        }
        return V.add(from, way, t);
    }

    double[] normal(double[] p) {
        double e = .012;
        return V.unit(V.of(distance(p[0] + e, p[1], p[2]) - distance(p[0] - e, p[1], p[2]),
                distance(p[0], p[1] + e, p[2]) - distance(p[0], p[1] - e, p[2]),
                distance(p[0], p[1], p[2] + e) - distance(p[0], p[1], p[2] - e)));
    }

    /** The middle line of the body at a height: how far forward it is. */
    double middle(double y) {
        if (y <= spine[0][0]) {
            return spine[0][1];
        }
        for (int i = 1; i < spine.length; i++) {
            if (y <= spine[i][0]) {
                return V.mix(spine[i - 1][1], spine[i][1],
                        V.soft(spine[i - 1][0], spine[i][0], y));
            }
        }
        return spine[spine.length - 1][1];
    }

    /** The skin at a height, {@code yaw} degrees round from the front. */
    double[] skin(double yaw, double y) {
        return surface(V.of(0, y, middle(y)), V.aim(yaw, 0));
    }
}
