package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.BoardView;
import java.awt.geom.Ellipse2D;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * GUI-HOME-01: the home lane has 5 squares and the finish (the color's triangle in the middle) is the 6th step after
 * the last arrow, as in the project's board pictures. A piece that reaches the triangle is finished at once; no piece
 * that still needs a step is drawn in a triangle.
 */
@DisplayName("Home lane and finish (GUI-HOME-01, FR-22 - FR-24)")
class HomeFinishTest {

    private static DiceStrategy dice(Difficulty level, int step) {
        return switch (level) {
            case EASY -> new StepOnlyDice(fixed(6, step));
            case MEDIUM -> new BoostDice(fixed(6, step), fixed(3, 2));
            case HARD -> new UltraBoostDice(fixed(6, step), fixed(6, 2));
        };
    }

    /** All four colors, {@code first} plays first. */
    private static Game game(Difficulty level, PlayerColor first) {
        List<PlayerColor> order = new ArrayList<>(List.of(PlayerColor.values()));
        Collections.rotate(order, -order.indexOf(first));
        List<Player> ps = order.stream().map(c -> new Player(c.toString(), c)).toList();
        Game g = new Game(level, ps, Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(level, new Random(1)));
        return g;
    }

    private static Piece put(Player p, int number, int steps) {
        Piece piece = p.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("5 lane squares, none in the middle, and the finish 6 steps after the last arrow, for every color")
    void laneAndFinish(Difficulty level) {
        Board b = BoardFactory.create(level, new Random(1));
        Cell finish = b.getFinish();
        for (PlayerColor c : PlayerColor.values()) {
            List<Cell> lane = b.getLane(c);
            assertEquals(5, lane.size(), level + " " + c);
            for (Cell cell : lane) {
                assertFalse(Math.abs(cell.row() - finish.row()) <= 1 && Math.abs(cell.col() - finish.col()) <= 1,
                        level + " " + c + " lane square " + cell + " lies in the middle 3 x 3");
            }
            assertEquals(b.stepsToArrow(c) + 6, b.stepsToFinish(c), level + " " + c);
            assertEquals(b.stepsToFinish(c) - 1, b.lastLaneStep(c));
            assertTrue(b.isInLane(c, b.lastLaneStep(c)));
            assertFalse(b.isInLane(c, b.stepsToFinish(c)));
            assertEquals(finish, b.cellAt(c, b.stepsToFinish(c)));
        }
    }

    @Test
    @DisplayName("the finish steps are Easy 56, Medium 115, Hard 187")
    void finishSteps() {
        assertEquals(56, BoardFactory.create(Difficulty.EASY, new Random(1)).stepsToFinish(PlayerColor.GREEN));
        assertEquals(115, BoardFactory.create(Difficulty.MEDIUM, new Random(1)).stepsToFinish(PlayerColor.GREEN));
        assertEquals(187, BoardFactory.create(Difficulty.HARD, new Random(1)).stepsToFinish(PlayerColor.GREEN));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("from the last lane square only a 1 finishes; the piece is finished at once and never moves again")
    void lastLaneSquareNeedsExactlyOne(Difficulty level) {
        for (PlayerColor c : PlayerColor.values()) {
            for (int roll = 1; roll <= 6; roll++) {
                Game g = game(level, c);
                Player p = g.getCurrentPlayer();
                int last = g.getBoard().lastLaneStep(c);
                Piece piece = put(p, 1, last);
                for (int n = 2; n <= Player.PIECES; n++) {
                    put(p, n, 10);
                }
                g.setDice(dice(level, roll));
                g.roll(p);
                List<Move> mine = g.getLegalMoves().stream().filter(m -> m.piece() == piece).toList();
                if (roll != 1) {
                    assertTrue(mine.isEmpty(), level + " " + c + ": " + roll + " from the last lane square is past the finish");
                    continue;
                }
                assertEquals(1, mine.size(), level + " " + c);
                assertTrue(g.reachesFinish(mine.get(0)));
                PieceCounts before = PieceCounts.of(p, g.getBoard());
                assertEquals(1, before.lane());
                g.move(p, mine.get(0));
                assertTrue(piece.isHome(), level + " " + c + ": a 1 brings it home");
                PieceCounts after = PieceCounts.of(p, g.getBoard());
                assertEquals(0, after.lane());
                assertEquals(1, after.finished(), level + " " + c + ": counted as finished at once");
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("a 6 from the last arrow lands exactly in the finish")
    void sixFromTheArrowFinishes(Difficulty level) {
        for (PlayerColor c : PlayerColor.values()) {
            Game g = game(level, c);
            Player p = g.getCurrentPlayer();
            Piece piece = put(p, 1, g.getBoard().stepsToArrow(c));
            for (int n = 2; n <= Player.PIECES; n++) {
                put(p, n, 10);
            }
            g.setDice(dice(level, 6));
            g.roll(p);
            int steps = g.getLastRoll().steps();
            Move m = g.getLegalMoves().stream().filter(x -> x.piece() == piece).findFirst().orElse(null);
            if (steps == 6) {
                assertTrue(m != null && g.reachesFinish(m), level + " " + c + ": arrow + 6 is the finish");
            } else {
                assertNull(m, level + " " + c + ": a multiplied " + steps + " from the arrow is past the finish");
            }
        }
    }

    @Test
    @DisplayName("finished pieces are never offered a move")
    void finishedPieceStays() {
        Game g = game(Difficulty.EASY, PlayerColor.YELLOW);
        Player p = g.getCurrentPlayer();
        Piece done = put(p, 1, g.getBoard().lastLaneStep(PlayerColor.YELLOW));
        g.setDice(dice(Difficulty.EASY, 1));
        g.roll(p);
        g.move(p, g.getLegalMoves().get(0));
        assertTrue(done.isHome());
        for (int roll = 1; roll <= 6; roll++) {
            Game h = game(Difficulty.EASY, PlayerColor.YELLOW);
            Player q = h.getCurrentPlayer();
            Piece home = put(q, 1, h.getBoard().stepsToFinish(PlayerColor.YELLOW));
            home.reachHome();
            put(q, 2, 10);
            h.setDice(dice(Difficulty.EASY, roll));
            h.roll(q);
            assertTrue(h.getLegalMoves().stream().noneMatch(m -> m.piece() == home), "roll " + roll);
        }
    }

    @Test
    @DisplayName("on screen, a piece on the last lane square is outside every triangle; a finished piece is inside its own")
    void drawnPositions() {
        for (PlayerColor c : PlayerColor.values()) {
            Game g = game(Difficulty.EASY, c);
            Player p = g.getCurrentPlayer();
            Piece lane = put(p, 1, g.getBoard().lastLaneStep(c));
            Piece home = put(p, 2, g.getBoard().stepsToFinish(c));
            home.reachHome();
            BoardView v = new BoardView();
            v.setSize(700, 700);
            v.setBoard(g.getBoard(), g.getPlayers());
            Ellipse2D laneShape = v.pieceShapes().get(lane);
            for (PlayerColor t : PlayerColor.values()) {
                assertFalse(v.finishTriangle(t).contains(laneShape.getCenterX(), laneShape.getCenterY()),
                        c + ": a piece that still needs a step is drawn in the " + t + " triangle");
            }
            assertTrue(v.cellBounds(g.getBoard().cellAt(c, lane.getSteps())).contains(laneShape.getCenterX(), laneShape.getCenterY()),
                    c + ": the piece is drawn on its last lane square");
            Ellipse2D homeShape = v.pieceShapes().get(home);
            assertTrue(v.finishTriangle(c).contains(homeShape.getCenterX(), homeShape.getCenterY()), c + ": finished piece in its triangle");
        }
    }

    @Test
    @DisplayName("the fourth piece home finishes the player; places follow the Finished state")
    void fourthPieceEndsTheGame() {
        List<Player> ps = List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW));
        Game g = new Game(Difficulty.EASY, ps, Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(Difficulty.EASY, new Random(1)));
        Board b = g.getBoard();
        Player mor = ps.get(0);
        for (int n = 1; n <= 3; n++) {
            put(mor, n, b.stepsToFinish(PlayerColor.GREEN)).reachHome();
        }
        Piece last = put(mor, 4, b.lastLaneStep(PlayerColor.GREEN));
        assertFalse(mor.isFinished(), "a piece on the last lane square isn't finished");
        g.setDice(dice(Difficulty.EASY, 1));
        g.roll(mor);
        g.move(mor, g.getLegalMoves().get(0));
        assertTrue(last.isHome() && mor.isFinished());
        assertTrue(g.isOver());
        assertSame(mor, g.getStandings().get(0));
        assertEquals(1, mor.getPlace());
        assertEquals(new PieceCounts(0, 0, 0, 4), PieceCounts.of(mor, b));
    }
}
