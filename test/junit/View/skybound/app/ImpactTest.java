package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The weight of a hit: the short freeze and the sounds that overlap, checked without a window or a sound device. */
class ImpactTest {

    @Test
    @DisplayName("the freeze lasts 60 to 90 ms at any frame rate and loses no other time")
    void freeze() {
        assertTrue(HitStop.CAPTURE >= 0.060 && HitStop.CAPTURE <= 0.090);
        for (double fps : new double[]{30, 60, 144}) {
            HitStop h = new HitStop();
            double shown = h.pass(1 / fps);
            assertEquals(1 / fps, shown, 1e-12, "runs normally before the hit");
            h.hold(HitStop.CAPTURE);
            for (int i = 0; i < fps; i++) {
                shown += h.pass(1 / fps);
            }
            assertEquals(1 + 1 / fps - HitStop.CAPTURE, shown, 1e-9, fps + " fps");
        }
    }

    @Test
    @DisplayName("a skip ends the freeze")
    void release() {
        HitStop h = new HitStop();
        h.hold(1);
        h.release();
        assertEquals(0.01, h.pass(0.01), 1e-12);
    }

    @Test
    @DisplayName("sounds started at different moments play together, then the mixer is silent")
    void mix() {
        SoundMixer m = new SoundMixer();
        m.start(new float[]{0.1f, 0.1f, 0.1f, 0.1f}, 1);
        float[] out = new float[2];
        assertTrue(m.mix(out));
        assertEquals(0.1f, out[0], 1e-6);
        m.start(new float[]{0.2f, 0.2f, 0.2f}, 0.5);
        m.mix(out);
        assertEquals(0.2f, out[0], 1e-6, "0.1 + 0.2 at half volume");
        m.mix(out);
        assertEquals(0.1f, out[0], 1e-6, "only the second one is left");
        assertEquals(0f, out[1], 1e-6);
        assertTrue(!m.mix(out), "nothing left to play");
    }

    @Test
    @DisplayName("many loud sounds at once never go past full volume")
    void limit() {
        SoundMixer m = new SoundMixer();
        for (int i = 0; i < 12; i++) {
            m.start(new float[]{0.9f, -0.9f}, 1);
        }
        float[] out = new float[2];
        m.mix(out);
        assertTrue(out[0] <= 1 && out[0] > 0.8 && out[1] >= -1 && out[1] < -0.8);
    }
}
