package Model;

/**
 * An observer of a {@link Game} (Observer pattern, T2.10). The game is the subject: it tells every registered listener
 * what just happened, and the listener decides how to show it. The model never knows who is listening or how events
 * are shown, so the rules stay free of screen code (MVC).
 * <p>
 * Events come after the action that caused them is finished, in the order things happened, so the game a listener
 * reads during {@link #gameChanged} is already in its new state. A listener may not throw: an exception stops the
 * events still to come for that action.
 */
@FunctionalInterface
public interface GameListener {

    /** Called once for each thing that happened in the game. */
    void gameChanged(GameEvent event);
}
