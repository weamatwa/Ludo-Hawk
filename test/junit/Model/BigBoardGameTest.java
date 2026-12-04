package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** T2.2: games on the Medium and Hard boards use the bigger board from start to finish. */
@DisplayName("Playing on the Medium and Hard boards")
class BigBoardGameTest {

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);

    private Game started(Difficulty level, DiceStrategy dice) {
        Game g = new Game(level, List.of(mor, noy), Clock.systemUTC(), new Random(3));
        g.start();
        g.setDice(dice);
        return g;
    }

    private void onlyPieceOut(int steps) {
        mor.getPiece(1).enterBoard();
        mor.getPiece(1).moveTo(steps);
        for (int n = 2; n <= Player.PIECES; n++) {
            mor.getPiece(n).reachHome();
        }
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("starting a game builds that level's board")
    void gameGetsItsLevelsBoard(Difficulty level) {
        Game g = new Game(level, List.of(mor, noy));
        g.start();
        assertEquals(level, g.getBoard().getDifficulty());
        assertEquals(level == Difficulty.MEDIUM ? 2 : 3, g.getBoard().getRingCount());
    }

    @Test
    @DisplayName("Medium: a 6 brings a piece out onto the player's corner start square")
    void pieceComesOutOnTheCorner() {
        Game g = started(Difficulty.MEDIUM, new BoostDice(fixed(6, 6), fixed(3, 2)));
        g.roll(mor);
        Move out = g.getLegalMoves().stream().filter(Move::leavesCastle).findFirst().orElseThrow();
        g.move(mor, out);
        Piece piece = out.piece();
        assertTrue(piece.isOnBoard());
        assertEquals(0, piece.getSteps());
        assertEquals(new Cell(0, 0), g.getBoard().cellAt(PlayerColor.GREEN, piece.getSteps()));
    }

    @Test
    @DisplayName("Medium: a move that passes the outer arrow carries on along the cross")
    void moveCrossesToTheNextRing() {
        Game g = started(Difficulty.MEDIUM, new BoostDice(fixed(6, 4), fixed(3, 2)));
        onlyPieceOut(55);
        g.roll(mor);
        Move move = g.getLegalMoves().get(0);
        assertEquals(59, move.to(), "55 + 4 x (2 - 1)");
        g.move(mor, move);
        assertEquals(0, g.getBoard().squareAt(PlayerColor.GREEN, 59).getRing(), "the piece is on the cross now");
        assertEquals(new Cell(7, 2), g.getBoard().cellAt(PlayerColor.GREEN, 59));
    }

    /**
     * Updated for T2.4: step 183 is in the home lane (182-186), where only the step die counts (FR-22). This test used
     * to multiply the roll there, which T2.2 did before FR-22 was built. It still checks the exact finish both ways.
     */
    @Test
    @DisplayName("Hard: a piece needs the exact roll to reach the finish at 187 (FR-23), in its lane by the step die only")
    void hardFinishNeedsTheExactRoll() {
        Game g = started(Difficulty.HARD, new UltraBoostDice(fixed(6, 5), fixed(6, 4)));
        onlyPieceOut(183);
        g.roll(mor);
        assertTrue(g.getLegalMoves().isEmpty(), "183 + 5 = 188 is past the finish (the UltraBoost doesn't count in the lane)");
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());

        Game again = started(Difficulty.HARD, new UltraBoostDice(fixed(6, 4), fixed(6, 6)));
        onlyPieceOut(183);
        again.roll(mor);
        Move last = again.getLegalMoves().get(0);
        assertEquals(187, last.to(), "183 + 4, not 183 + 4 x 5");
        assertTrue(again.reachesFinish(last));

        Game fromTrack = started(Difficulty.HARD, new UltraBoostDice(fixed(6, 2), fixed(6, 6)));
        onlyPieceOut(177);
        fromTrack.roll(mor);
        Move crossing = fromTrack.getLegalMoves().get(0);
        assertEquals(187, crossing.to(), "from the track the whole roll counts: 177 + 2 x 5 lands exactly in the finish");
        assertTrue(fromTrack.reachesFinish(crossing));
    }

    /**
     * T2.13 (B7): the end of a game on the bigger boards. Three of Mor's pieces are home and the fourth is 3 squares
     * before the finish, in the home lane, where only the step die counts (FR-22); a 3 brings it home.
     */
    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("Medium and Hard: the last piece home ends a 2-player game with standings, the winner in 1st place (FR-38, FR-39)")
    void mediumAndHardEndWithStandings(Difficulty level) {
        DiceStrategy dice = level == Difficulty.MEDIUM
                ? new BoostDice(fixed(6, 3), fixed(3, 3))
                : new UltraBoostDice(fixed(6, 3), fixed(6, 6));
        Game g = started(level, dice);
        int finish = g.getBoard().stepsToFinish(PlayerColor.GREEN);
        onlyPieceOut(finish - 3);
        List<GameEvent.Type> events = new ArrayList<>();
        g.addListener(e -> events.add(e.type()));

        g.roll(mor);
        Move last = g.getLegalMoves().get(0);
        assertEquals(finish, last.to(), "3 squares in the lane, the multiplier doesn't count there");
        g.move(mor, last);

        assertEquals(TurnOutcome.GAME_OVER, g.getOutcome());
        assertTrue(g.isOver());
        assertEquals(GameEvent.Type.GAME_OVER, events.get(events.size() - 1), "the last event is the end of the game");
        assertEquals(List.of(mor, noy), g.getStandings(), "with one player left, Noy takes the last place");
        assertEquals(1, mor.getPlace());
        assertEquals(2, noy.getPlace());
        GameResult result = g.getResult();
        assertNotNull(result);
        assertSame(mor, result.winner(), "the winner is place 1");
        assertEquals(level, result.difficulty(), "the result keeps the level for the history (FR-40)");
        assertEquals(List.of(mor, noy), result.standings());
    }
}
