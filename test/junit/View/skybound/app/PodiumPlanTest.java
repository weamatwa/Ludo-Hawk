package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Rectangle2D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.BiConsumer;

/** The podium's layout and timing: fair, readable and complete in every window. */
class PodiumPlanTest {

    private static final double[][] WINDOWS = {{1024, 640, 1.4}, {1024, 640, 1.0}, {1024, 640, 0.9}, {1024, 768, 1.4},
            {1280, 720, 1.2}, {1440, 860, 1.0}, {1536, 864, 1.25}, {1920, 1080, 1.0}, {1920, 1080, 1.4},
            {1920, 640, 1.0}};

    /** Every window with 2, 3 and 4 places, and with two pairs. */
    private static void everywhere(BiConsumer<PodiumPlan, String> check) {
        for (double[] w : WINDOWS) {
            for (int n = 2; n <= 5; n++) {
                boolean pairs = n == 5;
                PodiumPlan p = new PodiumPlan(pairs ? 4 : n, pairs, w[0], w[1], w[2]);
                check.accept(p, (pairs ? "pairs" : n + " places") + " at " + w[0] + "x" + w[1] + " scale " + w[2]);
            }
        }
    }

    @Test
    @DisplayName("nothing overlaps: no island another island or its name, no name another name")
    void noOverlaps() {
        everywhere((p, where) -> {
            List<PodiumPlan.Spot> s = p.spots();
            for (int i = 0; i < s.size(); i++) {
                for (int j = 0; j < s.size(); j++) {
                    if (i != j) {
                        assertFalse(s.get(i).body().intersects(s.get(j).body()), where + ": islands " + i + " " + j);
                        assertFalse(s.get(i).name().intersects(s.get(j).name()), where + ": names " + i + " " + j);
                        assertFalse(s.get(i).name().intersects(s.get(j).body()), where + ": name " + i + " on " + j);
                    }
                }
            }
        });
    }

    @Test
    @DisplayName("riders and names are inside the window and above the card, and a name has room for 15 letters")
    void aboveTheCard() {
        everywhere((p, where) -> {
            for (PodiumPlan.Spot s : p.spots()) {
                Rectangle2D b = s.body();
                assertTrue(b.getMinX() >= 0 && b.getMinY() >= 0 && b.getMaxX() <= p.free().getMaxX(), where);
                assertTrue(s.name().getMinX() >= 0 && s.name().getMaxX() <= p.free().getMaxX(), where);
                assertTrue(s.name().getMaxY() <= p.free().getMinY(), where + ": " + s.name());
                assertTrue(s.name().getWidth() >= 122 * p.letters(), where + ": " + s.name().getWidth());
                assertTrue(s.size() >= 110, where + ": size " + s.size());
            }
        });
    }

    @Test
    @DisplayName("the card gets the lower 30 percent, and at least 210 pixels at scale 1")
    void roomForTheCard() {
        for (double[] w : WINDOWS) {
            Rectangle2D free = new PodiumPlan(3, false, w[0], w[1], w[2]).free();
            assertTrue(free.getHeight() >= w[1] * 0.3 - 1e-9 && free.getHeight() >= 210 * w[2] - 1e-9);
            assertEquals(w[1], free.getMaxY(), 1e-9);
            assertEquals(w[0], free.getWidth(), 1e-9);
        }
    }

    @Test
    @DisplayName("a better place stands higher and is larger; second left and third right of the winner in the middle")
    void ranks() {
        for (double[] w : WINDOWS) {
            for (int n = 2; n <= 4; n++) {
                List<PodiumPlan.Spot> s = new PodiumPlan(n, false, w[0], w[1], w[2]).spots();
                for (int i = 1; i < n; i++) {
                    assertEquals(i + 1, s.get(i).rank());
                    assertTrue(s.get(i).deck() > s.get(i - 1).deck());
                    assertTrue(s.get(i).size() < s.get(i - 1).size());
                }
                assertTrue(s.get(1).x() < s.get(0).x());
                if (n > 2) {
                    assertEquals(w[0] / 2, s.get(0).x(), 1e-9);
                    assertTrue(s.get(2).x() > s.get(0).x());
                }
            }
        }
    }

