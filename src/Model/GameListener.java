package Model;

/**
 * An observer of a {@link Game} (Observer pattern, T2.10). The game is the subject: it tells every registered listener
 * what just happened, and the listener decides how to show it. The model never knows who is listening or how events
 * are shown, so the rules stay free of screen code (MVC).
 * <p>
 * Events come after the action that caused them is finished, in the order things happened, so the game a listener
 * reads during {@link #gameChanged} is already in its new state.
 * <p>
 * A listener should not throw. If one does, the game still tells every other listener, and every later event of the
 * action, in the same order as always, so no screen falls out of step with the game (D4). After all events are sent,
 * the first exception is thrown on out of the action that caused it ({@code roll}, {@code move}, {@code answer},
 * ...), with any later listener exceptions attached as suppressed, so the bug is still reported to the caller. The
 * action itself is already done by then and is not undone.
 */
@FunctionalInterface
public interface GameListener {

    /** Called once for each thing that happened in the game. */
    void gameChanged(GameEvent event);
}
