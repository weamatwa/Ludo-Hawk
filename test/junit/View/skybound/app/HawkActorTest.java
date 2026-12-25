package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.art.ArtKit;
import javafx.geometry.Point2D;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The living hawk flies where it is sent, lands, stays on screen-sized numbers, and respects reduced motion. */
class HawkActorTest {

    static final double CELL = 40;

    @Test
    @DisplayName("sent across the board, the hawk arrives and lands on its perch within a few seconds")
    void landsOnTarget() {
        HawkActor h = new HawkActor();
        h.placeAt(new Point2D(100, 100));
        Point2D island = new Point2D(600, 150);
        Point2D perch = new Point2D(350, 400);
        h.fly(List.of(new HawkActor.Waypoint(island, 0.55, false), new HawkActor.Waypoint(perch, 0, true)));
        assertFalse(h.isPerched());
        double t = 0;
        while (!h.isPerched() && t < 20) {
            h.tick(1 / 60.0, CELL, null, false);
            t += 1 / 60.0;
            ArtKit.HawkPose p = h.pose(CELL);
            assertTrue(Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.heading()));
            assertTrue(p.bank() >= -1 && p.bank() <= 1);
            assertTrue(p.altitude() >= 0 && p.altitude() <= 1);
            assertTrue(p.fold() >= 0 && p.fold() <= 1);
        }
        assertTrue(h.isPerched(), "never landed");
        assertTrue(t < 12, "took too long: " + t);
        assertTrue(h.position().distance(perch) < 1e-6);
    }

    @Test
    @DisplayName("the same flight looks the same at 30, 60 and 144 frames a second")
    void frameRateIndependent() {
        double[] times = new double[3];
        double[] rates = {30, 60, 144};
        for (int i = 0; i < 3; i++) {
            HawkActor h = new HawkActor();
            h.placeAt(new Point2D(0, 0));
            h.fly(List.of(new HawkActor.Waypoint(new Point2D(500, 0), 0, true)));
            double t = 0;
            while (!h.isPerched() && t < 20) {
                h.tick(1 / rates[i], CELL, null, false);
                t += 1 / rates[i];
            }
            times[i] = t;
        }
        assertTrue(Math.abs(times[0] - times[2]) < 0.6, "arrival times differ: " + times[0] + " vs " + times[2]);
    }

    @Test
    @DisplayName("with reduced motion the hawk does not fly: it is simply where it was going")
    void reducedMotion() {
        HawkActor h = new HawkActor();
        h.placeAt(new Point2D(0, 0));
        Point2D perch = new Point2D(300, 300);
        h.fly(List.of(new HawkActor.Waypoint(new Point2D(100, 0), 0.5, false), new HawkActor.Waypoint(perch, 0, true)));
        h.tick(1 / 60.0, CELL, null, true);
        assertTrue(h.isPerched());
        assertTrue(h.position().distance(perch) < 1e-6);
    }

    @Test
    @DisplayName("perched, it turns its head toward what it watches, never past its limits")
    void headTurns() {
        HawkActor h = new HawkActor();
        h.placeAt(new Point2D(0, 0));
        for (int i = 0; i < 240; i++) {
            h.tick(1 / 60.0, CELL, new Point2D(-200, 10), false);
        }
        double turn = h.pose(CELL).headTurn();
        assertTrue(Math.abs(turn) > 0.5 && Math.abs(turn) <= 1, "head turn " + turn);
        assertTrue(h.pose(CELL).perched());
    }

    @Test
    @DisplayName("hidden during the dive, it resumes from the castle and lands back on its perch")
    void hideAndResume() {
        HawkActor h = new HawkActor();
        h.placeAt(new Point2D(0, 0));
        h.hide();
        h.tick(1 / 60.0, CELL, null, false);
        assertTrue(h.isHidden());
        Point2D perch = new Point2D(200, 200);
        h.resumeAt(new Point2D(400, 50), Math.PI, 0.5, List.of(new HawkActor.Waypoint(perch, 0, true)));
        for (int i = 0; i < 60 * 15 && !h.isPerched(); i++) {
            h.tick(1 / 60.0, CELL, null, false);
        }
        assertTrue(h.isPerched());
        assertTrue(h.position().distance(perch) < 1e-6);
    }

    private static HawkActor sitting() {
        HawkActor h = new HawkActor();
        h.placeAt(new Point2D(300, 300));
        return h;
    }

    private static void run(HawkActor h, double seconds, boolean reduced) {
        for (int i = 0; i < Math.round(seconds * 60); i++) {
            h.tick(1 / 60.0, CELL, new Point2D(500, 320), reduced);
        }
    }

    @Test
    @DisplayName("every reaction happens in the middle, is over within a second, and leaves the hawk as it was")
    void reactionsAreShort() {
        for (HawkActor.Reaction r : HawkActor.Reaction.values()) {
            HawkActor h = sitting();
            run(h, 5, false);
            HawkState before = h.state(CELL);
            h.react(r);
            run(h, 0.3, false);
            assertTrue(h.isPerched() && h.reaction() == r, r + " did not start");
            HawkState during = h.state(CELL);
            assertTrue(Math.abs(during.pitch() - before.pitch()) + Math.abs(during.fold() - before.fold())
                    + Math.abs(during.headTurn() - before.headTurn()) > 0.05, r + " shows nothing");
            run(h, 0.75, false);
            assertTrue(h.reaction() == null, r + " is too long");
            run(h, 5, false);
            assertTrue(h.position().distance(300, 300) < 1e-6);
            assertTrue(Math.abs(h.state(CELL).pitch() - before.pitch()) < 0.5
                    && Math.abs(h.state(CELL).fold() - before.fold()) < 0.02, r + " leaves a trace");
        }
    }

    @Test
    @DisplayName("a more important reaction takes over, a less important one waits for nothing and is left out")
    void importance() {
        HawkActor h = sitting();
        h.react(HawkActor.Reaction.FLAP);
        h.react(HawkActor.Reaction.NOD);
        assertTrue(h.reaction() == HawkActor.Reaction.FLAP);
        h.react(HawkActor.Reaction.PROUD);
        assertTrue(h.reaction() == HawkActor.Reaction.PROUD);
    }

    @Test
    @DisplayName("it leans toward a piece in danger until that is over; not with reduced motion, and never in the air")
    void alert() {
        HawkActor h = sitting();
        run(h, 2, false);
        double upright = h.state(CELL).pitch();
        h.setAlert(true);
        run(h, 2, false);
        assertTrue(h.state(CELL).pitch() < upright - 12 && h.state(CELL).fold() < 0.8);
        h.setAlert(false);
        run(h, 4, false);
        assertTrue(Math.abs(h.state(CELL).pitch() - upright) < 0.5);
        h.setAlert(true);
        h.react(HawkActor.Reaction.FLAP);
        run(h, 1, true);
        assertTrue(h.reaction() == null && Math.abs(h.state(CELL).pitch() - upright) < 1);
        h.fly(List.of(new HawkActor.Waypoint(new Point2D(600, 300), 0, true)));
        h.react(HawkActor.Reaction.PROUD);
        assertTrue(h.reaction() == null);
    }
}
