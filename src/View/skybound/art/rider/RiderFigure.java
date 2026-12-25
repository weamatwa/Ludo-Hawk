package View.skybound.art.rider;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Sphere;

/**
 * A rider as a 3D figure, built in code. It stands on y = 0, up is -y, it looks towards the viewer (-z) and is
 * {@link #HEIGHT} tall. Placeholder: the real birds replace the inside, the methods stay.
 */
public final class RiderFigure {

    /** Height of a calm bird with its crest. */
    public static final double HEIGHT = 2.0;

    private final Group node = new Group();
    private final Sphere body = new Sphere(0.7);

    /** @param own the player's colour in the palette in use */
    public RiderFigure(Rider rider, Color own) {
        body.setMaterial(new PhongMaterial(own));
        body.setTranslateY(-0.7);
        Sphere head = new Sphere(0.4);
        head.setMaterial(new PhongMaterial(own.brighter()));
        head.setTranslateY(-1.6);
        node.getChildren().addAll(body, head);
    }

    public Group node() {
        return node;
    }

    /**
     * The same input always gives the same picture.
     *
     * @param k how far it is from {@code from} to {@code to}, 0 to 1
     * @param time seconds, for breathing and blinking; keep it still for a still picture
     */
    public void pose(Mood from, Mood to, double k, double time) {
        body.setScaleY(1 + 0.02 * Math.sin(time * 2));
    }
}
