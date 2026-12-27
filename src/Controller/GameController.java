package Controller;

import Model.AnswerResult;
import Model.Cell;
import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.GameEvent;
import Model.GameListener;
import Model.GameResult;
import Model.Move;
import Model.OpponentMove;
import Model.Piece;
import Model.Player;
import Model.Question;
import Model.Surprise;
import Model.TurnOutcome;
import View.GamePanel;
import View.ResultsPanel;
import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Runs the game screen: the clock, the roll button, picking a piece and the turn info.
 * The rules live in the model; this class only passes the player's action on and shows the result.
 * <p>
 * It is the game's observer (Observer pattern, T2.10): while a game is on screen it is registered as a
 * {@link GameListener}, and the dice, captures and answers it shows come from the game's {@link GameEvent}s. Events
 * of a move are held until the piece has walked to its square, so a capture is told when the piece arrives. The
 * captured piece stays on its square on screen until then, and goes to its castle together with the news. Swing is
 * only touched on the event dispatch thread.
 */
public class GameController {

    static final int PASS_DELAY_MS = 1200;
    static final int STEP_MS = 110;

    /**
     * Asks a question square's question and shows how it went. The game screen does it with dialogs; the tests answer
     * by themselves.
     */
    interface QuestionPrompt {
        /** Index (0 to 3) of the answer the player confirmed. */
        int ask(Player player, Question question);

        void showResult(Player player, AnswerResult result);

        /** The bank has no question of this level (FR-32). */
        void showNoQuestion(Player player, Difficulty level);
    }

    /**
     * Tells everyone which surprise came up and what it does (FR-33). The game screen shows the surprise window; the
     * tests record it instead.
     */
    interface SurprisePrompt {
        void show(Player player, Surprise surprise, String message);
    }

    private final GamePanel view;
    private QuestionPrompt prompt;
    private SurprisePrompt surprisePrompt;
    /**
     * True while the player picks an opponent's piece for the surprise that moves one back (FR-35): the board then
     * offers only those pieces, and the Roll button stays off.
     */
    private boolean choosingOpponent;
    private final Runnable onLeave;
    private final Consumer<GameResult> onGameOver;
    private final Timer clockTimer;
    private final Timer passTimer;
    private Game game;
    private int stepMs = STEP_MS;
    private boolean resultSent;
    /**
     * Counts the games this screen has shown. Starting or stopping a game moves it on, so a walk or a pause that began
     * in an earlier game (one the players left, or one a new game replaced) sees it is no longer current and does
     * nothing: no question, no next turn, no results.
     */
    private int session;
    /** True between {@link #start} and {@link #stop}. */
    private boolean running;
    /** The session in which the pass timer was last started. */
    private int pauseSession;
    /** Asks whether to leave the game; Yes is true. A dialog on screen, replaced by the tests. */
    private BooleanSupplier leaveConfirm;
    /** True while the players are being asked whether to leave. */
    private boolean askingToLeave;
    /** What the game was about to do while the players were being asked: it goes on after No and is dropped after Yes. */
    private final List<Runnable> waitingForAnswer = new ArrayList<>();
    /** This controller as the game's observer; one object, so it is registered at most once. */
    private final GameListener listener = this::gameChanged;
    /** True while a piece walks on screen: the events of its move wait in {@link #held} until it arrives. */
    private boolean holding;
    private final List<GameEvent> held = new ArrayList<>();

    public GameController(GamePanel view, Runnable onLeave, Consumer<GameResult> onGameOver) {
        this.view = view;
        this.onLeave = onLeave;
        this.onGameOver = onGameOver;
        this.clockTimer = new Timer(500, e -> {
            if (running) {
                showClock();
            }
        });
        this.passTimer = new Timer(PASS_DELAY_MS, e -> whenCurrent(pauseSession, this::afterPause));
        passTimer.setRepeats(false);
        this.prompt = new QuestionPrompt() {
            @Override
            public int ask(Player player, Question question) {
                return view.askQuestion(player.getName(), question);
            }

            @Override
            public void showResult(Player player, AnswerResult result) {
                view.showAnswer(player.getName(), result);
            }

            @Override
            public void showNoQuestion(Player player, Difficulty level) {
                view.showNoQuestion(level);
            }
        };
        this.surprisePrompt = (player, surprise, message) ->
                view.showSurprise(player.getName(), surpriseName(surprise), message);
        this.leaveConfirm = () -> JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(view),
                "Leave this game? It won't be saved to the history.", "Leave Game",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
        view.onRoll(e -> roll());
        view.onPieceClicked(this::pieceChosen);
        view.onLeave(e -> confirmLeave());
    }

