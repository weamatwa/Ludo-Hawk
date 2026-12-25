package View.skybound.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CutSceneTest {

    private static final class Probe extends CutScene {
        final List<Double> shown = new ArrayList<>();
        int released;

        Probe(double speed, int[] over) {
            super(null, () -> new ViewSettings(View.skybound.art.ArtKit.Mode.DAY,
                    View.skybound.art.ArtKit.Quality.HIGH, false, false, false, speed, 1, false, false, true, false),
                    1, () -> over[0]++);
        }

        @Override
        protected void show(double t) {
            shown.add(t);
        }

        @Override
        protected void release() {
            released++;
        }
    }

    private static int framesToEnd(Probe p, double dt) {
        int n = 0;
        while (!p.isOver() && n < 10_000) {
            p.tick(0, dt);
            n++;
        }
        return n;
    }

    @Test
    @DisplayName("it reaches its last moment and ends once, at every frame rate and speed")
    void endsOnce() {
        for (double dt : new double[]{1 / 144.0, 1 / 60.0, 1 / 20.0, 0.5}) {
            for (double speed : new double[]{1, 2, 3}) {
                int[] over = {0};
                Probe p = new Probe(speed, over);
                framesToEnd(p, dt);
                p.tick(0, dt);
                p.skip();
                assertEquals(1, over[0]);
                assertEquals(1, p.released);
                assertEquals(1.0, p.shown.get(p.shown.size() - 1), 1e-9);
            }
        }
    }

    @Test
    @DisplayName("skipping ends it once, before the first picture and in the middle")
    void skip() {
        for (int frames : new int[]{0, 1, 10}) {
            int[] over = {0};
            Probe p = new Probe(1, over);
            for (int i = 0; i < frames; i++) {
                p.tick(0, 1 / 60.0);
            }
            p.skip();
            p.skip();
            p.tick(0, 1 / 60.0);
            assertEquals(1, over[0]);
            assertEquals(1, p.released);
        }
    }

    @Test
    @DisplayName("a long pause between two frames does not jump over the scene")
    void slowFrame() {
        Probe p = new Probe(1, new int[1]);
        assertTrue(framesToEnd(p, 5) >= 20);
    }
}
