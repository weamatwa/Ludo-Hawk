package Controller.record;

import Model.Difficulty;
import Model.Game;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.SurpriseSource;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything a game starts from: the seed, the level, who sits where, and the question bank as it was read when the
 * game started (answer 53). {@code lobby} is the rank number of a ranked game's lobby, or {@link #NO_LOBBY}. With the same table and the same decisions the game always plays out the same way.
 */
public record TableSetup(long seed, Difficulty difficulty, List<Seat> seats, List<Question> questions, Mode mode,
                         List<Seat> fallen, int lobby) {

    /** The lobby of a game that is not ranked. */
    public static final int NO_LOBBY = -1;

    /** One player at the table. */
    public record Seat(String name, PlayerColor color) { }

    public TableSetup {
        seats = List.copyOf(seats);
        questions = List.copyOf(questions);
        fallen = List.copyOf(fallen);
    }

    /** A table for the classic game. */
    public TableSetup(long seed, Difficulty difficulty, List<Seat> seats, List<Question> questions) {
        this(seed, difficulty, seats, questions, Mode.CLASSIC);
    }

    /** A table where nobody is out yet; {@code fallen} are those a knockout has already sent home, first out first. */
    public TableSetup(long seed, Difficulty difficulty, List<Seat> seats, List<Question> questions, Mode mode) {
        this(seed, difficulty, seats, questions, mode, List.of());
    }

    /** A table that is not ranked. */
    public TableSetup(long seed, Difficulty difficulty, List<Seat> seats, List<Question> questions, Mode mode,
                      List<Seat> fallen) {
        this(seed, difficulty, seats, questions, mode, fallen, NO_LOBBY);
    }

    /** The table of a ranked game: a classic game for four players, or two against two. */
    public static TableSetup ranked(long seed, Difficulty difficulty, List<Seat> seats, List<Question> questions,
                                    boolean duo, int lobby) {
        return new TableSetup(seed, difficulty, seats, questions, duo ? Mode.TEAMS : Mode.CLASSIC, List.of(), lobby);
    }

    public boolean isRanked() {
        return lobby != NO_LOBBY;
    }

    /** The name of the kind of game: "Classic", "2v2", "Ranked Solo". */
    public String title() {
        return !isRanked() ? mode.title() : mode == Mode.TEAMS ? "Ranked Duo" : "Ranked Solo";
    }

    /** The seed of the surprise draws: a sequence of its own, so drawing a surprise never shifts the dice. */
    public static long surpriseSeed(long seed) {
        return seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
    }

    /** A new, started game on this table, with fresh seeded random sources. */
    public Game newGame(Clock clock) {
        return newGame(clock, new ScriptedRandom(seed), new ScriptedRandom(surpriseSeed(seed)));
    }

    /** A new, started game drawing from the given sources (analysis copies force some of their draws). */
    public Game newGame(Clock clock, ScriptedRandom rules, ScriptedRandom surprises) {
        List<Player> players = new ArrayList<>();
        for (Seat seat : seats) {
            players.add(new Player(seat.name(), seat.color()));
        }
        Game game = new Game(difficulty, players, clock, rules);
        game.useQuestions(questions);
        game.useSurprises(SurpriseSource.random(surprises));
        game.start();
        return game;
    }
}