    /** Shows a freshly started game. */
    public void start(Game game) {
        endSession();
        this.game = game;
        game.addListener(listener);
        running = true;
        resultSent = false;
        view.showGame(game.getBoard(), game.getPlayers(), game.getDifficulty(), game.getDice());
        showTurn();
        showClock();
        clockTimer.start();
    }

    public Game getGame() {
        return game;
    }

    /** 0 makes moves jump straight to their square (used by the tests). */
    void setStepDelay(int ms) {
        this.stepMs = ms;
    }

    /** Replaces the question dialogs (used by the tests). */
    void setQuestionPrompt(QuestionPrompt prompt) {
        this.prompt = prompt;
    }

    /** Replaces the surprise window (used by the tests). */
    void setSurprisePrompt(SurprisePrompt prompt) {
        this.surprisePrompt = prompt;
    }

    /** Replaces the Leave Game dialog (used by the tests). */
    void setLeaveConfirm(BooleanSupplier confirm) {
        this.leaveConfirm = confirm;
    }

    /**
     * Rolls for the current player. Not while a move is still being shown (its walk, or the question or surprise window
     * it led to): the model may already have passed the turn, but on screen it hasn't passed yet.
     */
    void roll() {
        Player player = game.getActingPlayer();
        if (!game.canRoll(player) || passTimer.isRunning() || holding || choosingOpponent) {
            return;
        }
        game.roll(player);
        showOutcome(player);
    }

    void pieceChosen(Piece piece) {
        Player player = game.getActingPlayer();
        if (choosingOpponent) {
            opponentChosen(player, piece);
            return;
        }
        if (!game.canMove(player)) {
            return;
        }
        for (Move move : game.getLegalMoves()) {
            if (move.piece() == piece) {
                List<Cell> path = game.getBoard().path(piece.getColor(), move.from(), move.to());
                boolean home = game.reachesFinish(move);
                holding = true;
                game.move(player, move);
                view.setSelectablePieces(Set.of());
                view.setMoveTargets(Map.of());
                walk(piece, path, () -> {
                    if (home) {
                        showPieceHome(player);
                    } else {
                        showOutcome(player);
                    }
                });
                return;
            }
        }
    }

    /**
     * Tells the player what their roll or move led to. A question, surprise or roll that waits is for the acting player:
     * the owner of a piece another player's surprise pushed onto a special square plays it (D1), then the player who
     * pushed it carries on.
     */
    private void showOutcome(Player player) {
        TurnOutcome outcome = game.getOutcome();
        view.refreshPieces();
        if (game.getMissingQuestionLevel() != null) {
            prompt.showNoQuestion(player, game.getMissingQuestionLevel());
        }
        Player acting = game.getActingPlayer();
        switch (outcome) {
            case QUESTION -> askQuestion(acting);
            case SURPRISE -> takeSurprise(acting);
            case MUST_MOVE -> {
                Set<Piece> pieces = game.getLegalMoves().stream().map(Move::piece).collect(Collectors.toSet());
                Map<Piece, Cell> targets = new HashMap<>();
                for (Move m : game.getLegalMoves()) {
                    targets.put(m.piece(), game.getBoard().cellAt(m.piece().getColor(), m.to()));
                }
                view.setMoveTargets(targets);
                view.setSelectablePieces(pieces);
                view.setRollEnabled(false);
                view.setTurn(acting, moveChoice(game.getLegalMoves()));
            }
            case ROLL_AGAIN -> {
                view.setSelectablePieces(Set.of());
                view.showDiceRule(game.getNextDice());
                view.setRollEnabled(true);
                view.setTurn(acting, rollAgainText(game.getLastRoll(), false));
            }
            case ULTRA_BOOST_ROLL -> {
                // one roll with the UltraBoost die, on every level (FR-37); the level's dice come back after it
                view.setSelectablePieces(Set.of());
                view.showDiceRule(game.getNextDice());
                view.setRollEnabled(true);
                view.setTurn(acting, "UltraBoost roll: roll the dice");
            }
            case NO_MOVE -> pause(player, noMoveText(player));
            case THIRD_SIX -> pause(player, "Third 6 in a row, turn passes");
            case MOVED -> showTurn();
        }
    }