    @Test
    @DisplayName("partners stand at one height, side by side, and come up together")
    void partners() {
        for (double[] w : WINDOWS) {
            PodiumPlan p = new PodiumPlan(4, true, w[0], w[1], w[2]);
            List<PodiumPlan.Spot> s = p.spots();
            for (int i = 0; i < 4; i += 2) {
                assertEquals(1 + i / 2, s.get(i).rank());
                assertEquals(s.get(i).rank(), s.get(i + 1).rank());
                assertEquals(s.get(i).deck(), s.get(i + 1).deck(), 1e-9);
                assertEquals(s.get(i).size(), s.get(i + 1).size(), 1e-9);
                assertEquals(p.start(i), p.start(i + 1), 1e-9);
            }
            assertTrue(s.get(0).deck() < s.get(2).deck());
            assertTrue(s.get(1).x() - s.get(0).x() < s.get(2).x() - s.get(1).x());
        }
    }

    @Test
    @DisplayName("the last place comes first, the winner last, and all is done in about four seconds")
    void order() {
        for (int n = 2; n <= 4; n++) {
            PodiumPlan p = new PodiumPlan(n, false, 1440, 860, 1);
            for (int i = 1; i < n; i++) {
                assertTrue(p.start(i) < p.start(i - 1));
                assertTrue(p.stands(i) < p.stands(i - 1));
            }
            assertTrue(p.settled() > p.stands(0) && p.settled() < 4.9, n + ": " + p.settled());
        }
    }

    @Test
    @DisplayName("when it is settled everyone is up, named and calm again, and the light is on the winner")
    void finished() {
        everywhere((p, where) -> {
            double t = p.settled();
            for (int i = 0; i < p.spots().size(); i++) {
                assertEquals(0, p.risen(i, 0), 1e-9);
                assertEquals(1, p.risen(i, t), 1e-9);
                assertEquals(1, p.named(i, t), 1e-9);
                assertEquals(0, p.sigh(i, t), 1e-9);
            }
            assertEquals(1, p.warm(t), 1e-9);
            assertEquals(1, p.proud(t), 1e-9);
            assertEquals(1, p.hawkSeen(t), 1e-9);
        });
    }

    @Test
    @DisplayName("only the third and fourth sigh, never more than half, and only after the winner stands")
    void friendly() {
        PodiumPlan p = new PodiumPlan(4, false, 1440, 860, 1);
        for (double t = 0; t < 6; t += 0.05) {
            assertEquals(0, p.sigh(0, t), 1e-9);
            assertEquals(0, p.sigh(1, t), 1e-9);
            assertTrue(p.sigh(2, t) <= 0.5 && p.sigh(3, t) <= 0.5);
            if (t < p.stands(0)) {
                assertEquals(0, p.sigh(3, t), 1e-9);
            }
        }
        PodiumPlan pairs = new PodiumPlan(4, true, 1440, 860, 1);
        assertEquals(0, pairs.sigh(3, pairs.stands(0) + 0.6), 1e-9);
    }

    @Test
    @DisplayName("the hawk goes once around the winner, never jumps, and then stays behind the islands")
    void hawk() {
        PodiumPlan p = new PodiumPlan(3, false, 1440, 860, 1);
        double turned = 0;
        PodiumPlan.Flight before = p.hawk(p.settled() - 2);
        for (double t = p.settled() - 2; t < p.settled() + 40; t += 0.01) {
            PodiumPlan.Flight f = p.hawk(t);
            assertTrue(f.at().distance(before.at()) < 0.16, "jump at " + t);
            if (t < p.settled()) {
                double d = f.heading() - before.heading();
                turned += Math.atan2(Math.sin(d), Math.cos(d));
            } else {
                assertTrue(f.at().getZ() > 0.3, "in front of the islands at " + t);
            }
            before = f;
        }
        assertEquals(2 * Math.PI, Math.abs(turned), 1.2);
    }
}
