package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Board;
import Model.Cell;
import Model.Difficulty;
import Model.Game;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import javafx.geometry.Point2D;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The Skybound board's geometry matches the model's board on every level: drawing and clicking agree. */
class BoardLayoutTest {

    static Board board(Difficulty level) {
        Game g = new Game(level, List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.YELLOW),
                new Player("C", PlayerColor.BLUE), new Player("D", PlayerColor.RED)));
        g.start();
        return g.getBoard();
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("every route square, lane square and the finish maps to its own on-screen cell, and a click there "
            + "finds that cell again")
    void routesMapOnScreen(Difficulty level) {
        Board b = board(level);
        for (double size : new double[]{600, 731, 1000}) {
            BoardLayout l = new BoardLayout(b, 37, 11, size);
            assertEquals(size, l.size(), 1e-9);
            for (PlayerColor c : PlayerColor.values()) {
                Set<Cell> seen = new HashSet<>();
                for (int s = 0; s <= b.stepsToFinish(c); s++) {
                    Cell cell = b.cellAt(c, s);
                    Point2D p = l.center(cell);
                    assertTrue(p.getX() > l.x() && p.getX() < l.x() + size, "inside the board");
                    assertTrue(p.getY() > l.y() && p.getY() < l.y() + size, "inside the board");
                    assertEquals(cell, l.cellAt(p.getX(), p.getY()), "a click on the centre finds the cell");
                    seen.add(cell);
                }
                // each step of a colour's way is a different cell (the route never stands still)
                assertEquals(b.stepsToFinish(c) + 1, seen.size(), c + " route has repeated cells on " + level);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("the sanctuaries and their sockets lie inside the board, off the track, and apart from each other")
    void sanctuariesOffTrack(Difficulty level) {
        Board b = board(level);
        BoardLayout l = new BoardLayout(b, 0, 0, 900);
        Set<Cell> track = new HashSet<>();
        for (Square s : b.getTrack()) {
            track.add(s.getCell());
        }
        for (PlayerColor c : PlayerColor.values()) {
            Set<Cell> sockets = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                Point2D p = l.slot(c, i);
                Cell under = l.cellAt(p.getX(), p.getY());
                assertTrue(under != null && !track.contains(under), "a socket of " + c + " sits on the track");
                sockets.add(under);
            }
            assertEquals(4, sockets.size());
            for (PlayerColor o : PlayerColor.values()) {
                if (o != c) {
                    assertNotEquals(l.sanctuaryCenter(c), l.sanctuaryCenter(o));
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("outside the board a click finds no cell")
    void outside(Difficulty level) {
        BoardLayout l = new BoardLayout(board(level), 100, 100, 500);
        assertEquals(null, l.cellAt(99, 300));
        assertEquals(null, l.cellAt(601, 300));
        assertEquals(null, l.cellAt(300, 601));
    }
}
