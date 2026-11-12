package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;

import java.time.Clock;
import java.util.List;
import java.util.Random;

/** FR-23 and FR-24: getting into the finish with the exact number, and staying there. */
public final class FinishHomeTest {

    private FinishHomeTest() {
    }

    public static void run() {
        section("exact number into the finish (FR-23)");
        exactRollEntersTheFinish();
        smallerRollMovesWithoutEntering();
        finishFromFirstLaneSquare();
        overshootIsNotOffered();
        overshootMeansMovingAnotherPiece();
        overshootWithNothingElsePasses();
        overshootOnASixStillRollsAgain();

        section("finished pieces (FR-24, FR-12)");
        finishedPieceNeverMovesAgain();
        finishedPieceDoesNotGetInTheWay();
        finishingIsNotAnExtraRoll();
        finishingOnASixRollsAgain();
        piecesFinishOneAfterAnother();
        lastPieceHomeEndsThatPlayersTurns();
        invalidFinishMovesAreRefused();

        section("finish on the board");
        finishSquareAndPath();
        randomGamesBringPiecesHome();
    }

    private static void exactRollEntersTheFinish() {
        Game g = started(2, 3);
        Player first = g.getPlayers().get(0);
        Piece piece = place(first, 1, 54);
        g.roll(first);
        Move m = g.getLegalMoves().get(0);
        check(m.to() == 57 && g.reachesFinish(m), "54 + 3 is exactly the finish");
        g.move(first, m);
        check(piece.isHome() && !piece.isOnBoard(), "the piece is home");
        check(first.countHome() == 1, "the player has 1 piece home");
    }

    private static void smallerRollMovesWithoutEntering() {
        Game g = started(2, 2);
        Player first = g.getPlayers().get(0);
        Piece piece = place(first, 1, 54);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(piece.isOnBoard() && piece.getSteps() == 56, "54 + 2 moves the piece on without entering");
        check(first.countHome() == 0, "nothing is home yet");
    }