    /** Why the roll gave no move, naming the player whose double block is in the way if one is. */
    private String noMoveText(Player player) {
        Piece block = game.getBlockInTheWay(player);
        return block == null ? "No move, turn passes" : "Blocked by " + game.getPlayers().stream()
                .filter(p -> p.getColor() == block.getColor()).findFirst().orElseThrow().getName() + ", turn passes";
    }

    /**
     * The piece landed on a question square: the player answers, the piece walks forward or back by the answer, and
     * the turn goes on from wherever it lands, which may be another question square (FR-28 to FR-31).
     */
    private void askQuestion(Player player) {
        Piece piece = game.getQuestionPiece();
        view.setSelectablePieces(Set.of());
        view.setMoveTargets(Map.of());
        view.setRollEnabled(false);
        view.setTurn(player, "Answer the " + game.getPendingQuestion().level().getCsvName() + " question"
                + pushedBy(player));
        int chosen = prompt.ask(player, game.getPendingQuestion());
        holding = true;
        AnswerResult result = game.answer(player, chosen);
        prompt.showResult(player, result);
        Move moved = result.move();
        List<Cell> path = moved == null ? List.of()
                : game.getBoard().path(piece.getColor(), moved.from(), moved.to());
        walk(piece, path, () -> {
            if (piece.isHome()) {
                showPieceHome(player);
            } else {
                showOutcome(player);
            }
        });
    }

    /**
     * The piece landed on a surprise square and has finished its walk: the surprise is told, then it happens (FR-33).
     * The rules are the model's; this only shows what the model did. Moving an opponent's piece back waits for the
     * player to pick one of the pieces the model allows (FR-35). If there is none, the surprise is cancelled.
     */
    private void takeSurprise(Player player) {
        Surprise surprise = game.getPendingSurprise();
        view.setSelectablePieces(Set.of());
        view.setMoveTargets(Map.of());
        view.setRollEnabled(false);
        view.setTurn(player, "Surprise: " + surpriseName(surprise) + pushedBy(player));
        if (surprise == Surprise.MOVE_OPPONENT_BACK) {
            List<Piece> pieces = game.getMovableOpponentPieces();
            if (!pieces.isEmpty()) {
                surprisePrompt.show(player, surprise, "Pick one of the marked opponent pieces on the board. The step "
                        + "die is rolled, and that piece goes back half the roll, rounded up.");
                choosingOpponent = true;
                view.setSelectablePieces(Set.copyOf(pieces));
                view.setTurn(player, "Pick an opponent's piece to send back");
                return;
            }
        }
        Piece piece = game.getSurprisePiece();
        int from = piece.getSteps();
        holding = true;
        game.takeSurprise(player);
        String message;
        String news;
        List<Cell> path = List.of();
        Runnable arrived = () -> showOutcome(player);
        switch (surprise) {
            case GO_TO_FINISH -> {
                message = "The piece goes straight to the finish.";
                news = "'s piece went straight to the finish";
                // one jump, not a walk around the whole board: the surprise skips the way there (FR-34)
                path = List.of(cellAt(piece, from), cellAt(piece, piece.getSteps()));
                arrived = () -> showPieceHome(player);
            }
            case BACK_TO_CASTLE -> {
                message = "The piece goes back to " + player.getName() + "'s castle.";
                news = "'s piece went back to the castle";
            }
            case BACK_THREE -> {
                int back = from - piece.getSteps();
                if (back == 3) {
                    message = "The piece goes back 3 squares.";
                } else if (back == 0) {
                    message = "The piece can't go back, so it stays where it is.";
                } else {
                    message = "The piece can go back only " + squares(back) + ".";
                }
                news = back == 0 ? "'s piece can't go back" : "'s piece goes back " + squares(back);
                if (back > 0) {
                    path = game.getBoard().path(piece.getColor(), from, piece.getSteps());
                }
            }
            case LOSE_TURN -> {
                // the model decides what is lost (FR-36); this only says it
                if (game.losesNextTurn(player) && game.getOutcome() == TurnOutcome.ROLL_AGAIN) {
                    // the team's reading of D5: the roll again for the 6 stays, the next regular turn is lost
                    message = player.getName() + " still rolls again for the 6, then misses their next turn.";
                    news = " rolls again for the 6, then will miss their next turn";
                } else if (game.losesNextTurn(player)) {
                    message = player.getName() + " misses their next turn.";
                    news = " will miss their next turn";
                } else {
                    message = "The extra roll for the 6 is lost, so the turn passes.";
                    news = " lost the extra roll for the 6";
                }
            }
            case ULTRA_BOOST_ROLL -> {
                message = player.getName() + " rolls again now, with the step die and the UltraBoost die. "
                        + "After this roll the usual dice are back.";
                news = " gets an UltraBoost roll";
            }
            case MOVE_OPPONENT_BACK -> {
                message = "No opponent has a piece that can go back, so nothing happens.";
                news = ": no opponent piece can go back";
            }
            default -> throw new IllegalStateException("unknown surprise " + surprise);
        }
        surprisePrompt.show(player, surprise, message);
        view.showSurpriseNews(player, news);
        walk(piece, path, arrived);
    }

