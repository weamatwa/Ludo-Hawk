package View.skybound.app;

/**
 * The quiet music of the game, made in code like every other sound: slow chords that breathe into each other and now
 * and then a soft bell. Two parts take turns, and each begins while the other still rings.
 */
final class CalmMusic {

    private static final float RATE = 44_100f;
    private static final double BAR = 6;
    /** Seconds until the next part begins. */
    static final double PART = 6 * BAR;
    private static final double RING = 4;
    private static final double PEAK = 0.11;

    /** D, A, B minor, G, E minor, A; then G, D, E minor, B minor, G, A. In hertz. */
    private static final double[][][] CHORDS = {
        {{146.83, 220.00, 369.99}, {110.00, 220.00, 329.63}, {123.47, 185.00, 293.66}, {98.00, 196.00, 293.66},
            {164.81, 246.94, 392.00}, {110.00, 277.18, 329.63}},
        {{98.00, 246.94, 293.66}, {146.83, 220.00, 293.66}, {164.81, 246.94, 329.63}, {123.47, 293.66, 369.99},
            {98.00, 196.00, 392.00}, {110.00, 220.00, 277.18}}};
    private static final double[][] BELLS = {{587.33, 0, 739.99, 0, 659.26, 0}, {0, 880.00, 0, 587.33, 0, 554.37}};

    private CalmMusic() {
    }

    static float[] part(int which) {
        float[] out = new float[(int) ((PART + RING) * RATE)];
        for (int c = 0; c < CHORDS[which].length; c++) {
            for (double hertz : CHORDS[which][c]) {
                chord(out, c * BAR, hertz);
            }
            if (BELLS[which][c] > 0) {
                bell(out, c * BAR + BAR / 2, BELLS[which][c]);
            }
        }
        float peak = 0;
        for (float v : out) {
            peak = Math.max(peak, Math.abs(v));
        }
        for (int i = 0; i < out.length; i++) {
            out[i] *= (float) (PEAK / peak);
        }
        return out;
    }

    private static void chord(float[] out, double at, double hertz) {
        int a = (int) (at * RATE);
        int n = (int) ((BAR + RING) * RATE);
        double step = 2 * Math.PI * hertz / RATE;
        for (int i = 0; i < n && a + i < out.length; i++) {
            double swell = Math.sin(Math.PI * i / n);
            out[a + i] += (float) (swell * swell * (Math.sin(i * step) + 0.18 * Math.sin(2 * i * step)));
        }
    }

    private static void bell(float[] out, double at, double hertz) {
        int a = (int) (at * RATE);
        double step = 2 * Math.PI * hertz / RATE;
        for (int i = 0; i < 3 * RATE && a + i < out.length; i++) {
            double t = i / RATE;
            out[a + i] += (float) (0.5 * Math.min(1, t / 0.02) * Math.exp(-t * 1.8) * Math.sin(i * step));
        }
    }
}
