package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.scene.layout.Region;

import java.util.function.Supplier;

/**
 * A short scene over the game that nobody has to watch. It has its own clock, follows the game speed, can be skipped at
 * any moment, and says once, and only once, that it is over. What it shows depends only on the time ({@link #show}),
 * so it looks the same at every frame rate and a test can look at any moment.
 */
public abstract class CutScene extends Region implements FrameLoop.Part {

    protected final ArtKit art;
    protected final Supplier<ViewSettings> settings;
    private final double seconds;
    private final Runnable done;
    private double time;
    /** The first pictures load the models onto the graphics card; the clock waits for them. */
    private int settling = 2;
    private boolean ended;

    /** @param done called once: at the end, or when the scene is skipped */
    protected CutScene(ArtKit art, Supplier<ViewSettings> settings, double seconds, Runnable done) {
        this.art = art;
        this.settings = settings;
        this.seconds = seconds;
        this.done = done;
        setManaged(false);
        setMouseTransparent(true);
    }

    /** Shows the moment {@code t}, 0 to {@link #seconds()}. The same moment always gives the same picture. */
    protected abstract void show(double t);

    /** Something to hear when the clock passes from {@code before} to {@code t}. Not called for a skipped rest. */
    protected void hear(double before, double t) {
    }

    /** Gives back what it holds (3D scenes, pictures). Called once, before {@code done}. */
    protected void release() {
    }

    public final double seconds() {
        return seconds;
    }

    public final boolean isOver() {
        return ended;
    }

    @Override
    public final void tick(double now, double dt) {
        if (ended) {
            return;
        }
        if (settling > 0) {
            settling--;
            show(0);
            return;
        }
        double before = time;
        time = Math.min(seconds, time + Math.min(dt, 0.05) * settings.get().speed());
        hear(before, time);
        show(time);
        if (time >= seconds) {
            end();
        }
    }

    /** Ends it now. More calls do nothing. */
    public final void skip() {
        end();
    }

    private void end() {
        if (!ended) {
            ended = true;
            release();
            done.run();
        }
    }
}
