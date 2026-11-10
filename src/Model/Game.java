package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * One game session. Turn order is the order the players were entered in (FR-03).
 * The clock and the random source are injectable so tests can control time and the board.
 */
public class Game {

    private final Difficulty difficulty;
    private final List<Player> players;
    private final Clock clock;
    private final Random random;

    private Die stepDie;
    private Board board;
    private int currentIndex;
    private TurnPhase phase = TurnPhase.ROLL;
    private DiceRoll lastRoll;
    private Instant startTime;
    private Instant endTime;

    public Game(Difficulty difficulty, List<Player> players) {
        this(difficulty, players, Clock.systemDefaultZone());
    }

    public Game(Difficulty difficulty, List<Player> players, Clock clock) {
        this(difficulty, players, clock, new Random());
    }

    public Game(Difficulty difficulty, List<Player> players, Clock clock, Random random) {
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty is required");
        }
        if (players.size() < GameSetup.MIN_PLAYERS || players.size() > GameSetup.MAX_PLAYERS) {
            throw new IllegalArgumentException("a game needs 2 to 4 players, got " + players.size());
        }
        this.difficulty = difficulty;
        this.players = new ArrayList<>(players);
        this.clock = clock;
        this.random = random;
        this.stepDie = new StepDie(random);
    }

    /** Lets tests decide what the die shows. */
    void setStepDie(Die die) {
        this.stepDie = die;
    }

    /**
     * Builds a new board (protected squares are drawn again every game), puts every piece in its castle,
     * gives the first turn to the first player and starts the clock.
     */
    public void start() {
        board = BoardFactory.create(difficulty, random);
        players.forEach(Player::reset);
        currentIndex = 0;
        phase = TurnPhase.ROLL;
        lastRoll = null;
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

    /** Null until the game is started. */
    public Board getBoard() {
        return board;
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

    public TurnPhase getPhase() {
        return phase;
    }

    /** Null until the first roll. */
    public DiceRoll getLastRoll() {
        return lastRoll;
    }

    /** Only the player whose turn it is may roll, and only once per move (FR-07). */
    public boolean canRoll(Player player) {
        return isRunning() && player == getCurrentPlayer() && phase == TurnPhase.ROLL;
    }

    /** Only the player whose turn it is may pick a piece, and only after rolling (FR-07). */
    public boolean canMove(Player player) {
        return isRunning() && player == getCurrentPlayer() && phase == TurnPhase.MOVE;
    }

    /** Rolls the step die for the current player. On the easy level this is the only die (FR-08). */
    public DiceRoll roll(Player player) {
        if (!canRoll(player)) {
            throw new IllegalStateException(player + " can't roll now");
        }
        lastRoll = new DiceRoll(stepDie.roll());
        phase = TurnPhase.MOVE;
        return lastRoll;
    }

    /**
     * Ends the current turn: the next player in entry order who still has pieces to bring home gets to roll.
     * Players who finished are skipped (FR-38). If nobody else is left, the turn stays where it is.
     */
    public void endTurn() {
        if (!isRunning()) {
            throw new IllegalStateException("game is not running");
        }
        for (int i = 1; i <= players.size(); i++) {
            int next = (currentIndex + i) % players.size();
            if (!players.get(next).isFinished()) {
                currentIndex = next;
                break;
            }
        }
        phase = TurnPhase.ROLL;
    }

    private boolean isRunning() {
        return isStarted() && !isOver();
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
