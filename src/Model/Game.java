package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
    private Piece lastCaptured;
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
        lastCaptured = null;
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
     * The piece the last move sent back to its castle, or null if it ate nothing. A move made with
     * {@link #move} or {@link #moveBackward} sets it.
     */
    public Piece getLastCaptured() {
        return lastCaptured;
    }

    /**
     * Makes one of the moves from {@link #getLegalMoves()}. A piece that reaches the finish stays there for
     * good (FR-24). A piece that lands on a lone opponent piece eats it (FR-18). Only a 6 gives another roll,
     * not eating a piece or reaching the finish (FR-11, FR-12), and a player whose last piece just got home
     * doesn't roll again.
     */
    public void move(Player player, Move move) {
        if (!canMove(player)) {
            throw new IllegalStateException(player + " can't move now");
        }
        if (!legalMoves.contains(move)) {
            throw new IllegalArgumentException(move + " is not a legal move for this roll");
        }
        lastCaptured = null;
        if (move.leavesCastle()) {
            move.piece().enterBoard();
        } else {
            land(move.piece(), move.to());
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
     * steps (FR-10), unless an opponent's double block stands on its start square (FR-20). A piece on the track
     * walks the whole roll; a piece already in its home lane walks the step die only (FR-22). So on one roll the
     * player may be offered a castle exit, a track move and a lane move. The board's step numbering turns a piece
     * into the next ring or its lane at its own arrows, with the steps it has left (FR-17). The finish takes the
     * exact number; a roll that would go past it is no move for that piece (FR-23).
     * <p>
     * A piece whose way is cut by an opponent's double block may stop on the square before it, but only when no
     * piece can make a whole move, a castle exit included (FR-21, answers 70 and 87). If none of them can do
     * even that, there is no move and the turn goes on as usual (FR-13).
     */
    private List<Move> findMoves(Player player, DiceRoll roll) {
        List<Move> whole = new ArrayList<>();
        List<Move> stopShort = new ArrayList<>();
        for (Piece piece : player.getPieces()) {
            if (piece.isInCastle() && roll.isSix()) {
                if (!isBlockedFor(piece.getColor(), board.getStartSquare(piece.getColor()))) {
                    whole.add(Move.leaveCastle(piece));
                }
            } else if (piece.isOnBoard()) {
                int from = piece.getSteps();
                int to = from + stepsFor(piece, roll);
                if (to == from || to > board.stepsToFinish(piece.getColor())) {
                    continue;
                }
                int block = firstBlock(piece.getColor(), from, to);
                if (block < 0) {
                    whole.add(new Move(piece, from, to));
                } else if (block - 1 > from) {
                    stopShort.add(new Move(piece, from, block - 1));
                }
            }
        }
        return whole.isEmpty() ? stopShort : whole;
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
     * Walks a piece back along its own way (FR-26), for the question and surprise squares. It never goes back past
     * its start square: with too few squares left it stops on the start square and stays out of the castle
     * (answers 26, 50 and 66). An opponent's double block stops it on the square before the block (FR-20, answers
     * 5 and 46), and where it lands it eats a lone opponent piece like any other move (FR-18, answers 30 and 84).
     * <p>
     * Goes back by steps, so on Medium and Hard a piece walks back out to the ring it came from. A piece in its
     * home lane is never sent back: the lane has no question or surprise squares (answers 42 and 60), so asking for
     * it is refused.
     * <p>
     * Call it after {@link #move} has made the move that landed the piece on the square, never between
     * {@link #roll} and {@link #move}: the moves offered for that roll were worked out from where the pieces stood,
     * so moving a piece back then would leave them wrong, and it is refused.
     *
     * @return the move made, or null when the piece couldn't go back even one square (it stood on its start square,
     *     or right after a block). Null is no move, so it mustn't set off the square the piece stands on (FR-25).
     *     The turn isn't changed: the caller goes on with it.
     * @throws IllegalStateException if the game hasn't started, a roll's moves are still waiting to be made, or the
     *     piece is in its castle, home, or in its home lane
     */
    public Move moveBackward(Piece piece, int steps) {
        if (!isStarted()) {
            throw new IllegalStateException("the game hasn't started");
        }
        if (!legalMoves.isEmpty()) {
            throw new IllegalStateException("make one of the moves for this roll first");
        }
        if (players.stream().noneMatch(p -> p.getPieces().contains(piece))) {
            throw new IllegalArgumentException(piece + " isn't a piece of this game");
        }
        if (!piece.isOnBoard()) {
            throw new IllegalStateException(piece + " is not on the board");
        }
        if (board.isInLane(piece.getColor(), piece.getSteps())) {
            throw new IllegalStateException(piece + " is in its home lane, which it never leaves (answers 42, 60)");
        }
        if (steps < 0) {
            throw new IllegalArgumentException("steps back can't be negative: " + steps);
        }
        lastCaptured = null;
        int from = piece.getSteps();
        int to = Math.max(0, from - steps);
        int block = firstBlock(piece.getColor(), from, to);
        if (block >= 0) {
            to = block + 1;
        }
        if (to == from) {
            return null;
        }
        land(piece, to);
        return new Move(piece, from, to);
    }

    /**
     * Puts a piece on step {@code to} of its way. On a square that isn't protected it eats a lone opponent piece,
     * which goes back to its castle (FR-18, answer 41). Start, protected and surprise squares are protected, so
     * there pieces of different players just stand together (FR-19, answers 54 and 80). A question square isn't
     * protected, and another color's arrow is a normal square (answer 104). The home lane belongs to one color.
     */
    private void land(Piece piece, int to) {
        piece.moveTo(to);
        Square square = board.squareAt(piece.getColor(), to);
        if (square == null || square.getType().isSafe()) {
            return;
        }
        List<Piece> opponents = piecesOn(square).stream().filter(p -> p.getColor() != piece.getColor()).toList();
        if (opponents.size() == 1) {
            lastCaptured = opponents.get(0);
            lastCaptured.sendToCastle();
        }
    }

    /**
     * The first step between {@code from} and {@code to} (not {@code from} itself, {@code to} included) where an
     * opponent's double block stands, walking forward or back; -1 if the way is clear. Only track squares can hold
     * a block of another color: the home lane is the piece's own (answer 32).
     */
    private int firstBlock(PlayerColor color, int from, int to) {
        int direction = Integer.signum(to - from);
        for (int s = from + direction; direction != 0 && s != to + direction; s += direction) {
            Square square = board.squareAt(color, s);
            if (square != null && isBlockedFor(color, square)) {
                return s;
            }
        }
        return -1;
    }

    /**
     * Whether a piece of {@code color} may not pass or land on this square: two or more pieces of one other player
     * stand on it, a double block (FR-20, answers 29 and 35). It can be on any kind of square. A player's own block
     * doesn't stop its own pieces (answers 19 and 90). Worked out from where the pieces are, so a block is gone as
     * soon as fewer than two pieces are left on the square.
     */
    boolean isBlockedFor(PlayerColor color, Square square) {
        Map<PlayerColor, Integer> count = new EnumMap<>(PlayerColor.class);
        for (Piece p : piecesOn(square)) {
            if (p.getColor() != color && count.merge(p.getColor(), 1, Integer::sum) >= 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every piece standing on this track square right now, of any player. Pieces in a home lane aren't on a track
     * square, so a null square has nobody on it.
     */
    public List<Piece> piecesOn(Square square) {
        List<Piece> on = new ArrayList<>();
        if (square == null) {
            return on;
        }
        for (Player player : players) {
            for (Piece p : player.getPieces()) {
                if (p.isOnBoard() && board.squareAt(p.getColor(), p.getSteps()) == square) {
                    on.add(p);
                }
            }
        }
        return on;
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
