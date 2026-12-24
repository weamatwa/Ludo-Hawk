package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Hawk Vision's odds stay readable: no piece and no other label covers them. */
class LabelPlacerTest {

    static final LabelPlacer.Box BOARD = new LabelPlacer.Box(300, 300, 640, 640);

    @Test
    @DisplayName("with nothing in the way, a label sits just above its square")
    void prefersAbove() {
        LabelPlacer.Box b = LabelPlacer.place(List.of(new LabelPlacer.Request(300, 300, 40, 16, 20)), List.of(),
                BOARD).get(0);
        assertEquals(300, b.x(), 1e-9);
        assertEquals(300 - 28, b.y(), 1e-9);
    }

    @Test
    @DisplayName("a piece above the square pushes the label to a free side")
    void avoidsPiece() {
        LabelPlacer.Box piece = new LabelPlacer.Box(300, 260, 32, 32);
        LabelPlacer.Box b = LabelPlacer.place(List.of(new LabelPlacer.Request(300, 300, 40, 16, 20)),
                List.of(piece), BOARD).get(0);
        assertEquals(0, b.overlap(piece), 1e-9);
    }

    @Test
    @DisplayName("a full column of neighbouring squares gets separate labels that cover no square")
    void columnOfTargets() {
        List<LabelPlacer.Request> requests = new ArrayList<>();
        List<LabelPlacer.Box> squares = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            requests.add(new LabelPlacer.Request(580, 200 + 40 * i, 34, 17, 18));
            squares.add(new LabelPlacer.Box(580, 200 + 40 * i, 32, 32));
        }
        List<LabelPlacer.Box> placed = LabelPlacer.place(requests, squares, BOARD);
        for (int i = 0; i < placed.size(); i++) {
            for (LabelPlacer.Box s : squares) {
                assertEquals(0, placed.get(i).overlap(s), 1e-9, "label " + i + " covers a square");
            }
            for (int j = 0; j < i; j++) {
                assertEquals(0, placed.get(i).overlap(placed.get(j)), 1e-9, "labels " + i + " and " + j);
            }
        }
    }

    @Test
    @DisplayName("labels at the edge stay inside the board area")
    void staysInside() {
        for (LabelPlacer.Box b : LabelPlacer.place(List.of(new LabelPlacer.Request(-15, -15, 60, 16, 18),
                new LabelPlacer.Request(615, 615, 60, 16, 18)), List.of(), BOARD)) {
            assertEquals(b.w() * b.h(), b.overlap(BOARD), 1e-6);
        }
        assertTrue(LabelPlacer.place(List.of(), List.of(), BOARD).isEmpty());
    }
}
