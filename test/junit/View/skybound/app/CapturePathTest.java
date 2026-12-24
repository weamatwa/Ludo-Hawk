package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The capture flight: the piece leaves its square only in the claws, hangs under them, and ends in its socket. */
class CapturePathTest {

    private static final double W = 1366;
    private static final double CELL = 40;
    private static final int GRID = 15;
    /** The board in the smallest supported window: its left edge and the room above it. */
    private static final double X = (W - GRID * CELL) / 2;
    private static final double Y = 32;
    private static final Point2D MIDDLE = new Point2D(X + 7.5 * CELL, Y + 7.5 * CELL);
    private static final double[] CORNERS = {3, 12};

    private interface Check {
        void path(CapturePath p, Point2D target, Point2D socket);
    }

    /** Every square, every island as the piece's home, from the medallion and from every island. */
    private static void everyFlight(Check c) {
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                Point2D target = new Point2D(X + (col + .5) * CELL, Y + (row + .5) * CELL);
                for (double sx : CORNERS) {
                    for (double sy : CORNERS) {
                        Point2D socket = new Point2D(X + (sx + .95) * CELL, Y + (sy - .95) * CELL);
                        for (Point2D perch : new Point2D[]{MIDDLE, new Point2D(X + 3 * CELL, Y + 2.5 * CELL),
                                new Point2D(X + 12 * CELL, Y + 11.5 * CELL)}) {
                            HawkActor h = new HawkActor();
                            h.placeAt(perch);
                            c.path(new CapturePath(h.state(CELL), target, perch, MIDDLE, CELL), target, socket);
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("the piece stays on its square until the claws have closed on it")
    void waitsForTheClaws() {
        everyFlight((p, target, socket) -> {
            for (double k = 0; k <= CapturePath.GRAB; k += 0.02) {
                CapturePath.Moment m = p.at(k, socket);
                assertEquals(target.getX(), m.pieceX(), 1e-9);
                assertEquals(target.getY(), m.pieceY(), 1e-9);
                assertEquals(0, m.pieceLift(), 1e-9);
            }
            HawkState grab = p.at(CapturePath.GRAB, socket).hawk();
            assertEquals(0, target.distance(grab.x(), grab.y()), 1e-6, "the hawk is over the square");
            assertEquals(CapturePath.hold() * CELL, grab.height(), 1e-6, "with its claws on the piece");
        });
    }

    @Test
    @DisplayName("the piece hangs under closed claws for the whole carry")
    void carried() {
        everyFlight((p, target, socket) -> {
            for (double k = CapturePath.GRAB + 0.02; k <= CapturePath.RELEASE - 0.02; k += 0.02) {
                CapturePath.Moment m = p.at(k, socket);
                HawkState h = m.hawk();
                assertTrue(h.grip() > 0.95 && h.reach() > 0.95, "claws closed, legs down at " + k);
                assertEquals(h.x(), m.pieceX(), CELL * 0.1);
                assertEquals(h.y() - h.height() + CapturePath.hold() * CELL, m.pieceY() - m.pieceLift(), 1e-6);
                assertTrue(m.pieceLift() >= -1e-9);
            }
        });
    }

    @Test
    @DisplayName("it falls into its own socket, even when the island floats, and lies still at the end")
    void socket() {
        everyFlight((p, target, socket) -> {
            Point2D moved = socket.add(0, 3);
            CapturePath.Moment m = p.at(1, moved);
            assertEquals(moved.getX(), m.pieceX(), 1e-9);
            assertEquals(moved.getY(), m.pieceY(), 1e-9);
            assertEquals(0, m.pieceLift(), 1e-9);
            assertEquals(0, p.at(CapturePath.TOUCH, moved).pieceLift(), 1e-6);
        });
    }

    @Test
    @DisplayName("nothing jumps: hawk and piece move smoothly through every phase")
    void smooth() {
        everyFlight((p, target, socket) -> {
            CapturePath.Moment last = p.at(0, socket);
            double step = 1 / (60 * CapturePath.SECONDS);
            for (double k = step; k <= 1; k += step) {
                CapturePath.Moment m = p.at(k, socket);
                HawkState a = last.hawk();
                HawkState b = m.hawk();
                double moved = Math.hypot(b.x() - a.x(), b.y() - b.height() - a.y() + a.height());
                assertTrue(moved < CELL * 0.75, "hawk moved " + moved / CELL + " cells at " + k);
                assertTrue(Math.abs(Math.sin((b.heading() - a.heading()) / 2)) < 0.2, "turned too fast at " + k);
                assertTrue(Math.hypot(m.pieceX() - last.pieceX(), m.pieceY() - m.pieceLift() - last.pieceY()
                        + last.pieceLift()) < CELL * 0.75, "piece jumped at " + k);
                last = m;
            }
        });
    }

    @Test
    @DisplayName("the hawk's body stays on the screen for every square")
    void onScreen() {
        everyFlight((p, target, socket) -> {
            for (double k = 0; k <= 1; k += 0.02) {
                HawkState h = p.at(k, socket).hawk();
                assertTrue(h.y() - h.height() > CELL * 0.25, "too high at " + k + ": " + (h.y() - h.height()));
                assertTrue(h.x() > 0 && h.x() < W);
            }
        });
    }

    @Test
    @DisplayName("on the tilted view the model points where it flies")
    void yaw() {
        for (double a = -3; a <= 3; a += 0.25) {
            double turn = Math.toRadians(HawkStage3D.yaw(a));
            double x = Math.cos(turn);
            double y = Math.sin(turn) * Math.sin(Math.toRadians(HawkStage3D.TILT));
            assertEquals(0, Math.sin(Math.atan2(y, x) - a), 1e-9);
            assertTrue(Math.cos(Math.atan2(y, x) - a) > 0);
        }
    }
}
