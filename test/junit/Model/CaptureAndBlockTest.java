package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T2.5: eating pieces (FR-12, FR-18, FR-19), double blocks (FR-20), stopping before a block (FR-21) and moving back
 * (FR-26). Every game is on the board drawn from seed 1, and each test first checks the square kinds it relies on.
 * <p>
 * Easy, seed 1, counted in green's steps: 0 green start, 11 yellow's arrow, 13 yellow start, 14, 18 and 22
 * protected, the rest up to 23 plain. A square at green step s (13 or more) is yellow step s - 13.
 * Medium, seed 1, green steps: 12 protected, 20 question, 57 green's first arrow (then the inner ring), 68 surprise.
 */
@DisplayName("Capture, double block and moving back (FR-12, FR-14, FR-18 - FR-21, FR-26)")
class CaptureAndBlockTest {

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);
    private final Player safa = new Player("Safa", PlayerColor.BLUE);

    private Game game(Difficulty level, DiceStrategy dice) {
        Game g = new Game(level, List.of(mor, noy, safa), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(level, new Random(1)));
        g.setDice(dice);
        return g;
    }

    /** Easy with the step die showing these values in order. */
    private Game easy(int... steps) {
        return game(Difficulty.EASY, new StepOnlyDice(fixed(6, steps)));
    }

    /** Medium where every roll is {@code step} x (2 - 1) = {@code step} squares. */
    private Game medium(int step) {
        return game(Difficulty.MEDIUM, new BoostDice(fixed(6, step), fixed(3, 2)));
    }

    /** Puts a piece of {@code player} on the square at green's step {@code greenStep}. */
    private static Piece putOnGreenStep(Game g, Player player, int number, int greenStep) {
        Board board = g.getBoard();
        Square square = board.squareAt(PlayerColor.GREEN, greenStep);
        int steps = board.getRoute(player.getColor()).indexOf(square);
        assertTrue(steps >= 0, "green step " + greenStep + " isn't on " + player.getColor() + "'s way");
        return put(player, number, steps);
    }

    /** Puts a piece on its own step {@code steps}. */
    private static Piece put(Player player, int number, int steps) {
        Piece piece = player.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static void assertGreenSquare(Game g, int greenStep, SquareType type) {
        assertEquals(type, g.getBoard().squareAt(PlayerColor.GREEN, greenStep).getType(),
                "the seed 1 board should have this kind of square at green step " + greenStep);
    }

    private static Move moveOf(Game g, Piece piece) {
        return g.getLegalMoves().stream().filter(m -> m.piece() == piece).findFirst().orElseThrow();
    }

    private static boolean offered(Game g, Piece piece) {
        return g.getLegalMoves().stream().anyMatch(m -> m.piece() == piece);
    }

    // ---------------------------------------------------------------- capture

    @Nested
    @DisplayName("capture (FR-12, FR-18, FR-19)")
    class Capture {

        @Test
        @DisplayName("landing on a lone opponent piece on a plain square sends it back to its castle, with no extra turn")
        void captureOnAPlainSquare() {
            Game g = easy(3);
            assertGreenSquare(g, 5, SquareType.NORMAL);
            Piece mine = put(mor, 1, 2);
            Piece theirs = putOnGreenStep(g, noy, 1, 5);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(5, mine.getSteps());
            assertTrue(theirs.isInCastle());
            assertEquals(-1, theirs.getSteps());
            assertSame(theirs, g.getLastCaptured());
            assertEquals(TurnOutcome.MOVED, g.getOutcome(), "eating gives no extra turn (FR-12, answer 57)");
            assertSame(noy, g.getCurrentPlayer());
        }

        @Test
        @DisplayName("a 6 that eats still gives another roll, for the 6, not for the capture")
        void sixThatEatsRollsAgainOnce() {
            Game g = easy(6);
            Piece mine = put(mor, 1, 2);
            Piece theirs = putOnGreenStep(g, noy, 1, 8);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertTrue(theirs.isInCastle());
            assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
            assertSame(mor, g.getCurrentPlayer());
        }

        @Test
        @DisplayName("a question square isn't protected: the piece is eaten there (Medium)")
        void captureOnAQuestionSquare() {
            Game g = medium(3);
            assertGreenSquare(g, 20, SquareType.QUESTION);
            Piece mine = put(mor, 1, 17);
            Piece theirs = putOnGreenStep(g, noy, 1, 20);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertTrue(theirs.isInCastle(), "eaten first; the question comes after (answers 44, 59)");
            assertEquals(20, mine.getSteps());
        }

        @Test
        @DisplayName("another color's arrow is a plain square: a yellow piece on its own arrow is eaten there (answer 104)")
        void captureOnAnArrowSquare() {
            Game g = easy(3);
            assertGreenSquare(g, 11, SquareType.ARROW);
            Piece mine = put(mor, 1, 8);
            Piece theirs = putOnGreenStep(g, noy, 1, 11);
            assertEquals(g.getBoard().stepsToArrow(PlayerColor.YELLOW), theirs.getSteps());
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertTrue(theirs.isInCastle());
        }

        @ParameterizedTest(name = "green step {0}")
        @ValueSource(ints = {13, 14})
        @DisplayName("on start and protected squares nothing is eaten and both pieces share the square (FR-19)")
        void noCaptureOnProtectedSquares(int greenStep) {
            Game g = easy(3);
            assertTrue(g.getBoard().squareAt(PlayerColor.GREEN, greenStep).getType().isSafe());
            Piece mine = put(mor, 1, greenStep - 3);
            Piece theirs = putOnGreenStep(g, noy, 1, greenStep);
            int before = theirs.getSteps();
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(greenStep, mine.getSteps());
            assertTrue(theirs.isOnBoard());
            assertEquals(before, theirs.getSteps());
            assertNull(g.getLastCaptured());
            assertEquals(2, g.piecesOn(g.getBoard().squareAt(PlayerColor.GREEN, greenStep)).size());
        }

        @Test
        @DisplayName("a third color landing on a protected square with one piece each of two other colors eats nothing; all three stay (FR-19, FR-20)")
        void threeColoursOnAProtectedSquare() {
            Game g = easy(3);
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            Square square = g.getBoard().squareAt(PlayerColor.GREEN, 14);
            Piece mine = put(mor, 1, 11);
            Piece yellow = putOnGreenStep(g, noy, 1, 14);
            Piece blue = putOnGreenStep(g, safa, 1, 14);
            int yellowSteps = yellow.getSteps();
            int blueSteps = blue.getSteps();
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(14, mine.getSteps(), "two colors with one piece each are no block");
            assertNull(g.getLastCaptured());
            assertEquals(yellowSteps, yellow.getSteps());
            assertEquals(blueSteps, blue.getSteps());
            assertEquals(3, g.piecesOn(square).size());
            assertEquals(TurnOutcome.MOVED, g.getOutcome());
        }

        @Test
        @DisplayName("a surprise square is protected too (Medium, answer 54)")
        void noCaptureOnASurpriseSquare() {
            Game g = medium(3);
            assertGreenSquare(g, 68, SquareType.SURPRISE);
            Piece mine = put(mor, 1, 65);
            Piece theirs = putOnGreenStep(g, noy, 1, 68);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertTrue(theirs.isOnBoard());
            assertNull(g.getLastCaptured());
        }

        @Test
        @DisplayName("coming out of the castle next to a lone opponent piece on the start square eats nothing (answer 80)")
        void castleExitDoesNotEat() {
            Game g = easy(6);
            Piece theirs = putOnGreenStep(g, noy, 1, 0);
            g.roll(mor);
            g.move(mor, moveOf(g, mor.getPiece(1)));
            assertTrue(mor.getPiece(1).isOnBoard());
            assertTrue(theirs.isOnBoard());
            assertNull(g.getLastCaptured());
        }

        @Test
        @DisplayName("only the landing square counts: a piece passed on the way isn't eaten")
        void passingDoesNotEat() {
            Game g = easy(5);
            Piece mine = put(mor, 1, 2);
            Piece theirs = putOnGreenStep(g, noy, 1, 4);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(7, mine.getSteps());
            assertTrue(theirs.isOnBoard());
            assertNull(g.getLastCaptured());
        }

        @Test
        @DisplayName("eating one piece leaves every other piece where it was")
        void captureTouchesOnlyTheVictim() {
            Game g = easy(3);
            Piece mine = put(mor, 1, 2);
            Piece myOther = put(mor, 2, 9);
            Piece victim = putOnGreenStep(g, noy, 1, 5);
            Piece theirOther = putOnGreenStep(g, noy, 2, 6);
            Piece blue = putOnGreenStep(g, safa, 1, 7);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertTrue(victim.isInCastle());
            assertEquals(9, myOther.getSteps());
            assertEquals(g.getBoard().getRoute(PlayerColor.YELLOW).indexOf(g.getBoard().squareAt(PlayerColor.GREEN, 6)),
                    theirOther.getSteps());
            assertTrue(blue.isOnBoard());
            assertEquals(3, noy.countInCastle(), "only the one yellow piece went back");
            assertEquals(2, mor.countInCastle());
        }

        @Test
        @DisplayName("moving back onto a lone opponent piece eats it too (answers 30, 84)")
        void captureMovingBack() {
            Game g = easy();
            Piece mine = put(mor, 1, 10);
            Piece theirs = putOnGreenStep(g, noy, 1, 7);
            Move back = g.moveBackward(mine, 3);
            assertEquals(new Move(mine, 10, 7), back);
            assertTrue(theirs.isInCastle());
            assertSame(theirs, g.getLastCaptured());
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("every color eats on every level")
        void everyColorEatsOnEveryLevel(Difficulty level) {
            for (PlayerColor color : PlayerColor.values()) {
                PlayerColor next = PlayerColor.values()[(color.ordinal() + 1) % 4];
                Player mover = new Player("A", color);
                Player victim = new Player("B", next);
                Game g = new Game(level, List.of(mover, victim), Clock.systemUTC(), new Random(1));
                g.start(BoardFactory.create(level, new Random(1)));
                g.setDice(switch (level) {
                    case EASY -> new StepOnlyDice(fixed(6, 3));
                    case MEDIUM -> new BoostDice(fixed(6, 3), fixed(3, 2));
                    case HARD -> new UltraBoostDice(fixed(6, 3), fixed(6, 2));
                });
                Board board = g.getBoard();
                int target = 3;
                while (!board.squareAt(color, target).isNormal()
                        || !board.getRoute(next).contains(board.squareAt(color, target))
                        || !board.squareAt(color, target - 1).isNormal() || !board.squareAt(color, target - 2).isNormal()) {
                    target++;
                }
                Piece mine = put(mover, 1, target - 3);
                Piece theirs = put(victim, 1, board.getRoute(next).indexOf(board.squareAt(color, target)));
                g.roll(mover);
                g.move(mover, moveOf(g, mine));
                assertTrue(theirs.isInCastle(), level + " " + color + " eats " + next + " at step " + target);
            }
        }
    }

    // ---------------------------------------------------------------- double block

    @Nested
    @DisplayName("double block (FR-20)")
    class DoubleBlock {

        @Test
        @DisplayName("two pieces of one player block: an opponent can neither land on the square nor pass it")
        void blockStopsOpponents() {
            Game g = easy(4);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            Piece lands = put(mor, 1, 2);
            Piece passes = put(mor, 2, 5);
            g.roll(mor);
            assertTrue(g.getLegalMoves().stream().noneMatch(m -> m.to() == 6), "no move lands on the block");
            assertTrue(g.getLegalMoves().stream().noneMatch(m -> m.from() < 6 && m.to() > 6), "no move passes it");
            assertEquals(new Move(lands, 2, 5), moveOf(g, lands), "stop before it, as nothing can make the whole move");
            assertFalse(offered(g, passes), "the piece right before the block can't move at all");
        }

        @Test
        @DisplayName("a player's own block doesn't stop its own pieces: they pass it and land on it (answers 19, 90)")
        void ownBlockIsOpen() {
            Game g = easy(4, 6);
            put(mor, 1, 6);
            put(mor, 2, 6);
            Piece walker = put(mor, 3, 2);
            g.roll(mor);
            assertEquals(new Move(walker, 2, 6), moveOf(g, walker));
            g.move(mor, moveOf(g, walker));
            assertEquals(3, g.piecesOn(g.getBoard().squareAt(PlayerColor.GREEN, 6)).size(), "three own pieces on one square (answer 35)");

            Game h = easy(6);
            put(mor, 1, 6);
            put(mor, 2, 6);
            Piece passer = put(mor, 3, 2);
            h.roll(mor);
            assertEquals(new Move(passer, 2, 8), moveOf(h, passer));
        }

        @ParameterizedTest(name = "{0} pieces")
        @ValueSource(ints = {2, 3, 4})
        @DisplayName("two, three or four pieces of one player all block; one piece alone doesn't")
        void blockOfAnySize(int pieces) {
            Game g = easy(5);
            for (int n = 1; n <= pieces; n++) {
                putOnGreenStep(g, noy, n, 6);
            }
            Piece mine = put(mor, 1, 2);
            g.roll(mor);
            assertEquals(5, moveOf(g, mine).to());

            Game alone = easy(5);
            putOnGreenStep(alone, noy, 1, 6);
            Piece other = put(mor, 1, 2);
            alone.roll(mor);
            assertEquals(7, moveOf(alone, other).to());
        }

        @Test
        @DisplayName("pieces of two different players on one square are no block")
        void twoColorsAreNoBlock() {
            Game g = easy(6);
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            putOnGreenStep(g, noy, 1, 14);
            putOnGreenStep(g, safa, 1, 14);
            Piece mine = put(mor, 1, 10);
            g.roll(mor);
            assertEquals(16, moveOf(g, mine).to());
        }

        @Test
        @DisplayName("a block can stand on a protected square too, and still blocks")
        void blockOnAProtectedSquare() {
            Game g = easy(5);
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            putOnGreenStep(g, noy, 1, 14);
            putOnGreenStep(g, noy, 2, 14);
            Piece mine = put(mor, 1, 11);
            g.roll(mor);
            assertEquals(13, moveOf(g, mine).to());
        }

        @Test
        @DisplayName("the block is gone once a piece leaves and fewer than two are left")
        void blockDissolves() {
            Game g = easy(3, 1, 4, 4);
            Piece mine = put(mor, 1, 2);
            Piece first = putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            g.roll(mor);
            assertEquals(5, moveOf(g, mine).to(), "blocked: stops before it");
            g.move(mor, moveOf(g, mine));
            g.roll(noy);
            g.move(noy, moveOf(g, first));
            g.roll(safa);
            assertSame(mor, g.getCurrentPlayer());
            g.roll(mor);
            assertEquals(new Move(mine, 5, 9), moveOf(g, mine), "one yellow piece left, so green passes it");
        }

        @Test
        @DisplayName("an opponent's block on the start square keeps the castle shut; a lone piece doesn't (answers 40, 80)")
        void blockedCastleExit() {
            Game g = easy(6);
            putOnGreenStep(g, noy, 1, 0);
            putOnGreenStep(g, noy, 2, 0);
            g.roll(mor);
            assertTrue(g.getLegalMoves().isEmpty());
            assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome(), "a 6 with no move still rolls again (FR-11)");
            assertEquals(4, mor.countInCastle());

            Game open = easy(6);
            putOnGreenStep(open, noy, 1, 0);
            open.roll(mor);
            assertEquals(4, open.getLegalMoves().size());
        }

        @Test
        @DisplayName("an own block on the start square doesn't stop a third piece coming out (answer 34)")
        void ownBlockOnStartLetsMoreOut() {
            Game g = easy(6);
            put(mor, 1, 0);
            put(mor, 2, 0);
            g.roll(mor);
            assertTrue(g.getLegalMoves().stream().filter(Move::leavesCastle).count() == 2);
        }

        @Test
        @DisplayName("a piece already on a protected square when a block forms there can still leave (answer 83)")
        void earlierPieceLeavesTheBlock() {
            Game g = easy(1, 1, 2, 3);
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            Square star = g.getBoard().squareAt(PlayerColor.GREEN, 14);
            Piece mine = put(mor, 1, 14);
            Piece elsewhere = put(mor, 2, 30);
            putOnGreenStep(g, noy, 1, 14);
            Piece second = putOnGreenStep(g, noy, 2, 13);
            g.roll(mor);
            g.move(mor, moveOf(g, elsewhere));
            g.roll(noy);
            g.move(noy, moveOf(g, second));
            assertTrue(g.isBlockedFor(PlayerColor.GREEN, star), "yellow closed a block on the square green stands on");
            assertTrue(mine.isOnBoard());
            g.roll(safa);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(17, mine.getSteps(), "green walks out of it on its turn");
        }

        @Test
        @DisplayName("a piece standing inside an opponent's block walks out of it")
        void pieceInsideABlockWalksOut() {
            Game g = easy(3);
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            Piece mine = put(mor, 1, 14);
            putOnGreenStep(g, noy, 1, 14);
            putOnGreenStep(g, noy, 2, 14);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(17, mine.getSteps());
        }

        @Test
        @DisplayName("FR-14: with the block as the only movable pieces, the player has to break it (answers 61, 85)")
        void mustBreakOwnBlock() {
            Game g = easy(3);
            Piece a = put(mor, 1, 6);
            Piece b = put(mor, 2, 6);
            g.roll(mor);
            assertEquals(TurnOutcome.MUST_MOVE, g.getOutcome());
            assertEquals(2, g.getLegalMoves().size());
            g.move(mor, moveOf(g, a));
            assertFalse(g.isBlockedFor(PlayerColor.YELLOW, g.getBoard().squareAt(PlayerColor.GREEN, 6)));
            assertEquals(6, b.getSteps());
        }
    }

    // ---------------------------------------------------------------- stopping before a block

    @Nested
    @DisplayName("stopping before a block (FR-21)")
    class StopBeforeBlock {

        @Test
        @DisplayName("a piece that can make the whole move comes first: the blocked piece isn't offered a short stop")
        void wholeMoveComesFirst() {
            Game g = easy(4);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            Piece blocked = put(mor, 1, 3);
            Piece free = put(mor, 2, 15);
            g.roll(mor);
            assertEquals(List.of(new Move(free, 15, 19)), g.getLegalMoves());
            assertFalse(offered(g, blocked));
        }

        @Test
        @DisplayName("a castle exit is a whole move too, so on a 6 it comes before stopping short")
        void castleExitComesFirst() {
            Game g = easy(6);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            Piece blocked = put(mor, 1, 3);
            g.roll(mor);
            assertEquals(3, g.getLegalMoves().size());
            assertTrue(g.getLegalMoves().stream().allMatch(Move::leavesCastle));
            assertFalse(offered(g, blocked));
        }

        @Test
        @DisplayName("with no whole move, the blocked piece stops on the square right before the block, then the turn goes on")
        void stopsRightBeforeTheBlock() {
            Game g = easy(5);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            Piece mine = put(mor, 1, 2);
            g.roll(mor);
            Move stop = moveOf(g, mine);
            assertEquals(new Move(mine, 2, 5), stop);
            assertEquals(Move.Kind.TRACK, g.kindOf(stop));
            assertThrows(IllegalArgumentException.class, () -> g.move(mor, new Move(mine, 2, 7)), "the whole move isn't allowed");
            assertThrows(IllegalArgumentException.class, () -> g.move(mor, new Move(mine, 2, 6)), "nor landing on the block");
            assertEquals(2, mine.getSteps(), "a refused move changes nothing (FR-16)");
            assertSame(mor, g.getCurrentPlayer());
            g.move(mor, stop);
            assertEquals(5, mine.getSteps());
            assertEquals(TurnOutcome.MOVED, g.getOutcome());
            assertSame(noy, g.getCurrentPlayer());
        }

        @Test
        @DisplayName("with a 6 the piece stops before the block and the player still rolls again")
        void stopWithASix() {
            Game g = easy(6);
            mor.getPieces().forEach(p -> put(mor, p.getNumber(), 24 + p.getNumber()));
            putOnGreenStep(g, noy, 1, 30);
            putOnGreenStep(g, noy, 2, 30);
            g.roll(mor);
            assertEquals(4, g.getLegalMoves().size());
            assertTrue(g.getLegalMoves().stream().allMatch(m -> m.to() == 29), g.getLegalMoves().toString());
            g.move(mor, moveOf(g, mor.getPiece(4)));
            assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        }

        @Test
        @DisplayName("with two blocks on the way the piece stops before the first one")
        void twoBlocks() {
            Game g = easy(6);
            putOnGreenStep(g, noy, 1, 5);
            putOnGreenStep(g, noy, 2, 5);
            putOnGreenStep(g, safa, 1, 7);
            putOnGreenStep(g, safa, 2, 7);
            Piece mine = put(mor, 1, 2);
            mor.getPieces().stream().skip(1).forEach(p -> put(mor, p.getNumber(), 2));
            g.roll(mor);
            assertTrue(g.getLegalMoves().stream().allMatch(m -> m.to() == 4));
            assertEquals(4, moveOf(g, mine).to());
        }

        @Test
        @DisplayName("a block right in front of the piece leaves it no move, and the turn passes (FR-13, answer 69)")
        void blockRightInFront() {
            Game g = easy(4);
            putOnGreenStep(g, noy, 1, 3);
            putOnGreenStep(g, noy, 2, 3);
            put(mor, 1, 2);
            g.roll(mor);
            assertTrue(g.getLegalMoves().isEmpty());
            assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
            assertSame(noy, g.getCurrentPlayer());
            assertEquals(PlayerColor.YELLOW, g.getBlockInTheWay(mor).getColor(), "whose block it was");
        }

        @Test
        @DisplayName("a roll with no move and no block in the way blames nobody")
        void nobodyInTheWay() {
            Game g = easy(4);
            putOnGreenStep(g, noy, 1, 3);
            putOnGreenStep(g, noy, 2, 3);
            g.roll(mor); // every piece is in the castle, and a 4 brings none out
            assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
            assertNull(g.getBlockInTheWay(mor));
        }

        @Test
        @DisplayName("every blocked piece that can get closer is offered its own short stop")
        void severalBlockedPieces() {
            Game g = easy(6);
            mor.getPieces().forEach(p -> put(mor, p.getNumber(), 2));
            put(mor, 4, 15);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            putOnGreenStep(g, safa, 1, 19);
            putOnGreenStep(g, safa, 2, 19);
            g.roll(mor);
            assertEquals(4, g.getLegalMoves().size());
            assertEquals(18, moveOf(g, mor.getPiece(4)).to());
            assertEquals(5, moveOf(g, mor.getPiece(1)).to());
        }

        @Test
        @DisplayName("the short stop is a normal landing: a lone opponent piece there is eaten")
        void shortStopEats() {
            Game g = easy(5);
            putOnGreenStep(g, noy, 1, 6);
            putOnGreenStep(g, noy, 2, 6);
            Piece blue = putOnGreenStep(g, safa, 1, 5);
            Piece mine = put(mor, 1, 2);
            g.roll(mor);
            g.move(mor, moveOf(g, mine));
            assertEquals(5, mine.getSteps());
            assertTrue(blue.isInCastle());
        }

        @Test
        @DisplayName("a roll worth 0 steps walks no piece, block or not; only the castle exit is left (Hard, multiplier 1)")
        void zeroStepsWithABlock() {
            Game g = game(Difficulty.HARD, new UltraBoostDice(fixed(6, 6), fixed(6, 1)));
            putOnGreenStep(g, noy, 1, 5);
            putOnGreenStep(g, noy, 2, 5);
            Piece mine = put(mor, 1, 2);
            g.roll(mor);
            assertFalse(offered(g, mine));
            assertTrue(g.getLegalMoves().stream().allMatch(Move::leavesCastle));
        }

        @Test
        @DisplayName("a roll that would also go past the finish isn't cut short by a block on the way (FR-23)")
        void overshootIsNoShortStop() {
            Game g = game(Difficulty.MEDIUM, new BoostDice(fixed(6, 6), fixed(3, 3)));
            int arrow = g.getBoard().stepsToArrow(PlayerColor.GREEN);
            Piece mine = put(mor, 1, arrow - 4);
            mor.getPieces().stream().skip(1).forEach(p -> put(mor, p.getNumber(), arrow - 4));
            putOnGreenStep(g, noy, 1, arrow - 2);
            putOnGreenStep(g, noy, 2, arrow - 2);
            g.roll(mor);
            assertEquals(12, g.getLastRoll().steps());
            assertTrue(arrow - 4 + 12 > g.getBoard().stepsToFinish(PlayerColor.GREEN));
            assertFalse(offered(g, mine));
            assertTrue(g.getLegalMoves().isEmpty());
            assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        }
    }

    // ---------------------------------------------------------------- random games

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("random games on every level: no move passes or lands on a block, short stops only when no whole move, "
            + "no plain square holds two colors, moving back never passes the start")
    void randomGamesKeepTheRules(Difficulty level) {
        int shortStops = 0;
        int captures = 0;
        for (int seed = 0; seed < 8; seed++) {
            List<Player> ps = List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.YELLOW),
                    new Player("C", PlayerColor.BLUE), new Player("D", PlayerColor.RED));
            Game g = new Game(level, ps, Clock.systemUTC(), new Random(seed));
            g.start(BoardFactory.create(level, new Random(seed)));
            Random pick = new Random(seed + 1000);
            Board board = g.getBoard();
            for (int i = 0; i < 1500 && !g.isOver(); i++) {
                Player p = g.getCurrentPlayer();
                g.roll(p);
                if (g.getPhase() != TurnPhase.MOVE) {
                    continue;
                }
                List<Move> legal = g.getLegalMoves();
                boolean anyWhole = legal.stream().anyMatch(m -> m.leavesCastle() || m.to() - m.from() == expected(g, m));
                Move m = legal.get(pick.nextInt(legal.size()));
                if (m.leavesCastle()) {
                    assertFalse(blockedByOracle(g, p.getColor(), board.getStartSquare(p.getColor())));
                } else {
                    for (int s = m.from() + 1; s <= m.to(); s++) {
                        Square sq = board.squareAt(p.getColor(), s);
                        assertFalse(sq != null && blockedByOracle(g, p.getColor(), sq), "move " + m + " crosses a block");
                    }
                    if (m.to() - m.from() != expected(g, m)) {
                        shortStops++;
                        assertFalse(anyWhole, "stopped short though a whole move was there");
                        Square next = board.squareAt(p.getColor(), m.to() + 1);
                        assertTrue(next != null && blockedByOracle(g, p.getColor(), next), "a short stop is right before a block");
                    }
                }
                g.move(p, m);
                if (g.getLastCaptured() != null) {
                    captures++;
                }
                if (pick.nextInt(10) == 0 && m.piece().isOnBoard() && !board.isInLane(p.getColor(), m.piece().getSteps())) {
                    int before = m.piece().getSteps();
                    Move back = g.moveBackward(m.piece(), 1 + pick.nextInt(3));
                    int after = m.piece().getSteps();
                    assertTrue(after >= 0 && after <= before && m.piece().isOnBoard());
                    assertTrue(back == null ? after == before : back.to() == after);
                }
                for (Player q : ps) {
                    for (Piece piece : q.getPieces()) {
                        Square sq = piece.isOnBoard() ? board.squareAt(q.getColor(), piece.getSteps()) : null;
                        if (sq != null && !sq.getType().isSafe()) {
                            assertTrue(g.piecesOn(sq).stream().allMatch(o -> o.getColor() == q.getColor()),
                                    "two colors on plain square " + sq);
                        }
                    }
                }
            }
        }
        assertTrue(captures > 0, "the games had captures");
    }

    /** How far the rolled dice take this piece with no block in the way (FR-09, FR-22). */
    private static int expected(Game g, Move m) {
        DiceRoll roll = g.getLastRoll();
        return g.getBoard().isInLane(m.piece().getColor(), m.from()) ? roll.step() : roll.steps();
    }

    /** A block worked out here, apart from the game: two or more pieces of one other color on the square. */
    private static boolean blockedByOracle(Game g, PlayerColor mover, Square square) {
        for (Player q : g.getPlayers()) {
            if (q.getColor() == mover) {
                continue;
            }
            long on = q.getPieces().stream()
                    .filter(pc -> pc.isOnBoard() && g.getBoard().squareAt(q.getColor(), pc.getSteps()) == square).count();
            if (on >= 2) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- moving back

    @Test
    @DisplayName("piecesOn: a null square has nobody on it, lane pieces are on no track square, real squares still work")
    void piecesOnNullAndLanes() {
        Game g = easy();
        Board board = g.getBoard();
        int arrow = board.stepsToArrow(PlayerColor.GREEN);
        Piece first = put(mor, 1, arrow + 1);
        Piece last = put(mor, 2, board.lastLaneStep(PlayerColor.GREEN));
        Piece onTrack = put(mor, 3, 5);
        Piece theirs = putOnGreenStep(g, noy, 1, 5);
        assertTrue(g.piecesOn(null).isEmpty());
        assertEquals(List.of(onTrack, theirs), g.piecesOn(board.squareAt(PlayerColor.GREEN, 5)));
        for (Square sq : board.getTrack()) {
            List<Piece> on = g.piecesOn(sq);
            assertFalse(on.contains(first) || on.contains(last), "a lane piece shows up on " + sq);
        }
    }

    @Nested
    @DisplayName("moving back (FR-26)")
    class MovingBack {

        @Test
        @DisplayName("a piece goes back the given number of squares; the turn isn't touched")
        void goesBack() {
            Game g = easy(3);
            Piece mine = put(mor, 1, 10);
            Move back = g.moveBackward(mine, 3);
            assertEquals(new Move(mine, 10, 7), back);
            assertEquals(-3, back.steps());
            assertEquals(7, mine.getSteps());
            assertSame(mor, g.getCurrentPlayer());
            assertEquals(TurnPhase.ROLL, g.getPhase());
            assertNull(g.getLastCaptured());
        }

        @Test
        @DisplayName("it never goes past its start square: it stops there and stays out of the castle (answers 26, 50, 66)")
        void clampsAtTheStartSquare() {
            Game g = easy();
            Piece mine = put(mor, 1, 2);
            assertEquals(new Move(mine, 2, 0), g.moveBackward(mine, 3));
            assertTrue(mine.isOnBoard());
            assertEquals(0, mine.getSteps());
            assertNull(g.moveBackward(mine, 3), "already on the start square: no move, so nothing is set off (FR-25)");
            assertTrue(mine.isOnBoard());
            assertEquals(0, mine.getSteps());
            assertNull(g.moveBackward(put(mor, 2, 9), 0), "0 steps is no move");
        }

        @Test
        @DisplayName("an opponent's block stops it on the square before the block; right behind one it can't move")
        void stoppedByABlock() {
            Game g = easy();
            putOnGreenStep(g, noy, 1, 7);
            putOnGreenStep(g, noy, 2, 7);
            Piece mine = put(mor, 1, 10);
            assertEquals(new Move(mine, 10, 8), g.moveBackward(mine, 5));
            assertNull(g.moveBackward(mine, 2));
            assertEquals(8, mine.getSteps());
        }

        @Test
        @DisplayName("moving back across an opponent's block stops on the square after it; nothing behind the block is reached (FR-20, answer 46)")
        void backwardsStopsAtABlock() {
            Game g = easy();
            Piece block1 = putOnGreenStep(g, noy, 1, 7);
            Piece block2 = putOnGreenStep(g, noy, 2, 7);
            Piece beyond = putOnGreenStep(g, safa, 1, 5);
            int blockSteps = block1.getSteps();
            int beyondSteps = beyond.getSteps();
            Piece mine = put(mor, 1, 12);
            assertEquals(new Move(mine, 12, 8), g.moveBackward(mine, 7), "would be 5, behind the block at 7");
            assertEquals(8, mine.getSteps());
            assertNull(g.getLastCaptured(), "the lone blue piece at 5 is never reached");
            assertEquals(beyondSteps, beyond.getSteps());
            assertEquals(blockSteps, block1.getSteps());
            assertEquals(blockSteps, block2.getSteps());
        }

        @Test
        @DisplayName("a block on the start square stops it one square after the start; an own block doesn't stop it")
        void blockOnTheStartSquare() {
            Game g = easy();
            putOnGreenStep(g, noy, 1, 0);
            putOnGreenStep(g, noy, 2, 0);
            Piece mine = put(mor, 1, 3);
            assertEquals(1, g.moveBackward(mine, 6).to());

            Game own = easy();
            put(mor, 1, 4);
            put(mor, 2, 4);
            Piece back = put(mor, 3, 6);
            assertEquals(1, own.moveBackward(back, 5).to());
        }

        @Test
        @DisplayName("on a protected square nothing is eaten moving back")
        void noCaptureBackOnAProtectedSquare() {
            Game g = easy();
            assertGreenSquare(g, 14, SquareType.PROTECTED);
            Piece theirs = putOnGreenStep(g, noy, 1, 14);
            Piece mine = put(mor, 1, 16);
            g.moveBackward(mine, 2);
            assertTrue(theirs.isOnBoard());
            assertNull(g.getLastCaptured());
        }

        @Test
        @DisplayName("on Medium a piece just inside the inner ring goes back out to the outer ring it came from")
        void backAcrossARing() {
            Game g = medium(3);
            assertGreenSquare(g, 57, SquareType.ARROW);
            Piece mine = put(mor, 1, 59);
            assertEquals(0, g.getBoard().squareAt(PlayerColor.GREEN, 59).getRing());
            g.moveBackward(mine, 3);
            assertEquals(56, mine.getSteps());
            assertEquals(1, g.getBoard().squareAt(PlayerColor.GREEN, 56).getRing());
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("every color on every level: back by steps, and clamped on its own start square")
        void everyColorEveryLevel(Difficulty level) {
            for (PlayerColor color : PlayerColor.values()) {
                Player p = new Player("A", color);
                Game g = new Game(level, List.of(p, new Player("B", PlayerColor.values()[(color.ordinal() + 2) % 4])),
                        Clock.systemUTC(), new Random(1));
                g.start(BoardFactory.create(level, new Random(1)));
                Piece a = put(p, 1, 10);
                Piece b = put(p, 2, 2);
                assertEquals(6, g.moveBackward(a, 4).to(), level + " " + color);
                assertEquals(0, g.moveBackward(b, 5).to(), level + " " + color);
                assertSame(g.getBoard().getStartSquare(color), g.getBoard().squareAt(color, b.getSteps()));
                assertTrue(b.isOnBoard());
            }
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("a piece in its home lane is never sent back, first or last lane square, every color (answers 42, 60)")
        void neverOutOfTheHomeLane(Difficulty level) {
            int capturesChecked = 0;
            for (PlayerColor color : PlayerColor.values()) {
                List<PlayerColor> order = new java.util.ArrayList<>(List.of(PlayerColor.values()));
                java.util.Collections.rotate(order, -order.indexOf(color));
                List<Player> ps = order.stream().map(c -> new Player(c.name(), c)).toList();
                Game g = new Game(level, ps, Clock.systemUTC(), new Random(1));
                g.start(BoardFactory.create(level, new Random(1)));
                Board board = g.getBoard();
                int arrow = board.stepsToArrow(color);
                Player me = ps.get(0);

                // a lone opponent on the plain track square two steps back from the first lane square
                Square behind = board.squareAt(color, arrow - 1);
                Piece victim = null;
                for (Player other : ps.subList(1, ps.size())) {
                    if (!behind.getType().isSafe() && board.getRoute(other.getColor()).contains(behind)) {
                        victim = put(other, 1, board.getRoute(other.getColor()).indexOf(behind));
                        break;
                    }
                }

                for (int laneStep : new int[] {arrow + 1, board.lastLaneStep(color)}) {
                    Piece mine = put(me, 1, laneStep);
                    assertTrue(board.isInLane(color, laneStep));
                    assertThrows(IllegalStateException.class, () -> g.moveBackward(mine, 2), level + " " + color);
                    assertEquals(laneStep, mine.getSteps(), "it stays where it is");
                    assertTrue(mine.isOnBoard());
                    assertNull(g.getLastCaptured(), "nothing is eaten");
                    if (victim != null) {
                        assertTrue(victim.isOnBoard(), "the piece on the track behind stays");
                        capturesChecked++;
                    }
                }

                // the arrow itself is still a track square: a piece on it does go back
                Piece onArrow = put(me, 2, arrow);
                assertEquals(new Move(onArrow, arrow, arrow - 2), g.moveBackward(onArrow, 2), level + " " + color);
            }
            assertTrue(capturesChecked > 0, "a lone opponent stood behind the lane in at least one case");
        }

        @Test
        @DisplayName("not while a roll's moves are waiting: the offered moves would be stale; after the move it works")
        void notBetweenRollAndMove() {
            Game g = easy(2, 1);
            Piece mine = put(mor, 1, 10);
            g.roll(mor);
            Move offered = moveOf(g, mine);
            assertThrows(IllegalStateException.class, () -> g.moveBackward(mine, 3));
            assertEquals(10, mine.getSteps(), "refused, so nothing changed");
            assertEquals(List.of(offered), g.getLegalMoves());
            g.move(mor, offered);
            assertEquals(12, mine.getSteps());
            assertEquals(new Move(mine, 12, 9), g.moveBackward(mine, 3), "after the move, with the turn passed on");

            g.roll(noy); // a 1 with every piece in the castle: no move, the turn passes, no moves waiting
            assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
            assertEquals(TurnPhase.ROLL, g.getPhase());
            assertTrue(g.getLegalMoves().isEmpty());
            assertEquals(new Move(mine, 9, 8), g.moveBackward(mine, 1));
        }

        @Test
        @DisplayName("bad calls are refused and change nothing")
        void badCalls() {
            Game g = easy();
            Piece inCastle = mor.getPiece(1);
            assertThrows(IllegalStateException.class, () -> g.moveBackward(inCastle, 2));
            Piece mine = put(mor, 2, 5);
            assertThrows(IllegalArgumentException.class, () -> g.moveBackward(mine, -1));
            Piece stranger = new Player("X", PlayerColor.RED).getPiece(1);
            stranger.enterBoard();
            assertThrows(IllegalArgumentException.class, () -> g.moveBackward(stranger, 1));
            assertEquals(5, mine.getSteps());
            assertTrue(inCastle.isInCastle());
            Game notStarted = new Game(Difficulty.EASY, List.of(mor, noy));
            assertThrows(IllegalStateException.class, () -> notStarted.moveBackward(mine, 1));
        }
    

        @Test
        @DisplayName("after GAME_OVER moving a piece back is refused and nothing changes (FR-26, FR-39)")
        void backwardsAfterGameOver() {
            Game g = new Game(Difficulty.EASY, List.of(mor, noy), Clock.systemUTC(), new Random(1));
            g.start(BoardFactory.create(Difficulty.EASY, new Random(1)));
            g.setDice(new StepOnlyDice(fixed(6, 1)));
            int finish = g.getBoard().stepsToFinish(PlayerColor.GREEN);
            for (int n = 1; n < Player.PIECES; n++) {
                mor.getPiece(n).reachHome();
            }
            Piece last = put(mor, Player.PIECES, finish - 1);
            Piece theirs = put(noy, 1, 10);
            g.roll(mor);
            g.move(mor, moveOf(g, last));
            assertEquals(TurnOutcome.GAME_OVER, g.getOutcome());
            assertTrue(g.isOver());
            List<Player> standings = List.copyOf(g.getStandings());
            assertEquals(List.of(mor, noy), standings);

            // refused like roll, move and answer once the game is over
            assertThrows(IllegalStateException.class, () -> g.moveBackward(theirs, 3));
            assertEquals(10, theirs.getSteps(), "the losing player's piece stays where it was");
            assertTrue(g.isOver());
            assertEquals(TurnOutcome.GAME_OVER, g.getOutcome());
            assertEquals(standings, g.getStandings());
            assertThrows(IllegalStateException.class, () -> g.moveBackward(last, 1), "a piece at home can't go back");
        }
    }
}
