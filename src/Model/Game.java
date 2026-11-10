package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One game session. Turn order is the order the players were entered in (FR-03).
 * The clock is injectable so tests can control time.
 */
public class Game {

    private final Difficulty difficulty;
    private final List<Player> players;
    private final Clock clock;

    private int currentIndex;
    private Instant startTime;
    private Instant endTime;

    public Game(Difficulty difficulty, List<Player> players) {
        this(difficulty, players, Clock.systemDefaultZone());
    }

    public Game(Difficulty difficulty, List<Player> players, Clock clock) {
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty is required");
        }
        if (players.size() < GameSetup.MIN_PLAYERS || players.size() > GameSetup.MAX_PLAYERS) {
            throw new IllegalArgumentException("a game needs 2 to 4 players, got " + players.size());
        }
        this.difficulty = difficulty;
        this.players = new ArrayList<>(players);
        this.clock = clock;
    }

    /** Puts every piece in its castle, gives the first turn to the first player and starts the clock. */
    public void start() {
        players.forEach(Player::reset);
        currentIndex = 0;
        startTime = clock.instant();
        endTime = null;
    }

    /** Stops the clock. Called once the game is over. */
    public void stop() {
        if (endTime == null) {
            endTime = clock.instant();
        }
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public List<Player> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public Player getCurrentPlayer() {
        return players.get(currentIndex);
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public boolean isStarted() {
        return startTime != null;
    }

    public boolean isOver() {
        return endTime != null;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    /** Time since start, frozen once the game is stopped. */
    public Duration getElapsed() {
        if (startTime == null) {
            return Duration.ZERO;
        }
        Instant until = endTime != null ? endTime : clock.instant();
        return Duration.between(startTime, until);
    }
}
