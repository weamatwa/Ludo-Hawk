package Analysis.flock;

import Analysis.HawkVision;
import Controller.flow.Prompt;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Model.Board;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Square;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sparrow, Falcon and Owl: they try each legal move on a copy of the game and keep the one their own weights like
 * best. The weights come from the {@link Personality}.
 */
class FlockBot implements Bot {

    protected final Personality personality;
    protected final Random mind;

    FlockBot(Personality personality, long seed) {
        this.personality = personality;
        this.mind = new Random(seed * 31 + personality.ordinal());
    }

    @Override
    public Personality personality() {
        return personality;
    }

    @Override
    public Choice choose(Prompt prompt, Recording recording) {
        if (prompt instanceof Prompt.PickMove pick) {
            return pickMove(pick, recording);
        }
        if (prompt instanceof Prompt.Answer answer) {
            return answer(answer);
        }
        if (prompt instanceof Prompt.PickOpponent pick) {
            return pickOpponent(pick);
        }
        return new Choice(prompt, 0, "");
    }

    protected Choice pickMove(Prompt.PickMove pick, Recording recording) {
        PlayerColor me = pick.player().getColor();
        int best = 0;
        double bestScore = Double.NEGATIVE_INFINITY;
        // a mode may offer fewer moves than the model allows, so each is looked up among the legal ones
        List<Decision.MovePiece> legal = recording.replay().getLegalMoves().stream().map(Decision.MovePiece::of)
                .toList();
        for (int i = 0; i < pick.moves().size(); i++) {
            double score = scoreMove(recording, legal.indexOf(Decision.MovePiece.of(pick.moves().get(i))), me) + mind.nextGaussian() * personality.noise;
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return new Choice(pick, best, line(recording, pick.moves().get(best),
                legal.indexOf(Decision.MovePiece.of(pick.moves().get(best)))));
    }

    /** How much this bot likes the position after legal move {@code index}. */
    protected double scoreMove(Recording recording, int index, PlayerColor me) {
        Game after = after(recording, index);
        return evaluate(after, me, personality, recording.table().mode()) + (after.getLastCaptured() != null ? personality.capture : 0);
    }

    /** The game after the current player makes legal move {@code index}. */
    static Game after(Recording recording, int index) {
        Game game = recording.replay();
        Move move = game.getLegalMoves().get(index);
        game.move(game.getActingPlayer(), move);
        return game;
    }

    /** The recording plus legal move {@code index}. */
    static Recording plus(Recording recording, int index) {
        Game game = recording.replay();
        Recording next = new Recording(recording.table(), recording.decisions());
        next.add(Decision.MovePiece.of(game.getLegalMoves().get(index)));
        return next;
    }

    /**
     * The position's value for {@code me}: progress toward the finish, pieces home, safety and blocks, less the
     * opponents' progress. Higher is better.
     */
    static double evaluate(Game game, PlayerColor me, Personality p) {
        return evaluate(game, me, p, Mode.CLASSIC);
    }

    /** The same in {@code mode}: a partner's progress is as good as an opponent's is bad. */
    static double evaluate(Game game, PlayerColor me, Personality p, Mode mode) {
        Board board = game.getBoard();
        double score = 0;
        Player self = game.getPlayers().stream().filter(x -> x.getColor() == me).findFirst().orElseThrow();
        for (Player player : game.getPlayers()) {
            boolean mine = player.getColor() == me;
            double side = 0;
            for (Piece piece : player.getPieces()) {
                side += pieceValue(game, board, piece, mine ? p : null, mode);
            }
            score += mine ? side : mode.partners(game, self, player) ? 0.6 * side : -0.6 * side;
        }
        return score;
    }

    private static double pieceValue(Game game, Board board, Piece piece, Personality p, Mode mode) {
        if (piece.isHome()) {
            return 120;
        }
        if (piece.isInCastle()) {
            return 0;
        }
        int finish = board.stepsToFinish(piece.getColor());
        double value = 20 + 70.0 * piece.getSteps() / finish;
        if (p == null) {
            return value;
        }
        Square sq = board.squareAt(piece.getColor(), piece.getSteps());
        if (sq == null) {
            return value + p.safety * 0.5; // in its own lane: nobody can reach it
        }
        if (sq.getType().isSafe()) {
            value += p.safety * 0.4;
        }
        long together = game.piecesOn(sq).stream().filter(o -> o.getColor() == piece.getColor()).count();
        if (together >= 2) {
            value += p.block;
        }
        value -= HawkVision.dangerTo(game, piece, mode).value() * (p.safety * 2 + value * 0.35);
        return value;
    }

    protected Choice answer(Prompt.Answer prompt) {
        Question q = prompt.question();
        boolean right = mind.nextDouble() < personality.accuracy;
        int chosen = q.correctAnswer();
        if (!right) {
            List<Integer> wrong = new ArrayList<>();
            for (int i = 0; i < Question.ANSWERS; i++) {
                if (i != q.correctAnswer()) {
                    wrong.add(i);
                }
            }
            chosen = wrong.get(mind.nextInt(wrong.size()));
        }
        return new Choice(prompt, chosen, right ? "Knows this one." : "A guess.");
    }

    protected Choice pickOpponent(Prompt.PickOpponent pick) {
        int best = 0;
        for (int i = 1; i < pick.pieces().size(); i++) {
            if (pick.pieces().get(i).getSteps() > pick.pieces().get(best).getSteps()) {
                best = i;
            }
        }
        return new Choice(pick, best, "Slows the leader.");
    }

    /** A short line saying why, in the bird's voice. */
    protected String line(Recording recording, Move move, int index) {
        Game after = after(recording, index);
        Piece eaten = after.getLastCaptured();
        if (eaten != null) {
            return personality == Personality.FALCON ? "Strikes. " + owner(after, eaten) + " goes home to the castle."
                    : "Takes " + owner(after, eaten) + "'s piece.";
        }
        Piece moved = same(after, move.piece());
        if (moved.isHome()) {
            return "Brings a piece home.";
        }
        if (move.leavesCastle()) {
            return "A new piece takes flight.";
        }
        Square sq = after.getBoard().squareAt(moved.getColor(), moved.getSteps());
        if (sq == null) {
            return "Into the home lane.";
        }
        long together = after.piecesOn(sq).stream().filter(o -> o.getColor() == moved.getColor()).count();
        if (together >= 2) {
            return "Holds the block.";
        }
        if (sq.getType().isSafe()) {
            return "Settles on a safe square.";
        }
        if (personality == Personality.SPARROW && mind.nextInt(3) == 0) {
            return "This one, I think.";
        }
        return "Advances " + move.steps() + ".";
    }

    private static String owner(Game game, Piece piece) {
        for (Player p : game.getPlayers()) {
            if (p.getColor() == piece.getColor()) {
                return p.getName();
            }
        }
        return piece.getColor().toString();
    }

    private static Piece same(Game game, Piece piece) {
        for (Player p : game.getPlayers()) {
            if (p.getColor() == piece.getColor()) {
                return p.getPiece(piece.getNumber());
            }
        }
        throw new IllegalArgumentException(piece.toString());
    }
}
