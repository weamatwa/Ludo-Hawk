package Controller;

import Model.AnswerResult;
import Model.Cell;
import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.Question;
import Model.TurnOutcome;
import View.GamePanel;
import View.ResultsPanel;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Runs the game screen: the clock, the roll button, picking a piece and the turn info.
 * The rules live in the model; this class only passes the player's action on and shows the result.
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

    private final GamePanel view;
    private QuestionPrompt prompt;
    private final Runnable onLeave;
    private final Consumer<GameResult> onGameOver;
    private final Timer clockTimer;
    private final Timer passTimer;
    private Game game;
    private int stepMs = STEP_MS;
    private boolean resultSent;

    public GameController(GamePanel view, Runnable onLeave, Consumer<GameResult> onGameOver) {
        this.view = view;
        this.onLeave = onLeave;
        this.onGameOver = onGameOver;
        this.clockTimer = new Timer(500, e -> showClock());
        this.passTimer = new Timer(PASS_DELAY_MS, e -> afterPause());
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
        view.onRoll(e -> roll());
        view.onPieceClicked(this::pieceChosen);
        view.onLeave(e -> confirmLeave());
    }

    /** Shows a freshly started game. */
    public void start(Game game) {
        this.game = game;
        resultSent = false;
        passTimer.stop();
        view.showGame(game.getBoard(), game.getPlayers(), game.getDifficulty());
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

    void roll() {
        Player player = game.getCurrentPlayer();
        if (!game.canRoll(player) || passTimer.isRunning()) {
            return;
        }
        DiceRoll roll = game.roll(player);
        view.setDie(roll.step(), player);
        showOutcome(player);
    }

    void pieceChosen(Piece piece) {
        Player player = game.getCurrentPlayer();
        if (!game.canMove(player)) {
            return;
        }
        for (Move move : game.getLegalMoves()) {
            if (move.piece() == piece) {
                List<Cell> path = game.getBoard().path(piece.getColor(), move.from(), move.to());
                boolean home = game.reachesFinish(move);
                game.move(player, move);
                view.setSelectablePieces(Set.of());
                view.setMoveTargets(Map.of());
                view.animateMove(piece, path, stepMs, () -> {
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

    /** Tells the player what their roll or move led to. */
    private void showOutcome(Player player) {
        TurnOutcome outcome = game.getOutcome();
        view.refreshPieces();
        if (game.getMissingQuestionLevel() != null) {
            prompt.showNoQuestion(player, game.getMissingQuestionLevel());
        }
        switch (outcome) {
            case QUESTION -> askQuestion(player);
            case MUST_MOVE -> {
                Set<Piece> pieces = game.getLegalMoves().stream().map(Move::piece).collect(Collectors.toSet());
                Map<Piece, Cell> targets = new HashMap<>();
                for (Move m : game.getLegalMoves()) {
                    targets.put(m.piece(), game.getBoard().cellAt(m.piece().getColor(), m.to()));
                }
                view.setMoveTargets(targets);
                view.setSelectablePieces(pieces);
                view.setRollEnabled(false);
                view.setTurn(player, pieces.stream().allMatch(Piece::isInCastle)
                        ? "Pick a piece to bring out" : "Pick a piece to move");
            }
            case ROLL_AGAIN -> {
                view.setSelectablePieces(Set.of());
                view.setRollEnabled(true);
                view.setTurn(player, "Rolled a 6, roll again");
            }
            case NO_MOVE -> pause(player, "No move, turn passes");
            case THIRD_SIX -> pause(player, "Third 6 in a row, turn passes");
            case MOVED -> showTurn();
        }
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
        view.setTurn(player, "Answer the " + game.getPendingQuestion().level().getCsvName() + " question");
        int chosen = prompt.ask(player, game.getPendingQuestion());
        AnswerResult result = game.answer(player, chosen);
        prompt.showResult(player, result);
        Move moved = result.move();
        List<Cell> path = moved == null ? List.of()
                : game.getBoard().path(piece.getColor(), moved.from(), moved.to());
        view.animateMove(piece, path, stepMs, () -> {
            if (piece.isHome()) {
                showPieceHome(player);
            } else {
                showOutcome(player);
            }
        });
    }

    /** A piece just reached the finish: say so, then carry on with the roll again or the next player. */
    private void showPieceHome(Player player) {
        view.refreshPieces();
        switch (game.getOutcome()) {
            case ROLL_AGAIN -> {
                view.setSelectablePieces(Set.of());
                view.setRollEnabled(true);
                view.setTurn(player, "Piece home, roll again");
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
        passTimer.restart();
    }

    void showTurn() {
        passTimer.stop();
        if (game.isOver()) {
            return;
        }
        Player player = game.getCurrentPlayer();
        view.setSelectablePieces(Set.of());
        view.setTurn(player, "Roll the die");
        view.setRollEnabled(game.canRoll(player));
        view.refreshPieces();
    }

    private void showClock() {
        view.setClock(format(game.getElapsed()));
    }

    private void confirmLeave() {
        int answer = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(view),
                "Leave this game? It won't be saved to the history.", "Leave Game",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) {
            stop();
            onLeave.run();
        }
    }

    /** Stops the timers. The game itself is dropped, not saved. */
    public void stop() {
        clockTimer.stop();
        passTimer.stop();
    }

    static String format(Duration d) {
        long s = d.getSeconds();
        return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }
}