    /**
     * Said after the question or surprise of a piece another player's surprise pushed onto the square (D1): the owner
     * plays it while the turn is still the other player's. Empty on the player's own turn.
     */
    private String pushedBy(Player acting) {
        Player turn = game.getCurrentPlayer();
        return acting == turn ? "" : " (piece pushed in " + turn.getName() + "'s turn)";
    }

    private Cell cellAt(Piece piece, int steps) {
        return game.getBoard().cellAt(piece.getColor(), steps);
    }

    /**
     * The player picked an opponent's piece for the surprise: the model rolls the step die and sends the piece back half
     * the roll, rounded up (FR-35), and the piece walks back on screen. A click on any other piece does nothing.
     */
    private void opponentChosen(Player player, Piece piece) {
        if (!running || !game.getMovableOpponentPieces().contains(piece)) {
            return;
        }
        choosingOpponent = false;
        view.setSelectablePieces(Set.of());
        Player owner = ownerOf(piece);
        int from = piece.getSteps();
        holding = true;
        OpponentMove result = game.moveOpponentBack(player, piece);
        Move moved = result.move();
        int back = moved == null ? 0 : from - moved.to();
        List<Cell> path = moved == null ? List.of() : game.getBoard().path(piece.getColor(), from, moved.to());
        String text = "'s piece goes back " + squares(back) + " (step die " + result.rolled() + ")";
        view.showSurpriseNews(owner, text);
        view.setTurn(player, "Step die " + result.rolled() + ": " + owner.getName() + text.substring(0, text.indexOf(" (")));
        walk(piece, path, () -> showOutcome(player));
    }

    /**
     * The turn text when the same player rolls again. Usually the last roll was a 6 (FR-11). After an UltraBoost
     * surprise roll that isn't a 6, the model may still owe the roll again from the 6 rolled before it (D2, not yet
     * confirmed): then the text names that earlier 6, since the dice on screen show the UltraBoost roll.
     *
     * @param pieceHome whether the move that just ended brought a piece home
     */
    static String rollAgainText(DiceRoll lastRoll, boolean pieceHome) {
        boolean earlierSix = lastRoll != null && !lastRoll.isSix();
        if (pieceHome) {
            return earlierSix ? "Piece home, roll again for the earlier 6" : "Piece home, roll again";
        }
        return earlierSix ? "Roll again for the earlier 6" : "Rolled a 6, roll again";
    }

    /** The surprise's name, as the surprise window and the turn card show it. */
    static String surpriseName(Surprise surprise) {
        return switch (surprise) {
            case GO_TO_FINISH -> "Straight to the finish";
            case MOVE_OPPONENT_BACK -> "Move an opponent back";
            case BACK_TO_CASTLE -> "Back to the castle";
            case BACK_THREE -> "Back 3 squares";
            case LOSE_TURN -> "Lose a turn";
            case ULTRA_BOOST_ROLL -> "UltraBoost roll";
        };
    }

