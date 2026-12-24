package Controller.record;

import Model.Game;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A game as a seed plus every decision (the Flight Recorder, Memento pattern). Replaying the decisions on a game built
 * from the same table reproduces the game exactly; save and resume, the replay theatre and Hawk Vision rely on it.
 */
public final class Recording {

    /** The clock replays and analysis copies use. Time never decides anything in the rules. */
    public static final Clock FIXED_CLOCK = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);

    private final TableSetup table;
    private final List<Decision> decisions = new ArrayList<>();

    public Recording(TableSetup table) {
        this.table = table;
    }

    public Recording(TableSetup table, List<Decision> decisions) {
        this(table);
        this.decisions.addAll(decisions);
    }

    public TableSetup table() {
        return table;
    }

    public List<Decision> decisions() {
        return Collections.unmodifiableList(decisions);
    }

    public int size() {
        return decisions.size();
    }

    public void add(Decision decision) {
        decisions.add(decision);
    }

    /** The game after the first {@code count} decisions, on a fixed clock. */
    public Game replay(int count) {
        return replay(count, FIXED_CLOCK, new ScriptedRandom(table.seed()),
                new ScriptedRandom(TableSetup.surpriseSeed(table.seed())));
    }

    /** The game after every decision. */
    public Game replay() {
        return replay(decisions.size());
    }

    /** The game after the first {@code count} decisions, built with the given clock and random sources. */
    public Game replay(int count, Clock clock, ScriptedRandom rules, ScriptedRandom surprises) {
        Game game = table.newGame(clock, rules, surprises);
        for (int i = 0; i < count; i++) {
            decisions.get(i).applyTo(game);
        }
        if (!game.isOver() && table.mode().decided(game)) {
            game.stop();
        }
        return game;
    }

    /** A copy holding the first {@code count} decisions. */
    public Recording prefix(int count) {
        return new Recording(table, decisions.subList(0, count));
    }
}
