package Analysis.fork;

import Controller.record.Decision;
import Controller.record.Recording;
import Model.Board;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Square;
import Model.Surprise;
import Model.TurnPhase;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Plays a private copy of a game onwards with one quick judgement for every player: capture, bring pieces home, stay
 * out of reach. It reads the model's legal moves instead of trying each one on a fresh copy as the birds of the flock
 * do, so a whole game takes a fraction of a millisecond and thousands of futures can be flown.
 */
final class Flight {

    /** A safety stop far above any real game. */
    private static final int MOST_DECISIONS = 20_000;
    /** How often a question is answered right, for every player alike. */
    private static final double KNOWS = 0.7;
    /** A piece within this many squares ahead of an opponent is in danger. */
    private static final int REACH = 12;

    private final Game game;
    private final Board board;
    private final Random mind;
    /** For every track square, how many steps a piece of each colour has made when it stands there, or -1. */
    private final Map<Square, int[]> stepsAt = new IdentityHashMap<>();

    /** @param mind the players' own randomness (ties, answers); never the dice of the game */
    Flight(Game game, Random mind) {
        this.game = game;
        this.board = game.getBoard();
        this.mind = mind;
        int colors = PlayerColor.values().length;
        for (Player p : game.getPlayers()) {
            List<Square> route = board.getRoute(p.getColor());
            for (int s = 0; s < route.size(); s++) {
                stepsAt.computeIfAbsent(route.get(s), k -> {
                    int[] none = new int[colors];
                    java.util.Arrays.fill(none, -1);
                    return none;
                })[p.getColor().ordinal()] = s;
            }
        }
    }

    /** Plays until {@code places} players have finished or the game is over. */
    void until(int places) {
        for (int i = 0; i < MOST_DECISIONS && !game.isOver() && game.getStandings().size() < places; i++) {
            next().applyTo(game);
        }
    }

    /** A new recording: {@code start} and the decisions that bring it to its end, on its own dice. */
    static Recording finish(Recording start, long mindSeed) {
        Recording whole = new Recording(start.table(), start.decisions());
        Game game = whole.replay();
        Flight flight = new Flight(game, new Random(mindSeed));
        while (!game.isOver() && whole.size() < MOST_DECISIONS) {
            Decision d = flight.next();
            d.applyTo(game);
            whole.add(d);
        }
        return whole;
    }

    /** What the current player does now. */
    Decision next() {
        TurnPhase phase = game.getPhase();
        if (phase == TurnPhase.ROLL) {
            return new Decision.Roll();
        }
        if (phase == TurnPhase.MOVE) {
            return Decision.MovePiece.of(bestMove());
        }
        if (phase == TurnPhase.ANSWER) {
            Question q = game.getPendingQuestion();
            boolean right = mind.nextDouble() < KNOWS;
            return new Decision.Answer(right ? q.correctAnswer() : (q.correctAnswer() + 1) % Question.ANSWERS);
        }
        List<Piece> pieces = game.getMovableOpponentPieces();
        if (game.getPendingSurprise() != Surprise.MOVE_OPPONENT_BACK || pieces.isEmpty()) {
            return new Decision.TakeSurprise();
        }
        Piece furthest = pieces.get(0);
        for (Piece p : pieces) {
            if (p.getSteps() > furthest.getSteps()) {
                furthest = p;
            }
        }
        return Decision.PickOpponent.of(furthest);
    }

    private Move bestMove() {
        List<Move> moves = game.getLegalMoves();
        Move best = moves.get(0);
        if (moves.size() == 1) {
            return best;
        }
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Move m : moves) {
            double score = score(m) + mind.nextDouble();
            if (score > bestScore) {
                bestScore = score;
                best = m;
            }
        }
        return best;
    }

    private double score(Move m) {
        if (game.reachesFinish(m)) {
            return 80;
        }
        PlayerColor me = m.piece().getColor();
        if (m.leavesCastle()) {
            return 45;
        }
        double finish = board.stepsToFinish(me);
        // leaving danger is worth as much as walking into it costs
        double score = 30.0 * m.steps() / finish + danger(me, m.from(), m.piece()) - danger(me, m.to(), m.piece());
        Square to = board.squareAt(me, m.to());
        if (to == null) {
            return score + 20; // its own lane: nobody can reach it
        }
        if (!to.getType().isSafe()) {
            for (Piece there : game.piecesOn(to)) {
                if (there.getColor() != me) {
                    score += 30 + 60.0 * there.getSteps() / board.stepsToFinish(there.getColor());
                }
            }
        }
        return score;
    }

    /** What a piece of {@code me} standing at {@code steps} could lose to the opponents close behind it. */
    private double danger(PlayerColor me, int steps, Piece piece) {
        Square at = board.squareAt(me, steps);
        if (at == null || at.getType().isSafe()) {
            return 0;
        }
        int[] reach = stepsAt.get(at);
        int hunters = 0;
        for (Player p : game.getPlayers()) {
            if (p.getColor() == me) {
                for (Piece own : p.getPieces()) {
                    if (own != piece && own.isOnBoard() && board.squareAt(me, own.getSteps()) == at) {
                        return 0; // a block can't be taken
                    }
                }
                continue;
            }
            int target = reach[p.getColor().ordinal()];
            for (Piece q : p.getPieces()) {
                int gap = target - q.getSteps();
                if (target >= 0 && q.isOnBoard() && gap > 0 && gap <= REACH) {
                    hunters++;
                }
            }
        }
        return Math.min(3, hunters) * (4 + 14.0 * steps / board.stepsToFinish(me));
    }
}
