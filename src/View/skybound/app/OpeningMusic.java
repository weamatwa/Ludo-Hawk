package View.skybound.app;

/**
 * The music of the opening, made in code: five wide, soft chords that swell into each other like slow breathing, a few
 * high bells, and the brightest chord when the title arrives.
 */
final class OpeningMusic {

    private static final float RATE = 44_100f;
    /** Seconds; it rings a little into the menu. */
    static final double LENGTH = AscentPath.LENGTH + 3;
    private static final double PEAK = 0.34;

    /** Start, end, and the notes in hertz: D, B minor, G, A, and D again, high and open. */
    private static final double[][] CHORDS = {
        {0.0, 4.6, 73.42, 146.83, 220.00, 293.66, 329.63},
        {3.2, 7.8, 61.74, 123.47, 185.00, 293.66, 369.99},
        {6.4, 10.8, 98.00, 146.83, 246.94, 369.99, 440.00},
        {9.4, 13.0, 110.00, 164.81, 277.18, 329.63, 493.88},
        {11.7, LENGTH, 73.42, 146.83, 220.00, 369.99, 440.00, 587.33, 659.26}};
    /** When a bell sounds, and its pitch. */
    private static final double[][] BELLS = {{2.2, 880.00}, {3.9, 1174.66}, {5.4, 987.77}, {7.0, 1479.98}, {8.4, 1174.66},
        {10.2, 1108.73}, {12.0, 1174.66}, {12.35, 1479.98}, {12.7, 1760.00}, {13.4, 2349.32}};

    private OpeningMusic() {
    }

    static float[] make() {
        float[] out = new float[(int) (LENGTH * RATE)];
        for (double[] c : CHORDS) {
            for (int k = 2; k < c.length; k++) {
                // two voices a little apart make the sound wide and slowly moving
                double loud = k == 2 ? 0.9 : 0.62 / Math.sqrt(k - 1);
                note(out, c[0], c[1], c[k] * 0.9985, loud);
                note(out, c[0], c[1], c[k] * 1.0015, loud);
            }
        }
        for (double[] b : BELLS) {
            bell(out, b[0], b[1]);
        }
        float top = 1e-6f;
        for (float v : out) {
            top = Math.max(top, Math.abs(v));
        }
        int end = (int) (1.6 * RATE);
        for (int i = 0; i < out.length; i++) {
            double tail = Math.min(1, (out.length - 1 - i) / (double) end);
            out[i] *= (float) (PEAK / top * tail);
        }
        return out;
    }

    private static void note(float[] out, double from, double to, double hertz, double loud) {
        int a = (int) (from * RATE);
        int n = Math.min(out.length, (int) (to * RATE)) - a;
        double step = 2 * Math.PI * hertz / RATE;
        for (int i = 0; i < n; i++) {
            double swell = Math.sin(Math.PI * Math.pow((double) i / n, 0.8));
            double x = i * step;
            out[a + i] += (float) (loud * swell * swell * (Math.sin(x) + 0.22 * Math.sin(2 * x)));
        }
    }

    private static void bell(float[] out, double at, double hertz) {
        int a = (int) (at * RATE);
        int n = Math.min(out.length - a, (int) (2.6 * RATE));
        double step = 2 * Math.PI * hertz / RATE;
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            out[a + i] += (float) (0.34 * Math.min(1, t / 0.012) * Math.exp(-t * 2.1)
                    * (Math.sin(i * step) + 0.25 * Math.exp(-t * 4) * Math.sin(2.76 * i * step)));
        }
    }
}
