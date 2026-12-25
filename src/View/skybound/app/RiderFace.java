package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import View.skybound.art.rider.RiderPortraits;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * A player's rider in a round frame, with the player's sign at its foot. The sign stays because it, not the bird, is
 * what the pieces on the board carry. A reaction (joy, a fright) shows for a moment and passes by itself.
 */
final class RiderFace extends Pane {

    /** Seconds a reaction stays. */
    static final double REACTION = 3.2;

    private final ArtKit art;
    private final PlayerColor color;
    private final double size;
    private final Circle ground = new Circle();
    private final ImageView picture = new ImageView();
    private final Canvas sign;
    private Mood rest = Mood.CALM;
    private Mood shown;
    private Color own;
    private double left;

    RiderFace(ArtKit art, PlayerColor color, double size) {
        this.art = art;
        this.color = color;
        this.size = size;
        double sign = Math.max(14, size * 0.4);
        this.sign = new Canvas(sign, sign);
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);
        ground.setCenterX(size / 2);
        ground.setCenterY(size / 2);
        ground.setRadius(size / 2 - 1);
        picture.setFitWidth(size - 2);
        picture.setFitHeight(size - 2);
        picture.setSmooth(true);
        picture.relocate(1, 1);
        Circle round = new Circle((size - 2) / 2, (size - 2) / 2, size / 2 - 2);
        picture.setClip(round);
        this.sign.relocate(size - sign * 0.86, size - sign * 0.9);
        getChildren().addAll(ground, picture, this.sign);
        setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        setAccessibleText(Rider.of(color).title());
        restyle();
    }

    /** Paints it again when the colours have changed. */
    void restyle() {
        Color now = art.palette().player(color);
        if (!now.equals(own)) {
            own = now;
            shown = null;
            ground.setFill(now.deriveColor(0, 0.55, 1.25, 0.32));
            ground.setStroke(now);
            ground.setStrokeWidth(Math.max(1.2, size / 32));
            for (Mood m : Mood.values()) {
                RiderPortraits.request(Rider.of(color), own, m, (int) Math.ceil(size * 2));
            }
        }
        var g = sign.getGraphicsContext2D();
        g.clearRect(0, 0, sign.getWidth(), sign.getHeight());
        art.paintEmblem(g, color, sign.getWidth() / 2, sign.getHeight() / 2, sign.getWidth() / 2 - 1);
        show(left > 0 && shown != null ? shown : rest);
    }

    /** The mood between reactions. */
    void rest(Mood mood) {
        rest = mood;
        if (left <= 0) {
            show(mood);
        }
    }

    void react(Mood mood) {
        left = REACTION;
        show(mood);
    }

    void tick(double dt) {
        if (left > 0) {
            left -= dt;
            if (left <= 0) {
                show(rest);
            }
        }
    }

    Mood shown() {
        return shown;
    }

    private void show(Mood mood) {
        if (mood != shown) {
            shown = mood;
            picture.setImage(RiderPortraits.of(Rider.of(color), own, mood, (int) Math.ceil(size * 2)));
        }
    }
}
