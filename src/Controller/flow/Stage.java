package Controller.flow;

/**
 * The screen as the {@link TurnFlow} sees it. Any toolkit can be a stage: the JavaFX view, the tests' recording stage,
 * or a stage that shows nothing (a replay running at full speed).
 * <p>
 * The flow calls {@link #play} for each beat and waits for {@code done} before the next one, so a beat can take as
 * long as its animation. {@code done} must be called exactly once, on the thread the flow runs on. Calling it more
 * than once is ignored by the flow.
 */
public interface Stage {

    /** Shows {@code beat}, then calls {@code done}. */
    void play(Beat beat, Runnable done);

    /** The game waits for {@code prompt}. The stage enables the matching input. */
    void await(Prompt prompt);
}
