package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;
import static Model.TestKit.throwsIllegalState;

import java.util.List;

/** FR-10 to FR-14: leaving the castle, extra roll on 6, third 6, passing and not skipping a move. */
public final class CastleAndSixesTest {

    private CastleAndSixesTest() {
    }

    public static void run() {
        section("leaving the castle (FR-10)");
        noSixKeepsPiecesInCastle();
        sixOffersEveryCastlePiece();
        leavingPutsPieceOnStartSquare();
        everyPieceCanLeave();

        section("rolling a 6 (FR-11, FR-12)");
        sixAfterMoveGivesAnotherRoll();
        sixWithoutMoveGivesAnotherRoll();
        thirdSixIsCancelled();
        thirdSixAlsoCountsSixesWithoutMoves();
        sixCountStartsOverEachTurn();
        nonSixEndsTheTurn();

        section("passing and not skipping (FR-13, FR-14)");
        noMovePassesStraightAway();
        legalMoveCannotBeSkipped();
        invalidMovesAreRefused();
        passingSkipsFinishedPlayers();
        restartClearsSixCount();
    }

    private static void noSixKeepsPiecesInCastle() {
        Game g = started(2, 1, 2, 3, 4, 5);
        Player first = g.getPlayers().get(0);
        boolean stayed = true;
        for (int i = 0; i < 5; i++) {
            g.roll(g.getCurrentPlayer());
            if (!g.getLegalMoves().isEmpty() || g.getOutcome() != TurnOutcome.NO_MOVE) {
                stayed = false;
            }
        }
        check(stayed, "rolls 1 to 5 never take a piece out of the castle");
        check(first.countInCastle() == 4, "all pieces still in the castle");
    }

