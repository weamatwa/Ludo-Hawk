package View.skybound.app;

import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import View.skybound.art.rider.RiderFigure;
import View.skybound.art.rider.RiderPortraits;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

/** One rider in the {@link StrikeCutIn}: a 3D figure, or flat pictures of its moods where there is no 3D. */
final class StrikeBird extends Group {

    /** The figures' own units: this much of the world is as high as the band, so head and shoulders fill it. */
    static final double VIEW = 1.12;
    /** The height of the figure that is in the middle of the band. */
    static final double EYE_LEVEL = -1.50;
    /** Pixels of the flat pictures; they are only made without 3D. */
    private static final int PICTURE = 384;

    private final Mood[] moods;
    private final RiderFigure figure;
    private final ImageView[] pictures;
    private final Translate place = new Translate();
    private final Rotate lean = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate turn = new Rotate(0, Rotate.Y_AXIS);
    private final Scale size = new Scale(1, 1, 1, 0, EYE_LEVEL, 0);

    /** @param moods what it feels, one after the other */
    StrikeBird(Rider rider, Color own, boolean solid, Mood... moods) {
        this.moods = moods;
        if (solid) {
            figure = new RiderFigure(rider, own);
            pictures = new ImageView[0];
            getChildren().add(figure.node());
            getTransforms().addAll(place, lean, size, turn);
        } else {
            figure = null;
            pictures = new ImageView[moods.length];
            for (int i = 0; i < moods.length; i++) {
                pictures[i] = new ImageView(RiderPortraits.of(rider, own, moods[i], PICTURE));
            }
            getChildren().addAll(pictures);
        }
    }

    /**
     * @param x its middle in the band, in pixels
     * @param tall the band's height in pixels
     * @param yaw below 0 it looks to the right, above to the left
     * @param tilt degrees it leans to the right
     */
    void show(double x, double tall, double larger, double yaw, double tilt) {
        if (figure == null) {
            for (ImageView v : pictures) {
                v.setFitWidth(tall * larger);
                v.setFitHeight(tall * larger);
                v.setX(x - tall * larger / 2);
                v.setY(tall / 2 - tall * larger);
                v.setScaleX(yaw < 0 ? 1 : -1);
                v.setRotate(tilt);
            }
            return;
        }
        place.setX(x * VIEW / tall);
        lean.setAngle(tilt);
        turn.setAngle(yaw);
        size.setX(larger);
        size.setY(larger);
        size.setZ(larger);
    }

    /** @param feeling 0 is the first mood, 1 the second, and so on; between them it changes from one to the next */
    void feel(double feeling, double time) {
        int from = (int) Math.max(0, Math.min(moods.length - 2, Math.floor(feeling)));
        double k = Ease.clamp(feeling - from);
        if (figure != null) {
            figure.pose(moods[from], moods[from + 1], k, time);
            return;
        }
        for (int i = 0; i < pictures.length; i++) {
            // the old picture stays below the new one, so the bird never looks half transparent
            pictures[i].setOpacity(i == from ? 1 : i == from + 1 ? k : 0);
        }
    }
}
