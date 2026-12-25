package View.skybound.app;

import View.skybound.art.ArtKit;
import View.skybound.art.EffectArt;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** A winner's bought celebration behind the victory card. It only shows: the mouse goes through it. */
public final class VictoryShow extends Region implements FrameLoop.Part {

    private final String victory;
    private final Color own;
    private final Supplier<ViewSettings> settings;
    private final BooleanSupplier wanted;
    private final Runnable after;
    private final Canvas canvas = new Canvas();
    private final Scale scale = new Scale();
    private double time;
    private boolean ended;

    /**
     * @param victory which one, see {@link View.skybound.art.Look}
     * @param own the winner's colour
     * @param wanted false as soon as the screen it belongs to is left
     * @param after runs once, when it is over
     */
    public VictoryShow(String victory, Color own, Supplier<ViewSettings> settings, BooleanSupplier wanted,
                       Runnable after) {
        this.victory = victory;
        this.own = own;
        this.settings = settings;
        this.wanted = wanted;
        this.after = after;
        EffectArt.prepare("", victory, own);
        canvas.setManaged(false);
        canvas.getTransforms().add(scale);
        getChildren().add(canvas);
        setMouseTransparent(true);
    }

    @Override
    public void tick(double now, double dt) {
        if (ended) {
            return;
        }
        ViewSettings s = settings.get();
        if (time >= EffectArt.PARTY || s.reducedMotion() || !wanted.getAsBoolean()) {
            end();
            return;
        }
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return; // it has no place yet
        }
        boolean low = s.quality() == ArtKit.Quality.LOW;
        double part = low ? 0.5 : 1; // everything in it is soft: half the pixels are enough
        double cw = Math.ceil(w * part);
        double ch = Math.ceil(h * part);
        if (canvas.getWidth() != cw || canvas.getHeight() != ch) {
            canvas.setWidth(cw);
            canvas.setHeight(ch);
        }
        scale.setX(w / cw);
        scale.setY(h / ch);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, cw, ch);
        EffectArt.party(g, victory, own, cw, ch, time, low);
        time += dt;
    }

    /** Ends it now. */
    public void end() {
        if (!ended) {
            ended = true;
            after.run();
        }
    }
}
