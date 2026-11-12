package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;
import static Model.TestKit.throwsIllegalState;

import java.time.Clock;
import java.util.List;
import java.util.Random;

/** FR-15 to FR-17: moving pieces on the board. Capturing and blocks come in iteration 2 (SDP 5.2.1). */
public final class MovementTest {

    private MovementTest() {
    }

    public static void run() {
        section("moving by the roll (FR-15)");
        pieceWalksTheWholeRoll();
        onlyOnePieceMovesPerRoll();
        rollCannotBeSplit();
        sixOffersBothKindsOfMove();
        movingOnASixGivesAnotherRoll();

        section("only legal moves (FR-16)");
        onlyPiecesThatCanMoveAreOffered();
        noMovePastTheEndOfTheLane();
        noLegalMovePassesTheTurn();
        invalidMovesChangeNothing();
        movesAreRebuiltForEachRoll();

        section("clockwise and into the lane (FR-17)");
        trackGoesClockwiseAndWrapsAround();
        landingOnOwnArrowStaysOnTrack();
        passingOwnArrowTurnsIntoLane();
        otherColorsArrowsAreNormalSquares();
        laneMovesStayInTheLane();
        pathListsEverySquare();

        section("iteration 1: no capturing yet");
        piecesOfDifferentColorsShareASquare();
        ownPiecesShareASquare();
        protectedSquaresDontChangeMovement();

        section("long random games");
        randomGamesKeepPiecesOnTheirPath();
    }