    /**
     * Walks the piece on screen; when it arrives, shows the events its move caused and then runs {@code arrived}.
     * Nothing happens on arrival if the game was left or another game started while the piece was walking.
     */
    private void walk(Piece piece, List<Cell> path, Runnable arrived) {
        int walkSession = session;
        view.animateMove(piece, path, stepMs, () -> whenCurrent(walkSession, () -> {
            release();
            arrived.run();
        }));
    }

    /**
     * Runs {@code then}, the end of a walk or of a pause that began in session {@code started}. It never runs if that
     * game was left or replaced since. While the players are being asked whether to leave, it waits for their answer:
     * the game mustn't end, save itself or ask a question behind the Leave Game dialog.
     */
    private void whenCurrent(int started, Runnable then) {
        if (started != session) {
            return;
        }
        if (askingToLeave) {
            waitingForAnswer.add(then);
            return;
        }
        then.run();
    }

    /** A piece just reached the finish: say so, then carry on with the roll again or the next player. */
    private void showPieceHome(Player player) {
        view.refreshPieces();
        switch (game.getOutcome()) {
            case ROLL_AGAIN -> {
                view.setSelectablePieces(Set.of());
                view.showDiceRule(game.getNextDice());
                view.setRollEnabled(true);
                view.setTurn(game.getActingPlayer(), rollAgainText(game.getLastRoll(), game.getActingPlayer() == player));
            }
            case PLAYER_FINISHED -> pause(player, "Finished, " + ResultsPanel.ordinal(player.getPlace()) + " place");
            case GAME_OVER -> {
                clockTimer.stop();
                showClock();
                pause(player, "Finished, " + ResultsPanel.ordinal(player.getPlace()) + " place. Game over");
            }
            default -> pause(player, "Piece home, " + player.countHome() + "/4");
        }
    }

    /** After a message: the results once the game is over, otherwise the next player's turn. */
    void afterPause() {
        passTimer.stop();
        if (!running) {
            return; // a game that was left never ends on screen, so it isn't saved either
        }
        if (game.isOver()) {
            GameResult result = game.getResult();
            if (result != null && !resultSent) {
                resultSent = true;
                onGameOver.accept(result);
            }
        } else {
            showTurn();
        }
    }

    /** Leaves the message on screen for a moment before showing the next player. */
    private void pause(Player player, String message) {
        view.setSelectablePieces(Set.of());
        view.setRollEnabled(false);
        view.setTurn(player, message);
        pauseSession = session;
        passTimer.restart();
    }

    void showTurn() {
        passTimer.stop();
        if (game.isOver()) {
            return;
        }
        Player player = game.getCurrentPlayer();
        view.setSelectablePieces(Set.of());
        view.showDiceRule(game.getNextDice());
        view.setTurn(player, "Roll the die");
        view.setRollEnabled(game.canRoll(player));
        view.refreshPieces();
    }

    private void showClock() {
        view.setClock(format(game.getElapsed()));
    }

    /**
     * Asks whether to leave. The dialog is modal, but the timers keep running while it is open, so a walk that arrives
     * or a pause that ends meanwhile waits for the answer: after Yes it is dropped, after No the game carries on.
     */
    void confirmLeave() {
        askingToLeave = true;
        boolean leave;
        try {
            leave = leaveConfirm.getAsBoolean();
        } finally {
            askingToLeave = false;
        }
        if (leave) {
            stop();
            onLeave.run();
            return;
        }
        List<Runnable> now = new ArrayList<>(waitingForAnswer);
        waitingForAnswer.clear();
        now.forEach(Runnable::run);
    }

    /**
     * Leaves the game: stops the timers and the walk on screen and stops listening to the game. The game itself is
     * dropped, not saved. Safe to call more than once.
     */
    public void stop() {
        endSession();
    }

