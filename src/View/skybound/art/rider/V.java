package View.skybound.art.rider;

/** Small vector maths for the birds. Points are {x, y, z} with y up and the bird looking along +z. */
final class V {

    private V() {
    }

    static double[] of(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    static double[] add(double[] a, double[] b, double times) {
        return of(a[0] + b[0] * times, a[1] + b[1] * times, a[2] + b[2] * times);
    }

    static double[] sub(double[] a, double[] b) {
        return add(a, b, -1);
    }

    static double[] mix(double[] a, double[] b, double t) {
        return of(mix(a[0], b[0], t), mix(a[1], b[1], t), mix(a[2], b[2], t));
    }

    static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return of(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }

    static double[] unit(double[] a) {
        double n = Math.max(1e-12, Math.sqrt(dot(a, a)));
        return of(a[0] / n, a[1] / n, a[2] / n);
    }

    static double far(double x, double y) {
        return Math.sqrt(x * x + y * y);
    }

    static double clamp(double x) {
        return Math.max(0, Math.min(1, x));
    }

    /** 0 below {@code from}, 1 above {@code to}, soft between them; works in both directions. */
    static double soft(double from, double to, double x) {
        double t = clamp((x - from) / (to - from));
        return t * t * (3 - 2 * t);
    }

    /** A direction: {@code yaw} degrees towards +x from straight ahead, {@code up} degrees above level. */
    static double[] aim(double yaw, double up) {
        double y = Math.toRadians(yaw);
        double u = Math.toRadians(up);
        return of(Math.cos(u) * Math.sin(y), Math.sin(u), Math.cos(u) * Math.cos(y));
    }

    /** A turn as nine numbers by rows: roll first, then pitch (forward is positive), then yaw. Degrees. */
    static void turn(double[] m, double pitch, double yaw, double roll) {
        double cp = Math.cos(Math.toRadians(pitch));
        double sp = Math.sin(Math.toRadians(pitch));
        double cy = Math.cos(Math.toRadians(yaw));
        double sy = Math.sin(Math.toRadians(yaw));
        double cr = Math.cos(Math.toRadians(roll));
        double sr = Math.sin(Math.toRadians(roll));
        m[0] = cy * cr + sy * sp * sr;
        m[1] = -cy * sr + sy * sp * cr;
        m[2] = sy * cp;
        m[3] = cp * sr;
        m[4] = cp * cr;
        m[5] = -sp;
        m[6] = -sy * cr + cy * sp * sr;
        m[7] = sy * sr + cy * sp * cr;
        m[8] = cy * cp;
    }

    /** a times b into {@code out}, which must be another array. */
    static void times(double[] a, double[] b, double[] out) {
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                out[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
            }
        }
    }
}