    private static void sixOffersEveryCastlePiece() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        List<Move> moves = g.getLegalMoves();
        check(g.getOutcome() == TurnOutcome.MUST_MOVE && g.getPhase() == TurnPhase.MOVE, "a 6 with pieces in the castle means a move");
        check(moves.size() == 4 && moves.stream().allMatch(Move::leavesCastle), "each of the 4 castle pieces can leave");
        check(moves.stream().allMatch(m -> m.piece().getColor() == first.getColor()), "only the roller's pieces are offered");
    }

    private static void leavingPutsPieceOnStartSquare() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        Piece piece = first.getPiece(3);
        g.move(first, Move.leaveCastle(piece));
        Square on = g.getBoard().squareAt(piece.getColor(), piece.getSteps());
        check(piece.isOnBoard() && piece.getSteps() == 0, "the piece is on the board at step 0");
        check(on == g.getBoard().getStartSquare(first.getColor()), "it stands on its own start square");
        check(first.countInCastle() == 3, "three pieces are left in the castle");
    }

    private static void everyPieceCanLeave() {
        Game g = started(2, 6, 6, 6, 3, 6, 6);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        g.roll(g.getCurrentPlayer());
        g.roll(first);
        leave(g, first);
        g.roll(first);
        check(castleMoves(g) == 1, "with one piece left in the castle only that piece can come out");
        leave(g, first);
        check(first.countInCastle() == 0, "all four pieces can leave the castle");
    }

    private static void sixAfterMoveGivesAnotherRoll() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        leave(g, first);
        check(g.getOutcome() == TurnOutcome.ROLL_AGAIN, "after moving on a 6 the player rolls again");
        check(g.getCurrentPlayer() == first && g.canRoll(first), "same player, waiting for the next roll");
        check(g.getLegalMoves().isEmpty(), "no move is pending");
    }

    private static void sixWithoutMoveGivesAnotherRoll() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        leaveNothingInCastle(first);
        g.roll(first);
        check(g.getLegalMoves().isEmpty(), "no legal move for this 6");
        check(g.getOutcome() == TurnOutcome.ROLL_AGAIN && g.canRoll(first), "a 6 still gives another roll");
    }

    private static void thirdSixIsCancelled() {
        Game g = started(2, 6, 6, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.THIRD_SIX, "the third 6 in a row is cancelled");
        check(g.getLegalMoves().isEmpty() && first.countInCastle() == 2, "nothing moves on the third 6");
        check(g.getCurrentPlayer() == second && g.canRoll(second), "the turn goes to the next player");
        check(g.getLastRoll().step() == 6, "the cancelled 6 is still shown as the last roll");
    }

    private static void thirdSixAlsoCountsSixesWithoutMoves() {
        Game g = started(2, 6, 6, 6);
        Player first = g.getPlayers().get(0);
        leaveNothingInCastle(first);
        g.roll(first);
        g.roll(first);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.THIRD_SIX, "sixes that moved nothing still count towards three");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "and the turn passes");
    }

    private static void sixCountStartsOverEachTurn() {
        Game g = started(2, 6, 6, 6, 6, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        g.roll(second);
        leave(g, second);
        g.roll(second);
        check(g.getOutcome() == TurnOutcome.MUST_MOVE, "the next player's second 6 counts normally");
        check(second.countInCastle() == 3, "and lets another piece out");
    }

    private static void nonSixEndsTheTurn() {
        Game g = started(2, 6, 3);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        if (g.getPhase() == TurnPhase.MOVE) {
            g.move(first, g.getLegalMoves().get(0));
        }
        check(g.getOutcome() != TurnOutcome.ROLL_AGAIN, "a roll that isn't a 6 never gives another roll");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "the turn goes to the next player");
    }

    private static void noMovePassesStraightAway() {
        Game g = started(3, 4);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.NO_MOVE, "no legal move is reported");
        check(g.getCurrentPlayer() == g.getPlayers().get(1) && g.getPhase() == TurnPhase.ROLL, "the next player rolls");
        check(!g.canRoll(first) && !g.canMove(first), "the first player can't act any more");
    }

    private static void legalMoveCannotBeSkipped() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        g.roll(first);
        check(!g.canRoll(first), "the player can't roll again instead of moving");
        throwsIllegalState(() -> g.roll(first), "rolling instead of moving is refused");
        check(!g.canRoll(second), "the next player can't take over before the move");
        check(g.getCurrentPlayer() == first && g.getPhase() == TurnPhase.MOVE, "the turn waits for the move");
    }

    private static void invalidMovesAreRefused() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        throwsIllegalState(() -> g.move(first, Move.leaveCastle(first.getPiece(1))), "moving before rolling is refused");
        g.roll(first);
        throwsIllegalState(() -> g.move(second, Move.leaveCastle(second.getPiece(1))), "the other player can't move");
        check(refused(() -> g.move(first, Move.leaveCastle(second.getPiece(1)))), "moving someone else's piece is refused");
        check(refused(() -> g.move(first, new Move(first.getPiece(1), -1, 5))), "a move that isn't on the list is refused");
        check(first.countInCastle() == 4 && second.countInCastle() == 4, "refused moves change nothing");
        leave(g, first);
        check(refused(() -> g.move(first, Move.leaveCastle(first.getPiece(2)))), "a second move for the same roll is refused");
    }

    private static void passingSkipsFinishedPlayers() {
        Game g = started(4, 2);
        finishAll(g.getPlayers().get(1));
        g.roll(g.getPlayers().get(0));
        check(g.getCurrentPlayer() == g.getPlayers().get(2), "passing skips a player who finished");
    }

    private static void restartClearsSixCount() {
        Game g = started(2, 6, 6, 6);
        Player first = g.getPlayers().get(0);
        g.roll(first);
        leave(g, first);
        g.roll(first);
        g.start();
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.MUST_MOVE, "after a restart the first 6 doesn't count as the third");
        check(first.countInCastle() == 4, "and all pieces were back in the castle");
    }

    /** Brings a piece out of the castle. Board pieces can also move on a 6, so pick the castle move. */
    private static void leave(Game g, Player p) {
        g.move(p, g.getLegalMoves().stream().filter(Move::leavesCastle).findFirst().orElseThrow());
    }

    private static long castleMoves(Game g) {
        return g.getLegalMoves().stream().filter(Move::leavesCastle).count();
    }

    private static boolean refused(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return true;
        }
    }

    /** Every piece on its last lane square: nothing left in the castle, and a 6 can't be used. */
    private static void leaveNothingInCastle(Player p) {
        for (Piece piece : p.getPieces()) {
            piece.enterBoard();
            piece.moveTo(56);
        }
    }

    private static void finishAll(Player p) {
        for (Piece piece : p.getPieces()) {
            piece.enterBoard();
            piece.reachHome();
        }
    }

    private static Game started(int count, int... dieValues) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        PlayerColor[] colors = PlayerColor.values();
        List<Player> players = java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new Player(names[i], colors[i]))
                .toList();
        Game g = new Game(Difficulty.EASY, players);
        g.setStepDie(new TestKit.FixedDie(dieValues));
        g.start();
        return g;
    }
}
