package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T2.4: which moves a roll offers. A 6 on the step die can bring a piece out of the castle, whatever the multiplier
 * die shows (FR-10), and a piece already in its home lane walks the step die only (FR-22).
 * Boards: Medium's lane is steps 110-114 with the finish at 115, Hard's is 182-186 with the finish at 187.
 */
@DisplayName("Move choices: castle exit and home-lane moves (FR-10, FR-22)")
class MoveChoiceTest {

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);

    private Game game(Difficulty level, DiceStrategy dice) {
        Game g = new Game(level, List.of(mor, noy), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(level, new Random(1)));
        g.setDice(dice);
        return g;
    }

    private static DiceStrategy medium(int step, int boost) {
        return new BoostDice(fixed(6, step), fixed(3, boost));
    }

    private static DiceStrategy hard(int step, int ultra) {
        return new UltraBoostDice(fixed(6, step), fixed(6, ultra));
    }

    /** Puts one of Mor's pieces on the board at the given step. */
    private Piece place(int number, int steps) {
        Piece piece = mor.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private Move moveOf(Game g, Piece piece) {
        return g.getLegalMoves().stream().filter(m -> m.piece() == piece).findFirst().orElseThrow();
    }

    private boolean canMove(Game g, Piece piece) {
        return g.getLegalMoves().stream().anyMatch(m -> m.piece() == piece);
    }

    // ---------------- FR-10: castle exit ----------------

    @Test
    @DisplayName("a 6 on the step die lets any castle piece out onto the start square")
    void sixLetsAPieceOut() {
        Game g = game(Difficulty.MEDIUM, medium(6, 2));
        g.roll(mor);
        assertEquals(4, g.getLegalMoves().size());
        assertTrue(g.getLegalMoves().stream().allMatch(m -> g.kindOf(m) == Move.Kind.LEAVE_CASTLE));
        Piece piece = mor.getPiece(1);
        g.move(mor, moveOf(g, piece));
        assertTrue(piece.isOnBoard());
        assertEquals(0, piece.getSteps());
        assertEquals(g.getBoard().getStartSquare(PlayerColor.GREEN).getCell(), g.getBoard().cellAt(PlayerColor.GREEN, piece.getSteps()));
        assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome(), "the 6 still gives another roll");
    }

    @ParameterizedTest(name = "step die {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    @DisplayName("without a 6 on the step die no piece leaves the castle, even when the multiplied roll is 6 or more")
    void noSixNoCastleExit(int step) {
        Game g = game(Difficulty.MEDIUM, medium(step, 3));
        g.roll(mor);
        assertTrue(g.getLegalMoves().isEmpty());
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
        assertSame(noy, g.getCurrentPlayer());
        assertTrue(mor.getPieces().stream().allMatch(Piece::isInCastle));
    }

    @Test
    @DisplayName("on a 6 the player chooses: bring a piece out, or walk a piece on the board by the multiplied roll")
    void sixOffersBothChoices() {
        Game g = game(Difficulty.MEDIUM, medium(6, 2));
        Piece walker = place(1, 5);
        g.roll(mor);
        assertEquals(3, g.getLegalMoves().stream().filter(Move::leavesCastle).count());
        Move walk = moveOf(g, walker);
        assertEquals(Move.Kind.TRACK, g.kindOf(walk));
        assertEquals(11, walk.to(), "5 + 6 x (2 - 1)");

        g.move(mor, walk);
        assertEquals(11, walker.getSteps());
        assertEquals(3, mor.getPieces().stream().filter(Piece::isInCastle).count(), "taking the walk leaves the castle alone");

        Game other = game(Difficulty.MEDIUM, medium(6, 2));
        Piece stays = place(1, 5);
        other.roll(mor);
        other.move(mor, moveOf(other, mor.getPiece(2)));
        assertEquals(5, stays.getSteps(), "taking the castle exit leaves the walker where it was");
        assertTrue(mor.getPiece(2).isOnBoard());
    }

    @Test
    @DisplayName("a 6 with a multiplier that leaves 0 steps still lets a piece out, while nothing walks 0 steps")
    void castleExitWithZeroSteps() {
        Game g = game(Difficulty.HARD, hard(6, 1));
        Piece onTrack = place(1, 10);
        g.roll(mor);
        assertEquals(0, g.getLastRoll().steps());
        assertEquals(3, g.getLegalMoves().size());
        assertTrue(g.getLegalMoves().stream().allMatch(Move::leavesCastle));
        assertFalse(canMove(g, onTrack), "a piece on the track can't walk 0 steps");
    }

    // ---------------- FR-09 / FR-22: how far a piece walks ----------------

    @ParameterizedTest(name = "{0}: step {1}, multiplier {2} -> {3} steps")
    @CsvSource({"EASY, 4, 0, 4", "MEDIUM, 4, 3, 8", "MEDIUM, 4, 1, 0", "HARD, 5, 6, 25", "HARD, 5, 1, 0"})
    @DisplayName("a piece on the track walks what the level's dice rule gives")
    void trackUsesTheDiceRule(Difficulty level, int step, int multiplier, int expected) {
        DiceStrategy dice = switch (level) {
            case EASY -> new StepOnlyDice(fixed(6, step));
            case MEDIUM -> medium(step, multiplier);
            case HARD -> hard(step, multiplier);
        };
        Game g = game(level, dice);
        Piece piece = place(1, 20);
        g.roll(mor);
        if (expected == 0) {
            assertFalse(canMove(g, piece));
        } else {
            Move move = moveOf(g, piece);
            assertEquals(Move.Kind.TRACK, g.kindOf(move));
            assertEquals(20 + expected, move.to());
        }
    }

    @Test
    @DisplayName("Medium: with step 4 and Boost 3 a track piece walks 8, a piece in its lane walks 4")
    void laneIgnoresBoost() {
        Game g = game(Difficulty.MEDIUM, medium(4, 3));
        Piece track = place(1, 20);
        Piece lane = place(2, 110);
        g.roll(mor);
        assertEquals(28, moveOf(g, track).to());
        Move laneMove = moveOf(g, lane);
        assertEquals(Move.Kind.HOME_LANE, g.kindOf(laneMove));
        assertEquals(114, laneMove.to());
        g.move(mor, laneMove);
        assertEquals(114, lane.getSteps());
        assertEquals(20, track.getSteps());
    }

    @Test
    @DisplayName("Hard: with step 3 and UltraBoost 6 a piece in its lane walks 3, not 15")
    void laneIgnoresUltraBoost() {
        Game g = game(Difficulty.HARD, hard(3, 6));
        Piece lane = place(1, 182);
        g.roll(mor);
        Move move = moveOf(g, lane);
        assertEquals(Move.Kind.HOME_LANE, g.kindOf(move));
        assertEquals(185, move.to());
    }

    @Test
    @DisplayName("Hard: step 5 and UltraBoost 1 is 0 for the track, but a piece in its lane still walks 5")
    void laneMovesWhenTheRollIsZero() {
        Game g = game(Difficulty.HARD, hard(5, 1));
        Piece track = place(1, 30);
        Piece lane = place(2, 182);
        g.roll(mor);
        assertEquals(TurnOutcome.MUST_MOVE, g.getOutcome());
        assertFalse(canMove(g, track));
        assertEquals(187, moveOf(g, lane).to());
    }

    @Test
    @DisplayName("a piece on its last arrow is still on the track, and walking into the lane takes the whole roll (FR-17)")
    void crossingIntoTheLaneUsesTheWholeRoll() {
        Game g = game(Difficulty.MEDIUM, medium(2, 3));
        Piece onArrow = place(1, 109);
        Piece before = place(2, 107);
        g.roll(mor);
        Move fromArrow = moveOf(g, onArrow);
        assertEquals(Move.Kind.TRACK, g.kindOf(fromArrow));
        assertEquals(113, fromArrow.to(), "109 + 2 x (3 - 1), carrying on in the lane");
        assertEquals(111, moveOf(g, before).to());
    }

    @Test
    @DisplayName("Hard: a piece on its last arrow (181) walks the whole roll, 1 x (UltraBoost 6 - 1), to 186 in its lane (FR-17, FR-22)")
    void hardLastArrowUsesTheWholeRoll() {
        Game g = game(Difficulty.HARD, hard(1, 6));
        assertEquals(181, g.getBoard().stepsToArrow(PlayerColor.GREEN), "green's last arrow on Hard");
        Piece onArrow = place(1, 181);
        g.roll(mor);
        Move move = moveOf(g, onArrow);
        assertEquals(Move.Kind.TRACK, g.kindOf(move), "on the arrow the piece is still on the track");
        assertEquals(186, move.to(), "181 + 1 x (6 - 1), not 181 + 1");
        g.move(mor, move);
        assertEquals(186, onArrow.getSteps());
        assertTrue(g.getBoard().isInLane(PlayerColor.GREEN, 186));
    }

    @ParameterizedTest(name = "{0}: lane {1} -> {2}, track 0 -> {3}")
    @CsvSource({"EASY, 51, 53, 2", "MEDIUM, 110, 112, 4", "HARD, 182, 184, 10"})
    @DisplayName("on every level a lane piece walks the step die while a track piece walks the multiplied roll")
    void sameRuleOnEveryLevel(Difficulty level, int laneStart, int laneTo, int trackTo) {
        DiceStrategy dice = switch (level) {
            case EASY -> new StepOnlyDice(fixed(6, 2));
            case MEDIUM -> medium(2, 3);
            case HARD -> hard(2, 6);
        };
        Game g = game(level, dice);
        Piece lane = place(1, laneStart);
        Piece onTrack = place(2, 0);
        g.roll(mor);
        assertEquals(laneTo, moveOf(g, lane).to(), "lane: the step die only");
        assertEquals(Move.Kind.HOME_LANE, g.kindOf(moveOf(g, lane)));
        assertEquals(trackTo, moveOf(g, onTrack).to(), "track: step x (multiplier - 1), or just the step on Easy");
        assertEquals(Move.Kind.TRACK, g.kindOf(moveOf(g, onTrack)));
    }

    // ---------------- finishing (FR-23, FR-24) ----------------

    @Test
    @DisplayName("a lane piece reaches the finish with the exact step die, and stays there")
    void exactFinish() {
        Game g = game(Difficulty.MEDIUM, medium(3, 3));
        Piece lane = place(1, 112);
        place(2, 40);
        g.roll(mor);
        Move last = moveOf(g, lane);
        assertEquals(115, last.to(), "112 + 3, not 112 + 6");
        assertTrue(g.reachesFinish(last));
        g.move(mor, last);
        assertTrue(lane.isHome());
    }

    @Test
    @DisplayName("a lane piece can't walk past the finish; a move there is refused and nothing changes")
    void overshootIsRefused() {
        Game g = game(Difficulty.MEDIUM, medium(3, 1));
        Piece lane = place(1, 113);
        for (int n = 2; n <= Player.PIECES; n++) {
            mor.getPiece(n).reachHome();
        }
        g.roll(mor);
        assertTrue(g.getLegalMoves().isEmpty(), "113 + 3 is past the finish at 115");
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
        assertEquals(113, lane.getSteps());
        assertSame(noy, g.getCurrentPlayer());
    }

    @Test
    @DisplayName("a finished piece is never offered a move")
    void finishedPieceStays() {
        Game g = game(Difficulty.HARD, hard(1, 6));
        Piece done = mor.getPiece(1);
        done.reachHome();
        Piece lane = place(2, 182);
        g.roll(mor);
        assertFalse(canMove(g, done));
        assertTrue(canMove(g, lane));
        assertThrows(IllegalArgumentException.class, () -> g.move(mor, new Move(done, 187, 188)));
        assertTrue(done.isHome());
    }

    // ---------------- choosing (FR-15, FR-16) ----------------

    @Test
    @DisplayName("a move that isn't on the list is refused and changes nothing")
    void illegalChoicesChangeNothing() {
        Game g = game(Difficulty.MEDIUM, medium(4, 3));
        Piece lane = place(1, 110);
        Piece track = place(2, 20);
        g.roll(mor);
        List<Move> before = g.getLegalMoves();
        List<Move> illegal = List.of(
                new Move(lane, 110, 118),                    // the lane piece with the multiplied roll
                new Move(track, 20, 24),                     // the track piece with the step die only
                Move.leaveCastle(mor.getPiece(3)),           // castle exit without a 6
                new Move(noy.getPiece(1), -1, 0),            // someone else's piece
                new Move(lane, 111, 115));                   // the wrong starting square
        for (Move m : illegal) {
            assertThrows(IllegalArgumentException.class, () -> g.move(mor, m), m.toString());
            assertEquals(110, lane.getSteps());
            assertEquals(20, track.getSteps());
            assertTrue(mor.getPiece(3).isInCastle());
            assertEquals(before, g.getLegalMoves());
            assertEquals(TurnPhase.MOVE, g.getPhase());
            assertSame(mor, g.getCurrentPlayer());
        }
        assertThrows(IllegalStateException.class, () -> g.move(noy, before.get(0)), "the other player can't move");
    }

    @Test
    @DisplayName("one roll moves one piece: after moving, a second move on the same roll is refused")
    void oneRollOnePiece() {
        Game g = game(Difficulty.MEDIUM, medium(4, 3));
        Piece lane = place(1, 110);
        Piece track = place(2, 20);
        g.roll(mor);
        Move first = moveOf(g, track);
        Move second = moveOf(g, lane);
        g.move(mor, first);
        assertThrows(IllegalStateException.class, () -> g.move(mor, second));
        assertEquals(110, lane.getSteps(), "the steps can't be split between pieces");
        assertEquals(28, track.getSteps());
    }

    @Test
    @DisplayName("when one piece can't move, the others are still offered")
    void otherPiecesStayLegal() {
        Game g = game(Difficulty.MEDIUM, medium(3, 2));
        Piece nearlyHome = place(1, 114);
        Piece track = place(2, 30);
        g.roll(mor);
        assertFalse(canMove(g, nearlyHome), "114 + 3 is past the finish");
        assertEquals(33, moveOf(g, track).to());
        assertEquals(TurnOutcome.MUST_MOVE, g.getOutcome());

        Game g2 = game(Difficulty.MEDIUM, medium(5, 3));
        Piece farOnTrack = place(1, 106);
        Piece lane = place(2, 110);
        g2.roll(mor);
        assertFalse(canMove(g2, farOnTrack), "106 + 10 is past the finish");
        assertEquals(115, moveOf(g2, lane).to(), "but the lane piece walks its 5 into the finish");
    }

    // ---------------- sixes and zero rolls (FR-11, FR-13) ----------------

    @Test
    @DisplayName("the third 6 in a row on the step die still ends the turn, with a lane piece on the board too")
    void thirdSixStillEndsTheTurn() {
        Game g = game(Difficulty.MEDIUM, new BoostDice(fixed(6, 6, 6, 6), fixed(3, 2, 3, 2)));
        Piece lane = place(1, 110);
        g.roll(mor);
        g.move(mor, Move.leaveCastle(mor.getPiece(2)));
        g.roll(mor);
        g.move(mor, Move.leaveCastle(mor.getPiece(3)));
        g.roll(mor);
        assertEquals(TurnOutcome.THIRD_SIX, g.getOutcome());
        assertTrue(g.getLegalMoves().isEmpty());
        assertEquals(110, lane.getSteps());
        assertSame(noy, g.getCurrentPlayer());
    }

    @Test
    @DisplayName("a roll worth 0 steps moves nothing, offers no 0-step move, and changes no square")
    void zeroRollChangesNothing() {
        Game g = game(Difficulty.HARD, hard(3, 1));
        Piece track = place(1, 10);
        List<String> squaresBefore = g.getBoard().getTrack().stream().map(Square::toString).toList();
        g.roll(mor);
        assertEquals(0, g.getLastRoll().steps());
        assertTrue(g.getLegalMoves().isEmpty());
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
        assertEquals(10, track.getSteps());
        assertEquals(squaresBefore, g.getBoard().getTrack().stream().map(Square::toString).toList());
    }

    @Test
    @DisplayName("no move is ever offered that walks 0 squares")
    void neverAZeroStepWalk() {
        for (int ultra = 1; ultra <= 6; ultra++) {
            for (int step = 1; step <= 6; step++) {
                Game g = game(Difficulty.HARD, hard(step, ultra));
                place(1, 10);
                place(2, 183);
                g.roll(mor);
                assertTrue(g.getLegalMoves().stream().noneMatch(m -> !m.leavesCastle() && m.steps() == 0),
                        "step " + step + ", UltraBoost " + ultra);
            }
        }
    }

    // ---- kindOf (FR-16). These were one test, kindOfEdgeCases; each case is its own test now (T3.11, Samir).

    @Test
    @DisplayName("kindOf before start() is a clear refusal, not a NullPointerException from the missing board")
    void kindOfBeforeStartIsRefused() {
        Game notStarted = new Game(Difficulty.HARD, List.of(mor, noy));
        Piece piece = mor.getPiece(1);
        assertThrows(IllegalStateException.class, () -> notStarted.kindOf(Move.leaveCastle(piece)),
                "no roll yet, so no move to tell");
        assertThrows(IllegalStateException.class, () -> notStarted.kindOf(new Move(piece, 3, 5)),
                "a track move is refused the same way");
    }

    @Test
    @DisplayName("on Hard the last arrow (step 181) is on the track and step 182 is the first lane square")
    void laneStartsAfterTheLastArrow() {
        Board board = game(Difficulty.HARD, hard(1, 2)).getBoard();
        assertFalse(board.isInLane(PlayerColor.GREEN, 181), "the last arrow is on the track");
        assertTrue(board.isInLane(PlayerColor.GREEN, 182), "first lane square");
    }

    @ParameterizedTest(name = "a move from {0} to {1}")
    @CsvSource({"181, 190", "182, 200", "187, 188", "-1, 50"})
    @DisplayName("before the roll there are no legal moves, so a move of the player on turn isn't classified")
    void moveTheRollDoesntGiveIsRefused(int from, int to) {
        Game g = game(Difficulty.HARD, hard(1, 2));
        Piece piece = mor.getPiece(1);
        assertTrue(g.getLegalMoves().isEmpty(), "test setup: nothing rolled yet");
        assertThrows(IllegalArgumentException.class, () -> g.kindOf(new Move(piece, from, to)));
    }

    @Test
    @DisplayName("a move of a piece of the player who isn't on turn is refused")
    void otherPlayersMoveIsRefused() {
        Game g = game(Difficulty.HARD, hard(1, 2));
        assertThrows(IllegalArgumentException.class, () -> g.kindOf(Move.leaveCastle(noy.getPiece(1))));
    }

    @Test
    @DisplayName("kindOf(null) is refused")
    void nullMoveIsRefused() {
        Game g = game(Difficulty.HARD, hard(1, 2));
        assertThrows(IllegalArgumentException.class, () -> g.kindOf(null));
    }

    @Test
    @DisplayName("after a roll a move from the first lane square is HOME_LANE and one from the last arrow is TRACK")
    void legalMovesAreClassified() {
        Game g = game(Difficulty.HARD, hard(1, 2));
        Piece lane = place(2, 182);
        Piece track = place(3, 181);
        g.roll(mor);
        assertEquals(Move.Kind.HOME_LANE, g.kindOf(moveOf(g, lane)));
        assertEquals(Move.Kind.TRACK, g.kindOf(moveOf(g, track)), "from the last arrow is still the track");
    }

    @Test
    @DisplayName("after a roll a move of the right piece that the roll doesn't give is still refused")
    void wrongLengthOfTheRightPieceIsRefused() {
        Game g = game(Difficulty.HARD, hard(1, 2));
        Piece lane = place(2, 182);
        g.roll(mor);
        assertThrows(IllegalArgumentException.class, () -> g.kindOf(new Move(lane, 182, 200)));
    }
}
