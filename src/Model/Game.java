package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * One game session. Turn order is the order the players were entered in (FR-03).
 * The clock and the random source are injectable so tests can control time and the board.
 * <p>
 * The game is the subject of the Observer pattern (T2.10): {@link GameListener}s registered with
 * {@link #addListener} are told about every roll, move, capture, question, answer, surprise, piece home, finished
 * player and turn change as a {@link GameEvent}. Events are collected while an action ({@link #roll}, {@link #move},
 * {@link #answer}, {@link #takeSurprise}, {@link #moveOpponentBack}, {@link #moveBackward}) runs and sent when it is
 * done, in the order things happened, so a listener always reads the game in its new state.
 */
public class Game {

    /**
     * Open question for the course staff (D5): when a player gets {@link Surprise#LOSE_TURN} after a 6, the roll again
     * is cancelled (FR-36). Whether the next regular turn is lost too isn't confirmed. Until it is, it isn't lost.
     * Used only by {@link LoseTurnAfterSix#CANCEL_EXTRA_ROLL}.
     */
    private static final boolean LOSES_NEXT_TURN_AFTER_SIX = false;

    /**
     * What {@link Surprise#LOSE_TURN} does after a 6 (D5). The staff's answers 57 and 95 (ANSWERS.xlsx, Sheet1 B57 and
     * B95) and FR-36 say the extra roll is cancelled: {@link #CANCEL_EXTRA_ROLL}. The team had chosen
     * {@link #KEEP_EXTRA_ROLL} on 17.12.2026 and went back to the staff's answer on 18.12.2026, so
     * {@link #LOSE_TURN_AFTER_SIX} is {@link #CANCEL_EXTRA_ROLL} again. The tests set the rule of one game with
     * {@link #setLoseTurnAfterSix}, so both readings stay tested.
     */
    enum LoseTurnAfterSix {
        /** The extra roll for the 6 is lost; the next regular turn is lost only if {@link #LOSES_NEXT_TURN_AFTER_SIX}. */
        CANCEL_EXTRA_ROLL,
        /** The player still takes the extra roll for the 6, then misses their next regular turn once. */
        KEEP_EXTRA_ROLL
    }

    /** The rule for D5: the staff's answers 57 and 95 (18.12.2026), see {@link LoseTurnAfterSix}. */
    static final LoseTurnAfterSix LOSE_TURN_AFTER_SIX = LoseTurnAfterSix.CANCEL_EXTRA_ROLL;

    /**
     * Open question for the course staff (D2): a 6 brought the piece to {@link Surprise#ULTRA_BOOST_ROLL}, and the
     * surprise's roll isn't a 6. Whether the roll again from the first 6 is still owed isn't confirmed. Until it is,
     * the player keeps it.
     */
    private static final boolean KEEPS_EXTRA_ROLL_AFTER_ULTRA_BOOST = true;

    private final Difficulty difficulty;
    private final List<Player> players;
    private final Clock clock;
    private final Random random;

    private DiceStrategy dice;
    private Die ultraBoostDie;
    /** The next roll is the one from the UltraBoost surprise (FR-37). */
    private boolean ultraBoostNext;
    private Board board;
    private int currentIndex;
    private TurnPhase phase = TurnPhase.ROLL;
    private DiceRoll lastRoll;
    private List<Move> legalMoves = List.of();
    private TurnOutcome outcome;
    private int sixesInRow;
    /** The player gets another roll once this move is done, because of a 6 (FR-11). */
    private boolean extraRoll;
    /** Players who lose their next turn. A set, so the penalty never adds up (FR-36, answer 43). */
    private final Set<Player> losingTurn = new HashSet<>();
    /** What losing a turn after a 6 means in this game (D5); the team's choice unless a test sets another. */
    private LoseTurnAfterSix loseTurnAfterSix = LOSE_TURN_AFTER_SIX;
    private Piece lastCaptured;
    private final List<Player> standings = new ArrayList<>();
    private Instant startTime;
    private Instant endTime;
    /** Game time counted so far, and the clock reading it was counted up to (see {@link #countTime()}). */
    private Duration counted = Duration.ZERO;
    private Instant countedUntil;
    private boolean clockHeld;

    /** The question bank this game asks from, read once when the game starts (answer 53). */
    private List<Question> questions = List.of();
    private Question pendingQuestion;
    private Piece questionPiece;
    private Difficulty missingQuestionLevel;

    /** Null while this game's surprise squares do nothing. */
    private SurpriseSource surprises;
    private Surprise pendingSurprise;
    private Piece surprisePiece;

    /**
     * D1, the team's decision of 17.12.2026: a piece pushed onto a question or surprise square by another player's
     * surprise sets the square off, and the piece's owner plays it (answers 29, 63 and 68: a piece that arrives on a
     * square with an action sets it off however it got there). While the owner plays it they are the acting player,
     * though the turn stays with {@link #getCurrentPlayer()}; their surprise may push another piece, so this is a stack.
     * Each entry keeps the roll state of the player who acts again once the owner is done.
     */
    private final Deque<ForcedTurn> forced = new ArrayDeque<>();

    /** The owner of a pushed piece plays its square; {@code resume} acts again afterwards with its roll state. */
    private record ForcedTurn(Player owner, Player resume, boolean extraRoll, int sixesInRow) {
    }

    /** The observers (T2.10). A copy-on-write list, so a listener may add or remove listeners while being told. */
    private final CopyOnWriteArrayList<GameListener> listeners = new CopyOnWriteArrayList<>();
    /** Events of the action now running, sent when it is done. */
    private final List<GameEvent> pending = new ArrayList<>();
    /** How many actions are running inside each other (an answer moves a piece back with {@link #moveBackward}). */
    private int depth;
    /** True while events are being sent, so an action a listener starts sends its events after the current ones. */
    private boolean sending;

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
        this.ultraBoostDie = new FairDie(UltraBoostDice.FACES, random);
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

    /** Lets tests decide what the UltraBoost die shows in the surprise's roll (NFR-10). */
    void setUltraBoostDie(Die die) {
        this.ultraBoostDie = die;
    }

    /** The dice rule for this game's level. */
    public DiceStrategy getDice() {
        return dice;
    }

    /**
     * The dice the next roll uses: the level's own, or the step die and the UltraBoost die when the UltraBoost
     * surprise gave the roll (FR-37). The level's dice are back for the roll after it.
     */
    public DiceStrategy getNextDice() {
        return ultraBoostNext ? new UltraBoostDice(dice.stepDie(), ultraBoostDie) : dice;
    }

    /**
     * The questions this game's question squares ask from (FR-27, FR-28). Only valid questions are kept. Changes made
     * to the bank later only reach the next game (answer 53), so the game keeps its own copy.
     */
    public void useQuestions(List<Question> bank) {
        this.questions = bank.stream().filter(q -> q != null && q.isValid()).toList();
    }

    /** The questions this game asks from. */
    public List<Question> getQuestions() {
        return questions;
    }

    /**
     * Where this game's surprise squares get their surprises from (FR-33). Without a source, landing on a surprise
     * square does nothing and the turn goes on.
     */
    public void useSurprises(SurpriseSource source) {
        this.surprises = source;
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
        forced.clear();
        currentIndex = 0;
        phase = TurnPhase.ROLL;
        lastRoll = null;
        legalMoves = List.of();
        outcome = null;
        sixesInRow = 0;
        extraRoll = false;
        ultraBoostNext = false;
        losingTurn.clear();
        lastCaptured = null;
        clearQuestion();
        clearSurprise();
        missingQuestionLevel = null;
        pending.clear();
        startTime = clock.instant();
        endTime = null;
        counted = Duration.ZERO;
        countedUntil = startTime;
    }

    /**
     * Registers an observer. Adding the same listener twice changes nothing, so no event is ever delivered to it twice.
     *
     * @return true if it was added, false if it was already registered
     */
    public boolean addListener(GameListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("listener is required");
        }
        return listeners.addIfAbsent(listener);
    }

    /**
     * Unregisters an observer. It gets no further event, from the next one on, also while an action's events are
     * being sent.
     *
     * @return true if it was registered
     */
    public boolean removeListener(GameListener listener) {
        return listeners.remove(listener);
    }

    /** The registered observers, in the order they were added. */
    public List<GameListener> getListeners() {
        return List.copyOf(listeners);
    }

    /**
     * Runs one action and then sends the events it caused. If the action throws, its events are dropped; the public
     * methods check an action is allowed before anything changes, so a refused action changes and sends nothing.
     */
    private <T> T action(Supplier<T> body) {
        depth++;
        boolean done = false;
        try {
            T result = body.get();
            done = true;
            return result;
        } finally {
            if (--depth == 0) {
                if (done) {
                    send();
                } else {
                    pending.clear();
                }
            }
        }
    }

    /**
     * Tells every listener every waiting event, in order. A listener that throws does not stop the others: the event
     * still reaches the listeners after it, and the events after it still reach everyone (D4). Once everything is
     * sent, the first exception is thrown on to the caller, with any later ones added to it as suppressed.
     */
    private void send() {
        if (sending) {
            return;
        }
        sending = true;
        RuntimeException failure = null;
        try {
            while (!pending.isEmpty()) {
                List<GameEvent> batch = List.copyOf(pending);
                pending.clear();
                for (GameEvent event : batch) {
                    for (GameListener listener : listeners) {
                        try {
                            listener.gameChanged(event);
                        } catch (RuntimeException e) {
                            if (failure == null) {
                                failure = e;
                            } else if (failure != e) {
                                failure.addSuppressed(e);
                            }
                        }
                    }
                }
            }
        } finally {
            sending = false;
            pending.clear();
        }
        if (failure != null) {
            throw failure;
        }
    }

    /** The player whose piece this is. */
    private Player ownerOf(Piece piece) {
        for (Player p : players) {
            if (p.getColor() == piece.getColor()) {
                return p;
            }
        }
        throw new IllegalArgumentException(piece + " isn't a piece of this game");
    }

    /** Holds the clock during a break, or lets it go on. The time of the break isn't part of the game. */
    public void holdClock(boolean on) {
        if (isRunning()) {
            countTime(); // up to here by the old rule
        }
        clockHeld = on;
    }

    /** Stops the clock. Called once the game is over. */
    public void stop() {
        if (endTime == null) {
            endTime = startTime == null ? clock.instant() : countTime();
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

    /**
     * Who acts now: the player whose turn it is, or, while a pushed piece's square is being played, that piece's owner
     * (D1). Rolling, moving, answering and taking a surprise are for this player.
     */
    public Player getActingPlayer() {
        return forced.isEmpty() ? getCurrentPlayer() : forced.peek().owner();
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
        return isRunning() && player == getActingPlayer() && phase == TurnPhase.ROLL;
    }

    /** Only the player whose turn it is may pick a piece, and only after rolling (FR-07). */
    public boolean canMove(Player player) {
        return isRunning() && player == getActingPlayer() && phase == TurnPhase.MOVE;
    }

    /** Only the player whose piece landed on a question square may answer it, and only while it waits (FR-30). */
    public boolean canAnswer(Player player) {
        return isRunning() && player == getActingPlayer() && phase == TurnPhase.ANSWER;
    }

    /** The question the current player has to answer now, or null when no question is waiting. */
    public Question getPendingQuestion() {
        return pendingQuestion;
    }

    /** The piece standing on the question square whose question is waiting, or null. */
    public Piece getQuestionPiece() {
        return questionPiece;
    }

    /** Only the player whose piece landed on a surprise square may take the surprise, and only while it waits (FR-33). */
    public boolean canTakeSurprise(Player player) {
        return isRunning() && player == getActingPlayer() && phase == TurnPhase.SURPRISE;
    }

    /** The surprise the current player has to take now, or null when none is waiting. */
    public Surprise getPendingSurprise() {
        return pendingSurprise;
    }

    /** The piece standing on the surprise square whose surprise is waiting, or null. */
    public Piece getSurprisePiece() {
        return surprisePiece;
    }

    /**
     * The level of the question square the last move landed on when the bank had no question of that level, or null.
     * The piece then just stays where it is and the turn goes on (FR-32); the screen shows an error.
     */
    public Difficulty getMissingQuestionLevel() {
        return missingQuestionLevel;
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
     * Rolls {@link #getNextDice()} for the current player (FR-08, FR-09, FR-37). A third 6 in a row on the step die doesn't
     * count and ends the turn, whatever the multiplier die shows (FR-11). If the roll gives a legal move the player
     * has to make one (FR-14). With no legal move the turn goes on (FR-13), except after a 6, which always gives
     * another roll (FR-11), also when a multiplier of 1 leaves 0 steps to walk. The UltraBoost surprise's roll isn't
     * part of the 6s in a row: it neither counts nor starts the count again, but a 6 in it gives another roll (FR-37).
     */
    public DiceRoll roll(Player player) {
        if (!canRoll(player)) {
            throw new IllegalStateException(player + " can't roll now");
        }
        return action(() -> rollDice(player));
    }

    private DiceRoll rollDice(Player player) {
        boolean surpriseRoll = ultraBoostNext;
        lastRoll = getNextDice().roll();
        ultraBoostNext = false;
        pending.add(GameEvent.rolled(player, lastRoll));
        missingQuestionLevel = null;
        extraRoll = lastRoll.isSix() || (surpriseRoll && extraRoll && KEEPS_EXTRA_ROLL_AFTER_ULTRA_BOOST);
        if (!surpriseRoll) {
            sixesInRow = lastRoll.isSix() ? sixesInRow + 1 : 0;
            if (sixesInRow == 3) {
                outcome = TurnOutcome.THIRD_SIX;
                turnDone(player);
                return lastRoll;
            }
        }
        legalMoves = List.copyOf(findMoves(player, lastRoll));
        if (legalMoves.isEmpty()) {
            if (extraRoll) {
                outcome = TurnOutcome.ROLL_AGAIN;
                phase = TurnPhase.ROLL;
            } else {
                outcome = TurnOutcome.NO_MOVE;
                turnDone(player);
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
     * <p>
     * A piece that lands on a question square eats first and is then asked a question of the square's level
     * (FR-28, FR-29, answers 44 and 59): the outcome is {@link TurnOutcome#QUESTION} and the turn waits for
     * {@link #answer}. The roll again for a 6, or the next player's turn, comes after the answer. A surprise square
     * works the same way (FR-33): the outcome is {@link TurnOutcome#SURPRISE} and the turn waits for
     * {@link #takeSurprise}.
     */
    public void move(Player player, Move move) {
        if (!canMove(player)) {
            throw new IllegalStateException(player + " can't move now");
        }
        if (!legalMoves.contains(move)) {
            throw new IllegalArgumentException(move + " is not a legal move for this roll");
        }
        action(() -> {
            makeMove(player, move);
            return null;
        });
    }

    private void makeMove(Player player, Move move) {
        lastCaptured = null;
        missingQuestionLevel = null;
        pending.add(GameEvent.moved(player, move, GameEvent.MoveCause.ROLL));
        if (move.leavesCastle()) {
            move.piece().enterBoard();
        } else {
            land(move.piece(), move.to());
            if (reachesFinish(move)) {
                move.piece().reachHome();
                pending.add(GameEvent.home(player, move.piece()));
            }
        }
        legalMoves = List.of();
        if (!move.leavesCastle() && activateSquareOf(move.piece())) {
            return;
        }
        endMove(player);
    }

    /**
     * The player answers the waiting question with answer {@code chosen} (0 to 3), once and with no time limit (FR-30).
     * A correct answer moves the piece forward 1, 2 or 3 squares for an easy, medium or hard question, and a wrong
     * answer moves it back the same number (FR-31). Going forward it keeps the exact-finish rule (answer 33) and stops
     * before an opponent's double block; going back works like {@link #moveBackward}. Where it lands it eats a lone
     * opponent piece, and landing on another question square or on a surprise square activates it at once (FR-25,
     * answers 28, 62 and 67). Otherwise the turn goes on as after any move: another roll after a 6, else the next player.
     *
     * @throws IllegalStateException if no question is waiting for this player
     * @throws IllegalArgumentException if {@code chosen} isn't one of the four answers
     */
    public AnswerResult answer(Player player, int chosen) {
        if (!canAnswer(player)) {
            throw new IllegalStateException(player + " has no question to answer now");
        }
        if (chosen < 0 || chosen >= Question.ANSWERS) {
            throw new IllegalArgumentException("no answer " + chosen);
        }
        return action(() -> answerWith(player, chosen));
    }

    private AnswerResult answerWith(Player player, int chosen) {
        Question question = pendingQuestion;
        Piece piece = questionPiece;
        boolean correct = question.isCorrect(chosen);
        int steps = questionSteps(question.level());
        clearQuestion();
        phase = TurnPhase.ROLL;
        missingQuestionLevel = null;
        int answeredAt = pending.size();
        Move moved = correct ? moveForward(piece, steps) : moveBackward(piece, steps);
        AnswerResult result = new AnswerResult(question, chosen, correct, steps, moved);
        // the answer comes before the move and any capture it caused
        pending.add(answeredAt, GameEvent.answered(player, piece, result));
        if (moved != null && activateSquareOf(piece)) {
            return result;
        }
        endMove(player);
        return result;
    }

    /** Squares a question is worth, forward for a correct answer and back for a wrong one (FR-31). */
    public static int questionSteps(Difficulty level) {
        return switch (level) {
            case EASY -> 1;
            case MEDIUM -> 2;
            case HARD -> 3;
        };
    }

    /**
     * Activates the question or surprise square a piece has just landed on, however it got there (FR-25). Call it
     * only after the piece moved: 0 steps is no landing.
     *
     * @return true when a question or a surprise is now waiting for the player
     */
    private boolean activateSquareOf(Piece piece) {
        return askQuestionAt(piece) || drawSurpriseAt(piece);
    }

    /** If the piece stands on a surprise square, draws its surprise and waits for the player to take it (FR-33). */
    private boolean drawSurpriseAt(Piece piece) {
        Square square = board.squareAt(piece.getColor(), piece.getSteps());
        if (surprises == null || !piece.isOnBoard() || square == null || square.getType() != SquareType.SURPRISE) {
            return false;
        }
        pendingSurprise = surprises.draw();
        surprisePiece = piece;
        phase = TurnPhase.SURPRISE;
        outcome = TurnOutcome.SURPRISE;
        pending.add(GameEvent.surprise(ownerOf(piece), piece, pendingSurprise));
        return true;
    }

    /**
     * The player takes the waiting surprise; there is no way to refuse it (FR-33). Then the turn goes on, unless the
     * piece went back 3 squares onto another question or surprise square, which is activated at once (FR-25).
     * <p>
     * Moving an opponent's piece takes {@link #moveOpponentBack} instead, unless no opponent has a piece that can go
     * back: then this cancels the surprise (FR-35). After {@link Surprise#ULTRA_BOOST_ROLL} the same player has to roll
     * at once, with {@link #getNextDice()} (FR-37).
     *
     * @throws IllegalStateException if no surprise is waiting for this player, or the player has to pick an
     *     opponent's piece
     */
    public void takeSurprise(Player player) {
        if (!canTakeSurprise(player)) {
            throw new IllegalStateException(player + " has no surprise to take now");
        }
        if (!getMovableOpponentPieces().isEmpty()) {
            throw new IllegalStateException(player + " has to pick an opponent's piece");
        }
        action(() -> {
            applySurprise(player);
            return null;
        });
    }

    private void applySurprise(Player player) {
        Surprise surprise = pendingSurprise;
        Piece piece = surprisePiece;
        closeSurprise();
        switch (surprise) {
            case GO_TO_FINISH -> goToFinish(player, piece);
            case BACK_TO_CASTLE -> {
                piece.sendToCastle();
                pending.add(GameEvent.backInCastle(player, piece));
            }
            case BACK_THREE -> {
                if (walkBack(piece, 3) != null && activateSquareOf(piece)) {
                    return;
                }
            }
            case LOSE_TURN -> loseTurn(player);
            case ULTRA_BOOST_ROLL -> {
                ultraBoostNext = true;
                outcome = TurnOutcome.ULTRA_BOOST_ROLL;
                return;
            }
            case MOVE_OPPONENT_BACK -> {
                // no opponent has a piece to move
            }
        }
        endMove(player);
    }

    /**
     * The player loses their next turn (FR-36). After a 6 it depends on {@link #loseTurnAfterSix} (D5): with
     * {@link LoseTurnAfterSix#KEEP_EXTRA_ROLL} the extra roll stays and the next regular turn is skipped once; with
     * {@link LoseTurnAfterSix#CANCEL_EXTRA_ROLL} the roll again for the 6 is what is lost.
     */
    private void loseTurn(Player player) {
        if (loseTurnAfterSix == LoseTurnAfterSix.KEEP_EXTRA_ROLL) {
            losingTurn.add(player);
            return;
        }
        if (!extraRoll || LOSES_NEXT_TURN_AFTER_SIX) {
            losingTurn.add(player);
        }
        extraRoll = false;
    }

    /** For the tests: which reading of D5 this game uses (see {@link LoseTurnAfterSix}). */
    void setLoseTurnAfterSix(LoseTurnAfterSix rule) {
        loseTurnAfterSix = rule;
    }

    /** Whether the player's next turn will be skipped (FR-36). */
    public boolean losesNextTurn(Player player) {
        return losingTurn.contains(player);
    }

    /** The finish needs no exact roll here, and a double block on the way doesn't stop the piece (FR-34). */
    private void goToFinish(Player player, Piece piece) {
        Move move = new Move(piece, piece.getSteps(), board.stepsToFinish(piece.getColor()));
        pending.add(GameEvent.moved(player, move, GameEvent.MoveCause.STRAIGHT_TO_FINISH));
        piece.moveTo(move.to());
        piece.reachHome();
        pending.add(GameEvent.home(player, piece));
    }

    /**
     * The pieces the current player may pick for the waiting {@link Surprise#MOVE_OPPONENT_BACK}: every opponent's
     * piece that can go back at least one square (FR-35). A piece in its castle, home lane or finish can't (answer
     * 60), and neither can one on its start square or right after a double block. Empty when another surprise, or
     * none, is waiting.
     */
    public List<Piece> getMovableOpponentPieces() {
        if (pendingSurprise != Surprise.MOVE_OPPONENT_BACK) {
            return List.of();
        }
        return players.stream().filter(p -> p != getActingPlayer()).flatMap(p -> p.getPieces().stream())
                .filter(this::canGoBack).toList();
    }

    private boolean canGoBack(Piece piece) {
        int from = piece.getSteps();
        return piece.isOnBoard() && from > 0 && !board.isInLane(piece.getColor(), from)
                && firstBlock(piece.getColor(), from, from - 1) < 0;
    }

    /**
     * The player sends one of {@link #getMovableOpponentPieces()} back by half a step die roll, rounded up (FR-35).
     * It walks and captures like any piece going back ({@link #moveBackward}). The roll only sets the distance: it
     * isn't the player's turn roll, so a 6 gives nothing and isn't counted. If the piece lands on a question or
     * surprise square, its owner plays that square first (D1, see {@link #activateSquareOfOpponent}).
     *
     * @throws IllegalStateException if no opponent's piece is waiting to be picked by this player
     * @throws IllegalArgumentException if {@code piece} isn't one of those pieces
     */
    public OpponentMove moveOpponentBack(Player player, Piece piece) {
        if (!canTakeSurprise(player) || pendingSurprise != Surprise.MOVE_OPPONENT_BACK) {
            throw new IllegalStateException(player + " has no opponent's piece to move now");
        }
        if (!getMovableOpponentPieces().contains(piece)) {
            throw new IllegalArgumentException(piece + " can't be moved back");
        }
        return action(() -> {
            int rolled = dice.stepDie().roll();
            int steps = Surprise.halfOf(rolled);
            closeSurprise();
            OpponentMove result = new OpponentMove(rolled, steps, walkBack(piece, steps));
            // a piece that didn't move didn't land anywhere, so it sets nothing off (answer 82)
            if (result.move() == null || !activateSquareOfOpponent(piece)) {
                endMove(player);
            }
            return result;
        });
    }

    /**
     * D1, decided by the team on 17.12.2026 (see {@link #forced}): an opponent's piece pushed onto a question or
     * surprise square sets it off, and its owner plays it now. The owner starts with no roll owed; when they are done,
     * {@link #turnDone} lets the player who pushed the piece carry on. Before 17.12.2026 this returned false: the square
     * wasn't set off. Only this method decides it.
     *
     * @return true when a question or a surprise is now waiting
     */
    private boolean activateSquareOfOpponent(Piece piece) {
        Player owner = ownerOf(piece);
        forced.push(new ForcedTurn(owner, getActingPlayer(), extraRoll, sixesInRow));
        extraRoll = false;
        sixesInRow = 0;
        if (activateSquareOf(piece)) {
            return true;
        }
        ForcedTurn none = forced.pop();
        extraRoll = none.extraRoll();
        sixesInRow = none.sixesInRow();
        return false;
    }

    /** The waiting surprise is being taken: nothing from the last move is left to show. */
    private void closeSurprise() {
        clearSurprise();
        phase = TurnPhase.ROLL;
        lastCaptured = null;
        missingQuestionLevel = null;
    }

    private void clearSurprise() {
        pendingSurprise = null;
        surprisePiece = null;
    }

    /**
     * If the piece stands on a question square, picks a random question of the square's level and waits for the
     * answer (FR-28; a question may come up again in the same game, answer 13). With no question of that level in the
     * bank nothing is asked from another level and the piece stays (FR-32). Only the square the piece landed on
     * counts, so a piece that didn't move never asks again (FR-25, answer 81).
     *
     * @return true when a question is now waiting
     */
    private boolean askQuestionAt(Piece piece) {
        Square square = board.squareAt(piece.getColor(), piece.getSteps());
        if (!piece.isOnBoard() || square == null || square.getType() != SquareType.QUESTION) {
            return false;
        }
        Difficulty level = square.getQuestionLevel();
        List<Question> ofLevel = questions.stream().filter(q -> q.level() == level).toList();
        if (ofLevel.isEmpty()) {
            missingQuestionLevel = level;
            pending.add(GameEvent.noQuestion(ownerOf(piece), piece, level));
            return false;
        }
        pendingQuestion = ofLevel.get(random.nextInt(ofLevel.size()));
        questionPiece = piece;
        phase = TurnPhase.ANSWER;
        outcome = TurnOutcome.QUESTION;
        pending.add(GameEvent.asked(ownerOf(piece), piece, pendingQuestion));
        return true;
    }

    private void clearQuestion() {
        pendingQuestion = null;
        questionPiece = null;
    }

    /**
     * Walks a piece forward for a correct answer. The exact-finish rule holds here too (FR-23, answer 33), though a
     * question square is never close enough to the finish for it to matter: the home lane has no question squares.
     * An opponent's double block stops it on the square before the block (FR-20).
     *
     * @return the move made, or null when the piece couldn't go forward even one square
     */
    private Move moveForward(Piece piece, int steps) {
        lastCaptured = null;
        int from = piece.getSteps();
        int to = from + steps;
        if (to > board.stepsToFinish(piece.getColor())) {
            return null;
        }
        int block = firstBlock(piece.getColor(), from, to);
        if (block >= 0) {
            to = block - 1;
        }
        if (to <= from) {
            return null;
        }
        Move move = new Move(piece, from, to);
        pending.add(GameEvent.moved(ownerOf(piece), move, GameEvent.MoveCause.ANSWER_FORWARD));
        land(piece, to);
        if (to == board.stepsToFinish(piece.getColor())) {
            piece.reachHome();
            pending.add(GameEvent.home(ownerOf(piece), piece));
        }
        return move;
    }

    /** After a move, and after any question or surprise it led to: the player's place, another roll, or the next player. */
    private void endMove(Player player) {
        if (player.isFinished() && player.getPlace() == 0) {
            finish(player);
            return;
        }
        if (extraRoll) {
            outcome = TurnOutcome.ROLL_AGAIN;
            phase = TurnPhase.ROLL;
        } else {
            outcome = TurnOutcome.MOVED;
            turnDone(player);
        }
    }

    /**
     * The player can't act any more now. Normally the turn passes; when they were playing a pushed piece's square (D1),
     * the player who pushed it carries on instead, with the roll state they had (another roll for a 6, or the next
     * player).
     */
    private void turnDone(Player player) {
        if (forced.isEmpty() || forced.peek().owner() != player) {
            passTurn();
            return;
        }
        ForcedTurn done = forced.pop();
        extraRoll = done.extraRoll();
        sixesInRow = done.sixesInRow();
        phase = TurnPhase.ROLL;
        legalMoves = List.of();
        ultraBoostNext = false;
        endMove(done.resume());
    }

    /**
     * The player's fourth piece just got home: they take the next free place and get no more turns (FR-38).
     * Once only one player is left, that player takes the last place and the game ends (FR-39).
     */
    private void finish(Player player) {
        place(player);
        pending.add(GameEvent.finished(player, player.getPlace()));
        List<Player> left = players.stream().filter(p -> p.getPlace() == 0).toList();
        if (left.size() <= 1) {
            left.forEach(this::place);
            stop();
            outcome = TurnOutcome.GAME_OVER;
            pending.add(GameEvent.over());
        } else {
            outcome = TurnOutcome.PLAYER_FINISHED;
            turnDone(player);
            if (!isOver() && outcome != TurnOutcome.ROLL_AGAIN) {
                outcome = TurnOutcome.PLAYER_FINISHED;
            }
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
     * Why the last roll gave {@code player} no move: a piece of the opponent's double block that stood in the way
     * (FR-20), or null when no block did. The screens use it to say so. Ask right after the roll, before a piece moves.
     */
    public Piece getBlockInTheWay(Player player) {
        if (lastRoll == null) {
            return null;
        }
        for (Piece piece : player.getPieces()) {
            PlayerColor color = piece.getColor();
            Square stop = null;
            if (piece.isInCastle() && lastRoll.isSix()) {
                stop = board.getStartSquare(color);
            } else if (piece.isOnBoard()) {
                int to = piece.getSteps() + stepsFor(piece, lastRoll);
                int block = to > board.stepsToFinish(color) ? -1 : firstBlock(color, piece.getSteps(), to);
                stop = block < 0 ? null : board.squareAt(color, block);
            }
            if (stop != null && isBlockedFor(color, stop)) {
                return piecesOn(stop).stream().filter(p -> p.getColor() != color).findFirst().orElse(null);
            }
        }
        return null;
    }

    /**
     * How far a piece on the board may walk with this roll. In its home lane only the step die counts (FR-22);
     * anywhere else the multiplied roll does (FR-09). Where the piece stands before the move decides, so a piece
     * that walks from the track into its lane uses the whole roll and carries on in the lane (FR-17).
     */
    private int stepsFor(Piece piece, DiceRoll roll) {
        return board.isInLane(piece.getColor(), piece.getSteps()) ? roll.step() : roll.steps();
    }

    /**
     * Whether a legal move brings a piece out of the castle, walks it along the track, or walks it in its lane
     * (FR-10, FR-16, FR-22). Only the moves offered for the current roll ({@link #getLegalMoves()}) are told apart:
     * the screen uses it to word the choice it shows the player.
     *
     * @throws IllegalStateException if the game hasn't started
     * @throws IllegalArgumentException if {@code move} isn't one of the legal moves for the current roll
     */
    public Move.Kind kindOf(Move move) {
        if (!isStarted()) {
            throw new IllegalStateException("the game hasn't started");
        }
        if (move == null || !legalMoves.contains(move)) {
            throw new IllegalArgumentException(move + " is not a legal move for this roll");
        }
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
     * @throws IllegalStateException if the game hasn't started or is over (like {@link #roll}, {@link #move} and
     *     {@link #answer}, nothing moves after the game ends, FR-39), a roll's moves are still waiting to be made, a
     *     question is waiting for its answer (the answer moves the piece itself, through {@link #answer}), a
     *     surprise is waiting, or the piece is in its castle, home, or in its home lane
     */
    public Move moveBackward(Piece piece, int steps) {
        if (!isStarted()) {
            throw new IllegalStateException("the game hasn't started");
        }
        if (isOver()) {
            throw new IllegalStateException("the game is over");
        }
        if (!legalMoves.isEmpty()) {
            throw new IllegalStateException("make one of the moves for this roll first");
        }
        if (phase == TurnPhase.ANSWER) {
            throw new IllegalStateException("a question is waiting: only its answer may move a piece now");
        }
        if (phase == TurnPhase.SURPRISE) {
            throw new IllegalStateException("a surprise is waiting: the player has to take it first");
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
        return action(() -> walkBack(piece, steps));
    }

    private Move walkBack(Piece piece, int steps) {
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
        Move move = new Move(piece, from, to);
        pending.add(GameEvent.moved(ownerOf(piece), move, GameEvent.MoveCause.BACKWARD));
        land(piece, to);
        return move;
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
            pending.add(GameEvent.captured(ownerOf(piece), lastCaptured, piece));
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
     * Players who finished are skipped (FR-38). A player who lost a turn is skipped once (FR-36), so with two
     * players the same one may play again. If nobody else is left, the turn stays where it is.
     */
    private void passTurn() {
        forced.clear();
        int before = currentIndex;
        // two rounds are enough: the first one uses up every lost turn
        for (int i = 1; i <= 2 * players.size(); i++) {
            int next = (before + i) % players.size();
            Player player = players.get(next);
            if (player.isFinished()) {
                continue;
            }
            if (losingTurn.remove(player)) {
                pending.add(GameEvent.skipped(player));
                continue;
            }
            currentIndex = next;
            break;
        }
        phase = TurnPhase.ROLL;
        legalMoves = List.of();
        sixesInRow = 0;
        extraRoll = false;
        if (currentIndex != before) {
            pending.add(GameEvent.turn(getCurrentPlayer()));
        }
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

    /**
     * Time since start, frozen once the game is stopped. Never negative: if the computer's clock is set back during the
     * game, that jump isn't counted, so the game can still be saved (HistoryRecord refuses a negative time).
     */
    public Duration getElapsed() {
        if (startTime == null) {
            return Duration.ZERO;
        }
        if (endTime == null) {
            countTime();
        }
        return counted;
    }

    /**
     * Adds the time since the last reading, unless the clock is held, and returns the clock's reading now. A reading
     * earlier than the last one (the clock was set back) adds nothing. While the game screen shows the clock it reads the time every half
     * second, so at most that much is lost; with no reading in between, the time before the jump isn't counted.
     */
    private Instant countTime() {
        Instant now = clock.instant();
        if (!clockHeld && now.isAfter(countedUntil)) {
            counted = counted.plus(Duration.between(countedUntil, now));
        }
        countedUntil = now;
        return now;
    }
}