    private static void finishFromFirstLaneSquare() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        Piece piece = place(first, 1, 51);
        g.roll(first);
        Move m = g.getLegalMoves().stream().filter(x -> x.piece() == piece).findFirst().orElseThrow();
        check(g.reachesFinish(m), "a 6 from the first lane square is exactly the finish");
        g.move(first, m);
        check(piece.isHome(), "and the piece gets home");
    }

    private static void overshootIsNotOffered() {
        Game g = started(2, 5);
        Player first = g.getPlayers().get(0);
        Piece piece = place(first, 1, 54);
        g.roll(first);
        check(g.getLegalMoves().stream().noneMatch(m -> m.piece() == piece), "54 + 5 would pass the finish, so it isn't offered");
        check(piece.getSteps() == 54, "the piece stays where it is");
    }

    private static void overshootMeansMovingAnotherPiece() {
        Game g = started(2, 4);
        Player first = g.getPlayers().get(0);
        Piece near = place(first, 1, 55);
        Piece other = place(first, 2, 20);
        g.roll(first);
        List<Move> moves = g.getLegalMoves();
        check(moves.size() == 1 && moves.get(0).piece() == other, "with a 4 only the other piece can move");
        check(g.getOutcome() == TurnOutcome.MUST_MOVE, "and it has to be moved");
        g.move(first, moves.get(0));
        check(other.getSteps() == 24 && near.getSteps() == 55, "the other piece moved, the near one stayed");
    }

    private static void overshootWithNothingElsePasses() {
        Game g = started(3, 3);
        Player first = g.getPlayers().get(0);
        place(first, 1, 55);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.NO_MOVE, "no other piece to move means no move");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "and the turn passes");
    }

    private static void overshootOnASixStillRollsAgain() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        for (int i = 1; i <= 4; i++) {
            place(first, i, 53);
        }
        g.roll(first);
        check(g.getLegalMoves().isEmpty(), "53 + 6 passes the finish for every piece");
        check(g.getOutcome() == TurnOutcome.ROLL_AGAIN && g.canRoll(first), "the 6 still gives another roll");
    }

    private static void finishedPieceNeverMovesAgain() {
        Game g = started(2, 3, 1, 6, 6, 2);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        Piece done = place(first, 1, 54);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        boolean neverOffered = true;
        for (int i = 0; i < 4; i++) {
            Player p = g.getCurrentPlayer();
            g.roll(p);
            if (g.getLegalMoves().stream().anyMatch(m -> m.piece() == done)) {
                neverOffered = false;
            }
            if (g.getPhase() == TurnPhase.MOVE) {
                g.move(p, g.getLegalMoves().get(0));
            }
        }
        check(neverOffered, "a piece in the finish is never offered again");
        check(done.isHome() && done.getSteps() == 57, "it stays in the finish");
        check(refused(() -> g.move(first, new Move(done, 57, 58))), "trying to move it is refused");
        check(second.countHome() == 0, "other players are not affected");
    }

    private static void finishedPieceDoesNotGetInTheWay() {
        Game g = started(2, 3, 1);
        Player first = g.getPlayers().get(0);
        place(first, 1, 54);
        Piece behind = place(first, 2, 55);
        g.roll(first);
        g.move(first, g.getLegalMoves().stream().filter(m -> m.to() == 57).findFirst().orElseThrow());
        g.roll(g.getCurrentPlayer());
        Game h = started(2, 2);
        Player p = h.getPlayers().get(0);
        Piece home = place(p, 1, 54);
        home.moveTo(57);
        home.reachHome();
        Piece next = place(p, 2, 55);
        h.roll(p);
        check(h.getLegalMoves().size() == 1 && h.reachesFinish(h.getLegalMoves().get(0)), "another piece can still enter the finish");
        h.move(p, h.getLegalMoves().get(0));
        check(next.isHome() && p.countHome() == 2, "both pieces share the finish");
        check(behind.getSteps() == 55, "a piece waiting in the lane is left alone");
    }

    private static void finishingIsNotAnExtraRoll() {
        Game g = started(2, 3);
        Player first = g.getPlayers().get(0);
        place(first, 1, 54);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(g.getOutcome() == TurnOutcome.MOVED, "getting a piece home on a 3 ends the move");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "and the turn passes, no extra roll");
    }

    private static void finishingOnASixRollsAgain() {
        Game g = started(2, 6);
        Player first = g.getPlayers().get(0);
        place(first, 1, 51);
        place(first, 2, 10);
        g.roll(first);
        g.move(first, g.getLegalMoves().stream().filter(g::reachesFinish).findFirst().orElseThrow());
        check(g.getOutcome() == TurnOutcome.ROLL_AGAIN && g.canRoll(first), "a 6 that brings a piece home still gives another roll");
    }

    private static void piecesFinishOneAfterAnother() {
        Game g = started(2, 3, 1, 2, 2, 1, 4);
        Player first = g.getPlayers().get(0);
        place(first, 1, 54);
        place(first, 2, 55);
        place(first, 3, 56);
        place(first, 4, 53);
        int[] expectedHome = {1, 1, 2, 2, 3, 3};
        boolean counted = true;
        for (int i = 0; i < 6; i++) {
            Player p = g.getCurrentPlayer();
            g.roll(p);
            if (g.getPhase() == TurnPhase.MOVE) {
                Move m = g.getLegalMoves().stream().filter(g::reachesFinish).findFirst().orElse(g.getLegalMoves().get(0));
                g.move(p, m);
            }
            if (first.countHome() != expectedHome[i]) {
                counted = false;
            }
        }
        check(counted, "the home count goes up by one each time a piece gets in");
        check(first.getPieces().stream().filter(Piece::isHome).allMatch(x -> x.getSteps() == 57), "every finished piece is at the finish");
    }

    private static void lastPieceHomeEndsThatPlayersTurns() {
        Game g = started(3, 6, 2);
        Player first = g.getPlayers().get(0);
        for (int i = 1; i <= 3; i++) {
            Piece x = place(first, i, 57);
            x.reachHome();
        }
        place(first, 4, 51);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(first.isFinished() && first.countHome() == 4, "the fourth piece home finishes the player");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "even on a 6 the finished player doesn't roll again");
        g.roll(g.getCurrentPlayer());
        check(g.getCurrentPlayer() == g.getPlayers().get(2), "the finished player is skipped from then on");
    }

    private static void invalidFinishMovesAreRefused() {
        Game g = started(2, 2);
        Player first = g.getPlayers().get(0);
        Piece piece = place(first, 1, 54);
        place(first, 2, 30);
        g.roll(first);
        check(refused(() -> g.move(first, new Move(piece, 54, 57))), "jumping into the finish with a 2 from 54 is refused");
        check(refused(() -> g.move(first, new Move(piece, 54, 58))), "a move past the finish is refused");
        check(piece.isOnBoard() && piece.getSteps() == 54 && first.countHome() == 0, "refused moves change nothing");
    }

    private static void finishSquareAndPath() {
        Board board = BoardFactory.create(Difficulty.EASY, new Random(5));
        boolean all = true;
        for (PlayerColor c : PlayerColor.values()) {
            List<Cell> path = board.path(c, 54, 57);
            if (!board.cellAt(c, 57).equals(board.getFinish()) || !path.get(path.size() - 1).equals(board.getFinish())) {
                all = false;
            }
        }
        check(all, "for every color step 57 is the finish, and a finishing walk ends there");
    }

    private static void randomGamesBringPiecesHome() {
        boolean ok = true;
        int finished = 0;
        for (int seed = 0; seed < 20; seed++) {
            String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
            List<Player> ps = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(i -> new Player(names[i], PlayerColor.values()[i])).toList();
            Game g = new Game(Difficulty.EASY, ps, Clock.systemDefaultZone(), new Random(seed));
            g.start();
            Random pick = new Random(seed + 7);
            for (int i = 0; i < 3000 && ps.stream().filter(p -> !p.isFinished()).count() > 1; i++) {
                Player p = g.getCurrentPlayer();
                if (p.isFinished()) {
                    ok = false;
                    break;
                }
                g.roll(p);
                if (g.getPhase() == TurnPhase.MOVE) {
                    List<Move> legal = g.getLegalMoves();
                    for (Move m : legal) {
                        if (m.to() > 57 || (g.reachesFinish(m) && m.to() - m.from() != g.getLastRoll().steps())) {
                            ok = false;
                        }
                    }
                    g.move(p, legal.get(pick.nextInt(legal.size())));
                }
                for (Player q : ps) {
                    for (Piece piece : q.getPieces()) {
                        if (piece.isHome() && piece.getSteps() != 57) {
                            ok = false;
                        }
                    }
                }
            }
            finished += (int) ps.stream().filter(Player::isFinished).count();
        }
        check(ok, "20 random games: nothing passes the finish and finished players never get a turn");
        check(finished > 20, "players do finish in random games (" + finished + " players finished)");
    }

    private static Piece place(Player p, int number, int steps) {
        Piece piece = p.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static boolean refused(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return true;
        }
    }

    private static Game started(int count, int... dieValues) {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        List<Player> players = java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new Player(names[i], PlayerColor.values()[i])).toList();
        Game g = new Game(Difficulty.EASY, players);
        g.setStepDie(new TestKit.FixedDie(dieValues));
        g.start();
        return g;
    }
}