    /**
     * Ends whatever this screen was doing for the current game, so nothing of it carries on: a walk still on screen,
     * a callback of a walk that already arrived, the pause before the next turn, and the events held for the walk.
     */
    private void endSession() {
        session++;
        running = false;
        clockTimer.stop();
        passTimer.stop();
        view.stopAnimation();
        view.releaseAllCaptured();
        if (game != null) {
            game.removeListener(listener);
        }
        held.clear();
        holding = false;
        choosingOpponent = false;
        waitingForAnswer.clear();
    }

    // ---- the game's events (Observer pattern, T2.10) ----

    /** Called by the game for each event. Shown at once, or after the walk of the piece the event belongs to. */
    private void gameChanged(GameEvent event) {
        if (!SwingUtilities.isEventDispatchThread()) {
            onEventThread(() -> gameChanged(event));
            return;
        }
        if (holding) {
            held.add(event);
            if (event.type() == GameEvent.Type.PIECE_CAPTURED) {
                // the model has already sent the piece to its castle; on screen it waits for the attacker
                Piece by = event.by();
                view.keepCapturedOnSquare(event.piece(), game.getBoard().cellAt(by.getColor(), by.getSteps()));
            }
        } else {
            show(event);
        }
    }

    /**
     * The piece has arrived: what its move caused is shown now, in the order it happened. With no walk to wait for, the
     * board calls back on the caller's thread, so this moves to the event dispatch thread first.
     */
    private void release() {
        if (!SwingUtilities.isEventDispatchThread()) {
            onEventThread(this::release);
            return;
        }
        holding = false;
        List<GameEvent> now = new ArrayList<>(held);
        held.clear();
        now.forEach(this::show);
    }

    private void show(GameEvent event) {
        switch (event.type()) {
            case DICE_ROLLED -> {
                DiceRoll roll = event.roll();
                view.setDice(event.player(), roll.step(), roll.multiplier(), rollWorth(roll));
                view.clearNews();
            }
            case PIECE_CAPTURED -> {
                view.releaseCaptured(event.piece());
                view.refreshPieces();
                view.showCaptureNews(event.player(), ownerOf(event.piece()));
            }
            case QUESTION_ANSWERED -> view.showAnswerNews(event.player(), event.answer().correct(),
                    event.answer().moved());
            case BACK_IN_CASTLE -> view.refreshPieces();
            // with two players the same player plays again, so the turn card alone wouldn't show the skip (FR-36)
            case TURN_SKIPPED -> view.showSurpriseNews(event.player(), " misses this turn");
            default -> {
                // turns, moves, questions, pieces home and places are shown by the turn card as the turn goes on
            }
        }
    }

    private Player ownerOf(Piece piece) {
        return game.getPlayers().stream().filter(p -> p.getColor() == piece.getColor()).findFirst().orElse(null);
    }

    private static void onEventThread(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException(cause);
        }
    }

    /**
     * What a roll is worth, for the line under the dice ("Mor rolled ..."). Easy: the step die. Medium and Hard: the
     * step die times the Boost or UltraBoost die minus 1 (FR-09); the dice above the line carry their names. That a 6
     * worth 0 steps still brings a piece out (FR-10) is said by the turn text, which then asks to bring a piece out.
     */
    static String rollWorth(DiceRoll roll) {
        if (!roll.hasMultiplier()) {
            return String.valueOf(roll.step());
        }
        return roll.step() + " \u00d7 (" + roll.multiplier() + " \u2212 1) = " + squares(roll.steps());
    }

    /**
     * The turn text when the player has to pick a piece. After a 6 that both brings a piece out and moves one on the
     * board, the player chooses which (FR-10); a piece in its home lane walks the step die only (FR-22).
     */
    String moveChoice(List<Move> moves) {
        boolean out = false;
        boolean walk = false;
        for (Move m : moves) {
            if (game.kindOf(m) == Move.Kind.LEAVE_CASTLE) {
                out = true;
            } else {
                walk = true;
            }
        }
        if (out && walk) {
            return "Rolled a 6: bring a piece out, or move one";
        }
        return out ? "Pick a piece to bring out" : "Pick a piece to move";
    }

    private static String squares(int n) {
        return n + (n == 1 ? " square" : " squares");
    }

    static String format(Duration d) {
        long s = d.getSeconds();
        return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }
}
