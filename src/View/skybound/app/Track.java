package View.skybound.app;

/**
 * A value that moves through timed keys on a smooth curve. Between two keys it never leaves their range (monotone
 * cubic interpolation), so a camera following tracks neither bounces nor overshoots; outside the keys it holds the
 * first or last value.
 */
final class Track {

    private final double[] t;
    private final double[] v;
    private final double[] slope;

    /** @param keys time, value, time, value, ... with rising times */
    Track(double... keys) {
        int n = keys.length / 2;
        t = new double[n];
        v = new double[n];
        slope = new double[n];
        for (int i = 0; i < n; i++) {
            t[i] = keys[2 * i];
            v[i] = keys[2 * i + 1];
        }
        for (int i = 1; i < n - 1; i++) {
            double before = (v[i] - v[i - 1]) / (t[i] - t[i - 1]);
            double after = (v[i + 1] - v[i]) / (t[i + 1] - t[i]);
            // the harmonic mean keeps the curve inside its keys; at a turning point the curve is flat
            slope[i] = before * after <= 0 ? 0 : 2 * before * after / (before + after);
        }
    }

    double at(double time) {
        int last = t.length - 1;
        if (time <= t[0]) {
            return v[0];
        }
        if (time >= t[last]) {
            return v[last];
        }
        int i = 0;
        while (time > t[i + 1]) {
            i++;
        }
        double h = t[i + 1] - t[i];
        double s = (time - t[i]) / h;
        double r = 1 - s;
        return v[i] * (1 + 2 * s) * r * r + slope[i] * h * s * r * r
                + v[i + 1] * s * s * (3 - 2 * s) - slope[i + 1] * h * s * s * r;
    }
}
