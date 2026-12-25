package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The hawk's voice, checked by its numbers: strong, clean at both ends, and shaped like a hawk's scream. */
class HawkVoiceTest {

    private static final double RATE = 44_100;

    private static double peak(float[] s) {
        double top = 0;
        for (float v : s) {
            assertTrue(Float.isFinite(v));
            top = Math.max(top, Math.abs(v));
        }
        return top;
    }

    /** How strong {@code hertz} is in the 40 ms from {@code at} (Goertzel). */
    private static double strength(float[] s, double at, double hertz) {
        int from = (int) (at * RATE);
        double c = 2 * Math.cos(2 * Math.PI * hertz / RATE);
        double a = 0;
        double b = 0;
        for (int i = from; i < from + 1764; i++) {
            double n = s[i] + c * a - b;
            b = a;
            a = n;
        }
        return a * a + b * b - c * a * b;
    }

    /** The strongest pitch between 1.2 and 4 kHz. */
    private static double heard(float[] s, double at) {
        double best = 0;
        double top = -1;
        for (double f = 1200; f <= 4000; f += 20) {
            double v = strength(s, at, f);
            if (v > top) {
                top = v;
                best = f;
            }
        }
        return best;
    }

    @Test
    @DisplayName("every cry is heard but not too loud, starts and ends in silence")
    void levels() {
        for (float[] s : new float[][]{HawkVoice.hunt(0), HawkVoice.hunt(1), HawkVoice.hunt(2), HawkVoice.triumph()}) {
            assertEquals(HawkVoice.PEAK, peak(s), 1e-3);
            assertTrue(Math.abs(s[0]) < 0.01 && Math.abs(s[s.length - 1]) < 0.01, "no click");
        }
        assertTrue(HawkVoice.PEAK < 0.3 && peak(HawkVoice.call()) < HawkVoice.PEAK
                && peak(HawkVoice.wing()) < HawkVoice.PEAK);
    }

    @Test
    @DisplayName("the scream jumps up near 3 kHz and falls away")
    void shape() {
        float[] s = HawkVoice.hunt(1);
        double early = heard(s, 0.2);
        double late = heard(s, 1.3);
        assertTrue(early > 2700 && early < 3400, "early " + early);
        assertTrue(late < early - 500, "late " + late);
    }

    @Test
    @DisplayName("the scream is hoarse: it shivers around its pitch, and more toward the end")
    void hoarse() {
        float[] s = HawkVoice.hunt(1);
        assertTrue(spread(s, 0.2) > 60, "a clean tone would be a whistle: " + spread(s, 0.2));
        assertTrue(spread(s, 1.0) > spread(s, 0.2));
    }

    /** How wide the voice is around its pitch, in hertz, over a tenth of a second. */
    private static double spread(float[] s, double at) {
        double sum = 0;
        double middle = 0;
        double wide = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (double f = 1200; f <= 4400; f += 25) {
                double v = strength(s, at, f) + strength(s, at + 0.04, f) + strength(s, at + 0.08, f);
                if (pass == 0) {
                    sum += v;
                    middle += v * f;
                } else {
                    wide += v * (f - middle / sum) * (f - middle / sum);
                }
            }
        }
        return Math.sqrt(wide / sum);
    }

    @Test
    @DisplayName("the hunting cry is falling away when the claws close")
    void timing() {
        double grab = CapturePath.GRAB * CapturePath.SECONDS;
        float[] s = HawkVoice.hunt(1);
        double before = 0;
        double after = 0;
        for (int i = 0; i < s.length; i++) {
            if (i / RATE < grab) {
                before += s[i] * s[i];
            } else {
                after += s[i] * s[i];
            }
        }
        assertTrue(after < 0.12 * before, "after " + after / before);
    }

    @Test
    @DisplayName("wing beats are heard at takeoff and during the carry, not in the dive")
    void strokes() {
        assertEquals(0, CapturePath.strokes(0));
        int takeoff = CapturePath.strokes(0.2);
        assertTrue(takeoff >= 1);
        assertEquals(takeoff, CapturePath.strokes(CapturePath.GRAB));
        assertTrue(CapturePath.strokes(1) >= takeoff + 3);
    }
}