    private static void pieceWalksTheWholeRoll() {
        Game g = started(2, 6, 4);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        Piece piece = boardPiece(first);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.MUST_MOVE, "a piece on the board gives a move for a 4");
        Move m = g.getLegalMoves().get(0);
        check(m.from() == 0 && m.to() == 4 && m.steps() == 4, "the move is from step 0 to step 4");
        g.move(first, m);
        check(piece.getSteps() == 4, "the piece walked 4 steps");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "a 4 ends the turn");
    }

    private static void onlyOnePieceMovesPerRoll() {
        Game g = started(2, 6, 6, 3);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        leave(g, first);
        g.roll(first);
        check(g.getLegalMoves().size() == 2, "both pieces on the board can move");
        Move m = g.getLegalMoves().get(0);
        Piece other = g.getLegalMoves().get(1).piece();
        g.move(first, m);
        check(m.piece().getSteps() == 3 && other.getSteps() == 0, "only the chosen piece moved");
        check(refused(() -> g.move(first, new Move(other, 0, 3))), "the other piece can't move on the same roll");
    }

    private static void rollCannotBeSplit() {
        Game g = started(2, 6, 5);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        Piece piece = boardPiece(first);
        g.roll(first);
        check(refused(() -> g.move(first, new Move(piece, 0, 2))), "moving fewer steps than the roll is refused");
        check(refused(() -> g.move(first, new Move(piece, 0, 6))), "moving more steps than the roll is refused");
        check(piece.getSteps() == 0, "the piece didn't move");
    }

    private static void sixOffersBothKindsOfMove() {
        Game g = started(2, 6, 6);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        g.roll(first);
        List<Move> moves = g.getLegalMoves();
        check(moves.stream().filter(Move::leavesCastle).count() == 3, "a 6 offers the 3 castle pieces");
        check(moves.stream().anyMatch(m -> !m.leavesCastle() && m.to() == 6), "and also walking the piece on the board 6 steps");
    }

    private static void movingOnASixGivesAnotherRoll() {
        Game g = started(2, 6, 6);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        g.roll(first);
        g.move(first, g.getLegalMoves().stream().filter(m -> !m.leavesCastle()).findFirst().orElseThrow());
        check(g.getOutcome() == TurnOutcome.ROLL_AGAIN && g.canRoll(first), "walking 6 steps also gives another roll");
    }

    private static void onlyPiecesThatCanMoveAreOffered() {
        Game g = started(2, 4);
        Player first = g.getPlayers().get(0);
        Piece far = first.getPiece(1);
        Piece near = first.getPiece(2);
        far.enterBoard();
        far.moveTo(54);
        near.enterBoard();
        near.moveTo(10);
        g.roll(first);
        List<Move> moves = g.getLegalMoves();
        check(moves.size() == 1 && moves.get(0).piece() == near, "only the piece that can walk 4 is offered");
        check(moves.stream().noneMatch(m -> m.piece().isInCastle()), "castle pieces aren't offered without a 6");
    }

    private static void noMovePastTheEndOfTheLane() {
        Game g = started(2, 3, 3);
        Player first = g.getPlayers().get(0);
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(53);
        g.roll(first);
        check(g.getLegalMoves().size() == 1 && g.getLegalMoves().get(0).to() == 56, "53 + 3 reaches the last lane square");
        Game h = started(2, 5);
        Player p = h.getPlayers().get(0);
        Piece q = p.getPiece(1);
        q.enterBoard();
        q.moveTo(54);
        h.roll(p);
        check(h.getLegalMoves().isEmpty(), "54 + 5 would go past the finish, so it's not offered");
        check(q.getSteps() == 54, "the piece stays where it was");
    }

    private static void noLegalMovePassesTheTurn() {
        Game g = started(3, 4);
        Player first = g.getPlayers().get(0);
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(55);
        g.roll(first);
        check(g.getOutcome() == TurnOutcome.NO_MOVE, "a piece that can't use the roll means no move");
        check(g.getCurrentPlayer() == g.getPlayers().get(1), "and the turn passes");
    }

    private static void invalidMovesChangeNothing() {
        Game g = started(2, 6, 2);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        leave(g, first);
        Piece mine = boardPiece(first);
        Piece theirs = second.getPiece(1);
        theirs.enterBoard();
        theirs.moveTo(5);
        g.roll(first);
        check(refused(() -> g.move(first, new Move(theirs, 5, 7))), "moving another player's piece is refused");
        check(refused(() -> g.move(second, new Move(theirs, 5, 7))), "the other player can't move in this turn");
        check(refused(() -> g.move(first, Move.leaveCastle(first.getPiece(4)))), "leaving the castle without a 6 is refused");
        check(refused(() -> g.move(first, new Move(mine, 1, 3))), "a move from the wrong square is refused");
        check(mine.getSteps() == 0 && theirs.getSteps() == 5 && first.countInCastle() == 3, "refused moves change nothing");
        g.move(first, new Move(mine, 0, 2));
        check(refused(() -> g.move(first, new Move(mine, 2, 4))), "a second move on the same roll is refused");
        throwsIllegalState(() -> g.move(second, new Move(theirs, 5, 7)), "moving before rolling is refused");
    }

    private static void movesAreRebuiltForEachRoll() {
        Game g = started(2, 6, 1, 2);
        Player first = g.getPlayers().get(0);
        Player second = g.getPlayers().get(1);
        leave(g, first);
        g.roll(first);
        Move stale = g.getLegalMoves().get(0);
        g.move(first, stale);
        g.roll(second);
        check(g.getCurrentPlayer() == first, "second player had no move");
        check(g.getLegalMoves().isEmpty() && refused(() -> g.move(first, stale)), "an old move can't be replayed");
    }

    private static void trackGoesClockwiseAndWrapsAround() {
        Game g = started(4, 5);
        Board board = g.getBoard();
        Player yellow = g.getPlayers().get(1);
        Piece piece = yellow.getPiece(1);
        int start = board.getStartSquare(yellow.getColor()).getIndex();
        boolean clockwise = true;
        for (int s = 0; s <= board.stepsToArrow(yellow.getColor()); s++) {
            if (board.squareAt(yellow.getColor(), s).getIndex() != (start + s) % board.getTrackLength()) {
                clockwise = false;
            }
        }
        check(clockwise, "every step goes one square further clockwise");
        piece.enterBoard();
        piece.moveTo(36);
        check(board.squareAt(yellow.getColor(), 36).getIndex() == 49, "yellow at step 36 is on square 49");
        check(board.squareAt(yellow.getColor(), 41).getIndex() == 2, "five steps later it has wrapped round to square 2");
    }

    private static void landingOnOwnArrowStaysOnTrack() {
        Game g = started(2, 2, 3);
        Player first = g.getPlayers().get(0);
        Board board = g.getBoard();
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(48);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(piece.getSteps() == 50, "the piece stops on its arrow");
        check(board.squareAt(first.getColor(), 50) == board.getArrowSquare(first.getColor()), "that is the arrow square on the track");
    }

    private static void passingOwnArrowTurnsIntoLane() {
        Game g = started(2, 5);
        Player first = g.getPlayers().get(0);
        Board board = g.getBoard();
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(48);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(piece.getSteps() == 53, "the piece walked all 5 steps");
        check(board.squareAt(first.getColor(), 53) == null, "it left the shared track");
        check(board.cellAt(first.getColor(), 53).equals(board.getLane(first.getColor()).get(2)), "and is on its third lane square");
    }

    private static void otherColorsArrowsAreNormalSquares() {
        Game g = started(2, 4);
        Player green = g.getPlayers().get(0);
        Board board = g.getBoard();
        Piece piece = green.getPiece(1);
        piece.enterBoard();
        piece.moveTo(9);
        Square yellowArrow = board.getArrowSquare(PlayerColor.YELLOW);
        check(board.squareAt(PlayerColor.GREEN, 11) == yellowArrow, "green passes the yellow arrow at step 11");
        g.roll(green);
        g.move(green, g.getLegalMoves().get(0));
        check(piece.getSteps() == 13 && board.squareAt(PlayerColor.GREEN, 13) != null, "green stays on the track past it");
    }

    private static void laneMovesStayInTheLane() {
        Game g = started(2, 2);
        Player first = g.getPlayers().get(0);
        Board board = g.getBoard();
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(51);
        g.roll(first);
        g.move(first, g.getLegalMoves().get(0));
        check(piece.getSteps() == 53 && board.getLane(first.getColor()).contains(board.cellAt(first.getColor(), 53)),
                "a piece in the lane moves along its lane");
    }

    private static void pathListsEverySquare() {
        Board board = BoardFactory.create(Difficulty.EASY, new Random(1));
        List<Cell> path = board.path(PlayerColor.GREEN, 47, 53);
        check(path.size() == 6, "a 6 step move passes 6 squares");
        check(path.get(0).equals(board.cellAt(PlayerColor.GREEN, 48)) && path.get(5).equals(board.cellAt(PlayerColor.GREEN, 53)),
                "the path starts one square ahead and ends on the target");
        check(path.contains(board.getArrowSquare(PlayerColor.GREEN).getCell()), "it goes over the arrow into the lane");
        check(board.path(PlayerColor.GREEN, -1, 0).equals(List.of(board.getStartSquare(PlayerColor.GREEN).getCell())),
                "leaving the castle is just the start square");
    }

    private static void piecesOfDifferentColorsShareASquare() {
        Game g = started(2, 3);
        Player green = g.getPlayers().get(0);
        Player yellow = g.getPlayers().get(1);
        Piece mine = green.getPiece(1);
        mine.enterBoard();
        mine.moveTo(15);
        Piece theirs = yellow.getPiece(1);
        theirs.enterBoard();
        theirs.moveTo(5);
        Board board = g.getBoard();
        check(board.squareAt(PlayerColor.GREEN, 18) == board.squareAt(PlayerColor.YELLOW, 5), "green step 18 is the yellow piece's square");
        g.roll(green);
        g.move(green, g.getLegalMoves().get(0));
        check(mine.getSteps() == 18 && theirs.isOnBoard() && theirs.getSteps() == 5, "landing there leaves the yellow piece where it is");
    }

    private static void ownPiecesShareASquare() {
        Game g = started(2, 6, 6, 1);
        Player first = g.getPlayers().get(0);
        leave(g, first);
        g.roll(first);
        g.move(first, g.getLegalMoves().stream().filter(m -> !m.leavesCastle()).findFirst().orElseThrow());
        g.roll(first);
        check(g.getLegalMoves().size() == 1 && g.getLegalMoves().get(0).to() == 7, "the piece on 6 can move on");
        Game h = started(2, 6, 6);
        Player p = h.getPlayers().get(0);
        leave(h, p);
        leave(h, p);
        check(p.getPieces().stream().filter(Piece::isOnBoard).count() == 2, "two own pieces can stand on the start square together");
    }

    private static void protectedSquaresDontChangeMovement() {
        Game g = started(2, 2);
        Player first = g.getPlayers().get(0);
        Board board = g.getBoard();
        int star = -1;
        for (int s = 2; s <= board.stepsToArrow(first.getColor()); s++) {
            if (board.squareAt(first.getColor(), s).getType() == SquareType.PROTECTED) {
                star = s;
                break;
            }
        }
        Piece piece = first.getPiece(1);
        piece.enterBoard();
        piece.moveTo(star - 2);
        g.roll(first);
        check(g.getLegalMoves().size() == 1 && g.getLegalMoves().get(0).to() == star, "a piece can land on a protected square");
        g.move(first, g.getLegalMoves().get(0));
        check(piece.getSteps() == star, "and stands on it");
    }

    private static void randomGamesKeepPiecesOnTheirPath() {
        boolean ok = true;
        int moves = 0;
        for (int seed = 0; seed < 20; seed++) {
            String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
            List<Player> ps = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(i -> new Player(names[i], PlayerColor.values()[i])).toList();
            Game g = new Game(Difficulty.EASY, ps, Clock.systemDefaultZone(), new Random(seed));
            g.start();
            Random pick = new Random(seed + 100);
            for (int i = 0; i < 1500 && !g.isOver(); i++) {
                Player p = g.getCurrentPlayer();
                g.roll(p);
                if (g.getPhase() == TurnPhase.MOVE) {
                    List<Move> legal = g.getLegalMoves();
                    Move m = legal.get(pick.nextInt(legal.size()));
                    if (!m.leavesCastle() && m.to() - m.from() != g.getLastRoll().steps()) {
                        ok = false;
                    }
                    g.move(p, m);
                    moves++;
                }
                for (Player q : ps) {
                    for (Piece piece : q.getPieces()) {
                        int s = piece.getSteps();
                        if (piece.isOnBoard() && (s < 0 || s > g.getBoard().lastLaneStep(q.getColor()))) {
                            ok = false;
                        }
                    }
                }
            }
        }
        check(ok, "20 games, up to 1,500 rolls each (" + moves + " moves): every move uses the whole roll and stays on the path");
    }

    private static void leave(Game g, Player p) {
        g.roll(p);
        g.move(p, g.getLegalMoves().stream().filter(Move::leavesCastle).findFirst().orElseThrow());
    }

    private static Piece boardPiece(Player p) {
        return p.getPieces().stream().filter(Piece::isOnBoard).findFirst().orElseThrow();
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
