package Analysis.fork;

import Analysis.HuntReport;
import Controller.record.Decision;
import Controller.record.Recording;
import Controller.record.ScriptedRandom;
import Controller.record.TableSetup;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Square;
import Model.TurnPhase;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One choice of a recorded game, with everything the player could have done instead: "what if?". Futures are flown on
 * private copies rebuilt from the recording, which itself is never changed. The numbers are estimates: from the choice
 * on, every player follows the same quick judgement ({@link Flight}) and the dice are new ones.
 */
public final class Fork {

    /**
     * One thing the player could do.
     *
     * @param piece the piece it moves (its colour and number), or null for an answer
     * @param from where that piece stands, in steps of its own way (-1 in the castle)
     * @param to where it goes, or the same as {@code from} when the choice is only which piece
     * @param played true for the choice really made
     */
    public record Option(Decision decision, String text, PieceId piece, int from, int to, boolean played) { }

    /** A piece by name, the same in every copy of the game. */
    public record PieceId(PlayerColor color, int number) { }

    private final Recording recording;
    private final int at;
    private final String player;
    private final PlayerColor color;
    private final String situation;
    private final int placed;
    private final List<Option> options;

    private Fork(Recording recording, int at, Game game, List<Option> options) {
        this.recording = recording;
        this.at = at;
        this.player = game.getActingPlayer().getName();
        this.color = game.getActingPlayer().getColor();
        this.placed = game.getStandings().size();
        this.options = List.copyOf(options);
        this.situation = switch (game.getPhase()) {
            case MOVE -> player + " rolled " + game.getLastRoll().steps();
            case ANSWER -> player + " answered a question";
            default -> player + " sent a piece back";
        };
    }

    // ---- finding choices -----------------------------------------------------------------------------------------

    /** Every decision of {@code recording} where the player had at least two different options, in order. */
    public static List<Integer> places(Recording recording) {
        List<Integer> places = new ArrayList<>();
        Game game = recording.replay(0);
        for (int i = 0; i < recording.size(); i++) {
            Decision d = recording.decisions().get(i);
            if (choices(game, d).size() >= 2) {
                places.add(i);
            }
            d.applyTo(game);
        }
        return places;
    }

    /** The first choice at decision {@code from} or later, else the last one before it, or -1 without any. */
    public static int near(Recording recording, int from) {
        int last = -1;
        for (int p : places(recording)) {
            last = p;
            if (p >= from) {
                break;
            }
        }
        return last;
    }

    /** Where to start asking: the last choice before the lead changed for good, or the first choice of the game. */
    public static int suggested(Recording recording, HuntReport report) {
        int rolls = 0;
        int turning = 0;
        for (int i = 0; i < recording.size(); i++) {
            if (recording.decisions().get(i) instanceof Decision.Roll && rolls++ == report.turningPoint()) {
                turning = i;
                break;
            }
        }
        int best = -1;
        for (int p : places(recording)) {
            if (best < 0 || p < turning) {
                best = p;
            }
        }
        return best;
    }

    /**
     * The choice at decision {@code at}.
     *
     * @throws IllegalArgumentException if there was nothing to choose there
     */
    public static Fork at(Recording recording, int at) {
        if (at < 0 || at >= recording.size()) {
            throw new IllegalArgumentException("no decision " + at);
        }
        Recording copy = new Recording(recording.table(), recording.decisions());
        Game game = copy.replay(at);
        List<Decision> choices = choices(game, copy.decisions().get(at));
        if (choices.size() < 2) {
            throw new IllegalArgumentException("nothing to choose at decision " + at);
        }
        List<Option> options = new ArrayList<>();
        for (Decision d : choices) {
            options.add(describe(copy, at, game, d, options.isEmpty()));
        }
        return new Fork(copy, at, game, options);
    }

    /** The different things the current player can do, the one really done first. */
    private static List<Decision> choices(Game game, Decision made) {
        List<Decision> all = new ArrayList<>();
        if (game.getPhase() == TurnPhase.ROLL) {
            return all;
        }
        all.add(made);
        if (made instanceof Decision.MovePiece m) {
            for (Move move : game.getLegalMoves()) {
                // pieces standing together that make the same move are one choice, not two
                boolean known = all.stream().map(Decision.MovePiece.class::cast)
                        .anyMatch(k -> k.from() == move.from() && k.to() == move.to());
                if (!known) {
                    all.add(Decision.MovePiece.of(move));
                }
            }
        } else if (made instanceof Decision.PickOpponent p) {
            for (Piece piece : game.getMovableOpponentPieces()) {
                boolean known = all.stream().map(Decision.PickOpponent.class::cast)
                        .anyMatch(k -> k.color() == piece.getColor() && stepsOf(game, k) == piece.getSteps());
                if (!known) {
                    all.add(Decision.PickOpponent.of(piece));
                }
            }
        } else if (made instanceof Decision.Answer a) {
            // the three wrong answers do the same thing, so there are two options: right and wrong
            int right = game.getPendingQuestion().correctAnswer();
            all.add(new Decision.Answer(a.chosen() == right ? (right + 1) % Question.ANSWERS : right));
        }
        return all;
    }

