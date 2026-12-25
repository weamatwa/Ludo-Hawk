package View.skybound.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrikeTimingTest {

    private static final List<StrikeTiming> BOTH = List.of(StrikeTiming.FULL, StrikeTiming.BRIEF);
    private static final double STEP = 0.001;

    @Test
    @DisplayName("the full scene lasts 1.7 seconds and the brief one 0.9")
    void lengths() {
        assertEquals(1.7, StrikeTiming.of(false).seconds());
        assertEquals(0.9, StrikeTiming.of(true).seconds());
    }

    @Test
    @DisplayName("at the first and the last moment nothing is left of the band, full and brief")
    void closedAtBothEnds() {
        for (StrikeTiming s : BOTH) {
            for (double t : new double[]{0, s.seconds()}) {
                assertEquals(0, s.band(t), 1e-9);
                assertEquals(0, s.line(t), 1e-9);
                assertEquals(0, s.words(t), 1e-9);
                assertEquals(0, s.flash(t, false), 1e-9);
                assertEquals(0, s.spark(t), 1e-9);
                assertEquals(0, s.shake(t), 1e-9);
            }
        }
    }

    @Test
    @DisplayName("the band opens out of a gold line and closes back into one")
    void lineFirstAndLast() {
        for (StrikeTiming s : BOTH) {
            assertTrue(s.line(0.04) > 0 && s.band(0.04) == 0);
            assertTrue(s.line(s.seconds() - 0.05) > 0 && s.band(s.seconds() - 0.05) < 1e-9);
            assertTrue(s.band(s.hit()) > 0.98, "it is open when the colours meet");
        }
    }

    @Test
    @DisplayName("nothing jumps from one picture to the next")
    void smooth() {
        for (StrikeTiming s : BOTH) {
            for (double t = STEP; t <= s.seconds(); t += STEP) {
                assertEquals(s.band(t - STEP), s.band(t), 0.05);
                assertEquals(s.strike(t - STEP), s.strike(t), 0.05);
                assertEquals(s.lunge(t - STEP), s.lunge(t), 0.05);
                assertEquals(s.meet(t - STEP), s.meet(t), 0.05);
                assertEquals(s.sad(t - STEP), s.sad(t), 0.05);
                assertEquals(s.words(t - STEP), s.words(t), 0.05);
            }
        }
    }

    @Test
    @DisplayName("strike and the other colour arrive exactly at the hit, and the shock begins there")
    void oneHit() {
        for (StrikeTiming s : BOTH) {
            assertEquals(1, s.strike(s.hit()), 1e-9);
            assertEquals(1, s.lunge(s.hit()), 1e-9);
            assertEquals(1, s.meet(s.hit()), 1e-9);
            assertTrue(s.meet(s.hit() - 0.02) < 1);
            assertEquals(0, s.shock(s.hit()), 1e-9);
            assertTrue(s.shock(s.hit() + 0.1) > 0.9);
        }
        assertEquals(1, StrikeTiming.FULL.sad(1.6), 1e-9);
        assertEquals(0, StrikeTiming.FULL.sad(1.0), 1e-9);
    }

    @Test
    @DisplayName("there is one gentle flash, never above 60 percent, and none in high contrast")
    void flash() {
        for (StrikeTiming s : BOTH) {
            int rises = 0;
            boolean up = false;
            for (double t = STEP; t <= s.seconds(); t += STEP) {
                double now = s.flash(t, false);
                assertTrue(now <= 0.6);
                assertEquals(0, s.flash(t, true));
                boolean rising = now > s.flash(t - STEP, false);
                rises += rising && !up ? 1 : 0;
                up = rising;
            }
            assertEquals(1, rises);
        }
    }

    @Test
    @DisplayName("the sound of the hit is asked for once, early enough, at every speed")
    void sound() {
        for (StrikeTiming s : BOTH) {
            for (double speed : new double[]{1, 2, 3}) {
                Set<Double> asked = new TreeSet<>();
                boolean struck = false;
                double early = SoundBank.LATENCY * speed;
                for (double t = 0; t <= s.seconds(); t += speed / 60) {
                    if (!struck && s.sounds(t, early)) {
                        struck = true;
                        asked.add(t);
                    }
                }
                assertEquals(1, asked.size());
                double heard = asked.iterator().next() + early;
                assertTrue(heard >= s.hit() && heard < s.hit() + speed / 60 + 1e-9);
            }
        }
    }

    @Test
    @DisplayName("the tremble starts at the hit and is over soon")
    void shake() {
        for (StrikeTiming s : BOTH) {
            assertEquals(0, s.shake(s.hit()));
            assertEquals(0, s.shake(s.hit() + 0.31));
            for (double t = 0; t < s.seconds(); t += STEP) {
                assertTrue(Math.abs(s.shake(t)) <= 1);
            }
        }
    }
}
