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

    private DiceStrategy dice;
    private Board board;
    private int currentIndex;
    private TurnPhase phase = TurnPhase.ROLL;
    private DiceRoll lastRoll;
    private List<Move> legalMoves = List.of();
    private TurnOutcome outcome;
    private int sixesInRow;
    private final List<Player> standings = new ArrayList<>();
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
        this.dice = DiceStrategy.forDifficulty(difficulty, new StepDie(random), random);
    }

    /**
     * Lets tests decide what the step die shows (NFR-10). The level's dice rule stays the same: on Medium and Hard
     * the multiplier die is still rolled at random. Use {@link #setDice} to fix both dice.
     */
    public void setStepDie(Die die) {
        this.dice = DiceStrategy.forDifficulty(difficulty, die, random);
    }

    /** Replaces the dice rule, e.g. with fixed dice in a test. */
    public void setDice(DiceStrategy dice) {
        this.dice = dice;
    }

    /** The dice rule for this game's level. */
    public DiceStrategy getDice() {
        return dice;
    }

    /**
     * Builds a new board (protected squares are drawn again every game), puts every piece in its castle,
     * gives the first turn to the first player and starts the clock.
     */
    public void start() {
        start(BoardFactory.create(difficulty, random));
    }

    /** Same as {@link #start()} on a given board. Tests use it to try the Medium and Hard dice on a known board. */
    void start(Board board) {
        this.board = board;
        players.forEach(Player::reset);
        standings.clear();
        currentIndex = 0;
        phase = TurnPhase.ROLL;
        lastRoll = null;
        legalMoves = List.of();
        outcome = null;
        sixesInRow = 0;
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

    /** What the last roll or move led to. Null before the first roll. */
    public TurnOutcome getOutcome() {
        return outcome;
    }

    /** Moves the current player can choose from after rolling. Empty while waiting for a roll. */
    public List<Move> getLegalMoves() {
        return legalMoves;
    }

    /**
     * Rolls the level's dice for the current player (FR-08, FR-09). A third 6 in a row on the step die doesn't
     * count and ends the turn, whatever the multiplier die shows (FR-11). If the roll gives a legal move the player
     * has to make one (FR-14). With no legal move the turn goes on (FR-13), except after a 6, which always gives
     * another roll (FR-11), also when a multiplier of 1 leaves 0 steps to walk.
     */
    public DiceRoll roll(Player player) {
        if (!canRoll(player)) {
            throw new IllegalStateException(player + " can't roll now");
        }
        lastRoll = dice.roll();
        if (lastRoll.isSix() && ++sixesInRow == 3) {
            outcome = TurnOutcome.THIRD_SIX;
            passTurn();
            return lastRoll;
        }
        legalMoves = List.copyOf(findMoves(player, lastRoll));
        if (legalMoves.isEmpty()) {
            if (lastRoll.isSix()) {
                outcome = TurnOutcome.ROLL_AGAIN;
                phase = TurnPhase.ROLL;
            } else {
                outcome = TurnOutcome.NO_MOVE;
                passTurn();
            }
        } else {
            outcome = TurnOutcome.MUST_MOVE;
            phase = TurnPhase.MOVE;
        }
        return lastRoll;
    }

    /** True if this move takes the piece into the finish. */
    public boolean reachesFinish(Move move) {
        return !move.leavesCastle() && move.to() == board.stepsToFinish(move.piece().getColor());
    }

    /**
     * Makes one of the moves from {@link #getLegalMoves()}. A piece that reaches the finish stays there for
     * good (FR-24). Only a 6 gives another roll, not reaching the finish (FR-11, FR-12), and a player whose
     * last piece just got home doesn't roll again.
     */
    public void move(Player player, Move move) {
        if (!canMove(player)) {
            throw new IllegalStateException(player + " can't move now");
        }
        if (!legalMoves.contains(move)) {
            throw new IllegalArgumentException(move + " is not a legal move for this roll");
        }
        if (move.leavesCastle()) {
            move.piece().enterBoard();
        } else {
            move.piece().moveTo(move.to());
            if (reachesFinish(move)) {
                move.piece().reachHome();
            }
        }
        legalMoves = List.of();
        if (player.isFinished() && player.getPlace() == 0) {
            finish(player);
            return;
        }
        if (lastRoll.isSix()) {
            outcome = TurnOutcome.ROLL_AGAIN;
            phase = TurnPhase.ROLL;
        } else {
            outcome = TurnOutcome.MOVED;
            passTurn();
        }
    }

    /**
     * The player's fourth piece just got home: they take the next free place and get no more turns (FR-38).
     * Once only one player is left, that player takes the last place and the game ends (FR-39).
     */
    private void finish(Player player) {
        place(player);
        List<Player> left = players.stream().filter(p -> p.getPlace() == 0).toList();
        if (left.size() <= 1) {
            left.forEach(this::place);
            stop();
            outcome = TurnOutcome.GAME_OVER;
        } else {
            outcome = TurnOutcome.PLAYER_FINISHED;
            passTurn();
        }
    }

    private void place(Player player) {
        standings.add(player);
        player.setPlace(standings.size());
    }

    /** Players who have a place so far, best first. Everyone is in it once the game is over. */
    public List<Player> getStandings() {
        return Collections.unmodifiableList(standings);
    }

    /** The final result, or null while the game is still going. */
    public GameResult getResult() {
        if (!isOver() || standings.size() != players.size()) {
            return null;
        }
        return new GameResult(difficulty, endTime, getElapsed(), standings);
    }

    /**
     * Every legal move for this roll, and only those (FR-16), one piece per roll (FR-15). A piece in the castle
     * can come out when the step die shows 6, whatever the multiplier die shows, even if the roll is worth 0
     * steps (FR-10). A piece on the track walks the whole roll; a piece already in its home lane walks the step
     * die only (FR-22). So on one roll the player may be offered a castle exit, a track move and a lane move.
     */
    private List<Move> findMoves(Player player, DiceRoll roll) {
        List<Move> moves = new ArrayList<>();
        for (Piece piece : player.getPieces()) {
            if (piece.isInCastle() && roll.isSix()) {
                moves.add(Move.leaveCastle(piece));
            } else if (piece.isOnBoard()) {
                Move walk = walk(piece, stepsFor(piece, roll));
                if (walk != null) {
                    moves.add(walk);
                }
            }
        }
        return moves;
    }

    /**
     * How far a piece on the board may walk with this roll. In its home lane only the step die counts (FR-22);
     * anywhere else the multiplied roll does (FR-09). Where the piece stands before the move decides, so a piece
     * that walks from the track into its lane uses the whole roll and carries on in the lane (FR-17).
     */
    private int stepsFor(Piece piece, DiceRoll roll) {
        return board.isInLane(piece.getColor(), piece.getSteps()) ? roll.step() : roll.steps();
    }

    /** Whether a legal move brings a piece out of the castle, walks it along the track, or walks it in its lane. */
    public Move.Kind kindOf(Move move) {
        if (move.leavesCastle()) {
            return Move.Kind.LEAVE_CASTLE;
        }
        return board.isInLane(move.piece().getColor(), move.from()) ? Move.Kind.HOME_LANE : Move.Kind.TRACK;
    }

    /**
     * Clockwise along the track; at its own arrow the piece turns into its lane and keeps going with the
     * steps it has left (FR-17). The board's step numbering already does the turn. Every square on the way
     * is checked before the move is offered (FR-16). The finish takes the exact number; a roll that would
     * go past it is no move for this piece (FR-23).
     */
    private Move walk(Piece piece, int steps) {
        int from = piece.getSteps();
        int to = from + steps;
        if (steps <= 0 || to > board.stepsToFinish(piece.getColor())) {
            return null;
        }
        for (Cell cell : board.path(piece.getColor(), from, to)) {
            if (cell == null) {
                return null;
            }
        }
        return new Move(piece, from, to);
    }

    /**
     * The next player in entry order who still has pieces to bring home gets to roll.
     * Players who finished are skipped (FR-38). If nobody else is left, the turn stays where it is.
     */
    private void passTurn() {
        for (int i = 1; i <= players.size(); i++) {
            int next = (currentIndex + i) % players.size();
            if (!players.get(next).isFinished()) {
                currentIndex = next;
                break;
            }
        }
        phase = TurnPhase.ROLL;
        legalMoves = List.of();
        sixesInRow = 0;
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