    private static int stepsOf(Game game, Decision.PickOpponent pick) {
        return find(game, new PieceId(pick.color(), pick.number())).getSteps();
    }

    private static Piece find(Game game, PieceId id) {
        return owner(game, id.color()).getPieces().stream().filter(p -> p.getNumber() == id.number()).findFirst()
                .orElseThrow();
    }

    private static Player owner(Game game, PlayerColor color) {
        return game.getPlayers().stream().filter(p -> p.getColor() == color).findFirst().orElseThrow();
    }

    private static Option describe(Recording recording, int at, Game game, Decision d, boolean played) {
        if (d instanceof Decision.MovePiece m) {
            PieceId id = new PieceId(m.color(), m.number());
            return new Option(d, moveText(recording, at, game, m), id, m.from(), m.to(), played);
        }
        if (d instanceof Decision.PickOpponent p) {
            int steps = stepsOf(game, p);
            return new Option(d, "Send " + owner(game, p.color()).getName() + "'s back",
                    new PieceId(p.color(), p.number()), steps, steps, played);
        }
        boolean right = game.getPendingQuestion().isCorrect(((Decision.Answer) d).chosen());
        return new Option(d, right ? "Answer right" : "Answer wrong", null, 0, 0, played);
    }

    private static String moveText(Recording recording, int at, Game game, Decision.MovePiece m) {
        Move move = m.find(game);
        if (move.leavesCastle()) {
            return "Bring a piece out";
        }
        if (game.reachesFinish(move)) {
            return "Bring a piece home";
        }
        Game after = recording.replay(at);
        m.applyTo(after);
        Piece taken = after.getLastCaptured();
        if (taken != null) {
            return "Take " + owner(after, taken.getColor()).getName() + "'s piece";
        }
        Square to = game.getBoard().squareAt(m.color(), m.to());
        String walk = move.steps() == 0 ? "Stay" : "Go " + move.steps();
        if (to == null) {
            return walk + "  ·  home lane";
        }
        return walk + switch (to.getType()) {
            case START, PROTECTED -> "  ·  safe";
            case QUESTION -> "  ·  question";
            case SURPRISE -> "  ·  surprise";
            default -> "";
        };
    }

    // ---- the choice ----------------------------------------------------------------------------------------------

    public int at() {
        return at;
    }

    public String player() {
        return player;
    }

    public PlayerColor color() {
        return color;
    }

    /** What had just happened, for example "Noa rolled 4". */
    public String situation() {
        return situation;
    }

    /** The place the chances are about: 1, or the next free place once somebody has finished. */
    public int place() {
        return placed + 1;
    }

    /** What the player could do; option 0 is what they did. */
    public List<Option> options() {
        return options;
    }

    // ---- futures -------------------------------------------------------------------------------------------------

    /**
     * Who takes the {@link #place()} in future {@code number} after {@code option}, or null if nobody did. The same
     * numbers always give the same future, and every option meets the same dice in it.
     */
    PlayerColor future(int option, int number) {
        long seed = mix(mix(recording.table().seed() + at) + number);
        ScriptedRandom rules = new ScriptedRandom(recording.table().seed());
        ScriptedRandom surprises = new ScriptedRandom(TableSetup.surpriseSeed(recording.table().seed()));
        Game game = recording.replay(at, Recording.FIXED_CLOCK, rules, surprises);
        rules.setSeed(seed);
        surprises.setSeed(mix(seed + 1));
        options.get(option).decision().applyTo(game);
        new Flight(game, new Random(mix(seed + 2))).until(place());
        return game.getStandings().size() < place() ? null : game.getStandings().get(placed).getColor();
    }

    /** Whether the player gets the place in future {@code number}, for every option. */
    boolean[] won(int number) {
        boolean[] won = new boolean[options.size()];
        for (int i = 0; i < won.length; i++) {
            won[i] = future(i, number) == color;
        }
        return won;
    }

    /** The odds after {@code futures} futures, worked out here and now. The screen uses {@link ForkRun}. */
    Odds estimate(int futures) {
        Odds odds = Odds.empty(options.size());
        for (int i = 0; i < futures; i++) {
            odds = odds.plus(won(i));
        }
        return odds;
    }

    /**
     * One whole other game: everything up to the choice, then {@code option}, then the quick judgement to the end. The
     * dice come from the game's own seed, so it is a recording like any other and can be replayed and forked again.
     */
    public Recording branch(int option) {
        Recording other = recording.prefix(at);
        other.add(options.get(option).decision());
        return Flight.finish(other, mix(recording.table().seed() + at));
    }

    /** Spreads neighbouring numbers over the whole range (the SplitMix64 step). */
    private static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
