package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The opening's camera path and running order, checked without a window. */
class AscentPathTest {

    private static final double STEP = 1 / 60.0;

    @Test
    @DisplayName("a track passes through its keys, holds its ends and never overshoots")
    void track() {
        Track t = new Track(0, 5, 1, 5, 2, 9, 4, 1);
        assertEquals(5, t.at(-3), 1e-9);
        assertEquals(5, t.at(0.5), 1e-9, "flat between equal keys");
        assertEquals(9, t.at(2), 1e-9);
        assertEquals(1, t.at(4), 1e-9);
        assertEquals(1, t.at(99), 1e-9);
        for (double x = 0; x <= 4; x += 0.01) {
            assertTrue(t.at(x) >= 1 - 1e-9 && t.at(x) <= 9 + 1e-9, "at " + x);
        }
    }

    @Test
    @DisplayName("the opening is slow, 13 to 17 seconds, and ends on the finished menu")
    void endsOnMenu() {
        assertTrue(AscentPath.LENGTH >= 13 && AscentPath.LENGTH <= 17);
        AscentPath.Frame first = AscentPath.at(0);
        assertEquals(1, first.mist(), 1e-9);
        assertEquals(0, first.logo(), 1e-9);
        assertEquals(0, first.items(), 1e-9);
        AscentPath.Frame last = AscentPath.at(AscentPath.LENGTH);
        assertEquals(1, last.logo(), 1e-9);
        assertEquals(1, last.items(), 1e-9);
        assertEquals(0, last.mist(), 1e-9);
        assertEquals(0, last.world(), 1e-9);
        assertEquals(0, last.gaze(), 1e-9);
        assertEquals(-1, last.hawk(), 1e-9);
        assertEquals(0, last.bars(), 1e-9);
        assertEquals(0, last.glow(), 1e-9);
    }

    @Test
    @DisplayName("nothing jumps between two frames, and the camera only ever rises")
    void smooth() {
        AscentPath.Frame a = AscentPath.at(0);
        for (double t = STEP; t <= AscentPath.LENGTH; t += STEP) {
            AscentPath.Frame b = AscentPath.at(t);
            assertTrue(Math.abs(b.y() - a.y()) < 25 && Math.abs(b.z() - a.z()) < 25, "camera at " + t);
            assertTrue(b.y() <= a.y() + 1e-9, "rises at " + t);
            assertTrue(Math.abs(b.pitch() - a.pitch()) < 0.8, "pitch at " + t);
            assertTrue(Math.abs(b.mist() - a.mist()) < 0.06 && Math.abs(b.logo() - a.logo()) < 0.06
                    && Math.abs(b.world() - a.world()) < 0.06, "fades at " + t);
            a = b;
        }
    }

    @Test
    @DisplayName("one moment shows all four islands, at every window shape")
    void allFourTogether() {
        for (double[] size : new double[][]{{1366, 768}, {1920, 1080}, {1024, 640}}) {
            AscentPath.Frame f = AscentPath.at(AscentPath.OVERLOOK);
            for (PlayerColor c : PlayerColor.values()) {
                Point2D p = AscentPath.project(f, AscentPath.berth(c, size[0] / size[1]), size[0], size[1]);
                assertTrue(p.getX() > 0 && p.getX() < size[0] && p.getY() > 0 && p.getY() < size[1],
                        c + " at " + p + " in " + size[0] + "x" + size[1]);
            }
        }
    }

    @Test
    @DisplayName("the hawk crosses once, and is gone before the menu can be used")
    void hawk() {
        int starts = 0;
        double previous = -1;
        for (double t = 0; t <= AscentPath.LENGTH; t += STEP) {
            double h = AscentPath.at(t).hawk();
            if (previous < 0 && h >= 0) {
                starts++;
            }
            assertTrue(h < 0 || AscentPath.at(t).items() < 1, "at " + t);
            previous = h;
        }
        assertEquals(1, starts);
    }

    @Test
    @DisplayName("left alone, the opening finishes once; a key at any moment finishes it within a third of a second")
    void run() {
        for (double skipAt = 0; skipAt <= AscentPath.LENGTH + 1; skipAt += 0.25) {
            AscentRun run = new AscentRun();
            double t = 0;
            while (t < skipAt) {
                run.tick(STEP);
                t += STEP;
            }
            AscentPath.Frame before = run.frame();
            run.skip();
            run.skip();
            assertEquals(before.logo(), run.frame().logo(), 1e-9, "no jump at " + skipAt);
            double after = 0;
            while (!run.isDone() && after < 5) {
                run.tick(STEP);
                after += STEP;
            }
            assertTrue(after < 0.34, "skip at " + skipAt + " took " + after);
            assertEquals(1, run.frame().items(), 1e-9);
            assertEquals(0, run.frame().world(), 1e-9);
        }
        AscentRun alone = new AscentRun();
        double t = 0;
        while (!alone.isDone() && t < 20) {
            alone.tick(STEP);
            t += STEP;
        }
        assertEquals(AscentPath.LENGTH, t, 0.05);
    }

    @Test
    @DisplayName("the music is as long as the opening, never loud, silent at both ends, and fades when it is skipped")
    void music() {
        float[] m = OpeningMusic.make();
        assertTrue(m.length / 44_100.0 >= AscentPath.LENGTH);
        double top = 0;
        for (float v : m) {
            top = Math.max(top, Math.abs(v));
        }
        assertTrue(top > 0.2 && top < 0.4, "peak " + top);
        assertEquals(0, m[0], 0.001);
        assertEquals(0, m[m.length - 1], 0.001);
        SoundMixer mixer = new SoundMixer();
        mixer.start(m, 1);
        float[] block = new float[4410];
        mixer.mix(block);
        mixer.fade(m, 8820);
        mixer.mix(block);
        mixer.mix(block);
        mixer.mix(block); // rounding can leave a last sample after exactly 0.2 seconds
        assertFalse(mixer.isPlaying(), "gone after the fade");
    }

    @Test
    @DisplayName("a slow frame delays the opening instead of jumping it forward")
    void slowFrame() {
        AscentRun run = new AscentRun();
        run.tick(3);
        assertFalse(run.isDone());
        assertTrue(run.time() <= 0.05 + 1e-9);
    }
}
