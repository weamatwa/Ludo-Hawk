package Controller;

import Model.DiceRoll;
import Model.Game;
import Model.Player;
import View.GamePanel;
import java.time.Duration;
import java.util.Set;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Runs the game screen: the clock, the roll button and the turn info.
 * Moving pieces is added by the movement tasks (T1.7, T1.8); until then a roll can't move anything
 * and the turn goes on to the next player.
 */
public class GameController {

    static final int PASS_DELAY_MS = 1200;

    private final GamePanel view;
    private final Runnable onLeave;
    private final Timer clockTimer;
    private final Timer passTimer;
    private Game game;

    public GameController(GamePanel view, Runnable onLeave) {
        this.view = view;
        this.onLeave = onLeave;
        this.clockTimer = new Timer(500, e -> showClock());
        this.passTimer = new Timer(PASS_DELAY_MS, e -> nextTurn());
        passTimer.setRepeats(false);
        view.onRoll(e -> roll());
        view.onLeave(e -> confirmLeave());
    }

    /** Shows a freshly started game. */
    public void start(Game game) {
        this.game = game;
        view.showGame(game.getBoard(), game.getPlayers(), game.getDifficulty());
        showTurn();
        showClock();
        clockTimer.start();
    }

    public Game getGame() {
        return game;
    }

    void roll() {
        Player player = game.getCurrentPlayer();
        if (!game.canRoll(player)) {
            return;
        }
        DiceRoll roll = game.roll(player);
        view.setDie(roll.step(), "Rolled " + roll.step());
        view.setRollEnabled(false);
        view.setSelectablePieces(Set.of());
        view.setTurn(player, "No piece can move yet");
        passTimer.restart();
    }

    void nextTurn() {
        if (game.isOver()) {
            return;
        }
        game.endTurn();
        showTurn();
    }

    private void showTurn() {
        Player player = game.getCurrentPlayer();
        boolean canRoll = game.canRoll(player);
        view.setTurn(player, canRoll ? "Roll the die" : "Pick a piece");
        view.setRollEnabled(canRoll);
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
