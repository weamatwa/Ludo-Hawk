package View.skybound.art.rider;

import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * Pictures of the riders' heads and shoulders with a see-through background, made once and kept. Only on the
 * JavaFX thread. Placeholder: the real pictures replace the inside, the methods stay.
 */
public final class RiderPortraits {

    private RiderPortraits() {
    }

    /** A square picture, {@code size} pixels wide; the bird looks a little to its left (the viewer's right). */
    public static Image of(Rider rider, Color own, Mood mood, int size) {
        WritableImage w = new WritableImage(size, size);
        for (int y = size / 4; y < size; y++) {
            for (int x = size / 4; x < size * 3 / 4; x++) {
                w.getPixelWriter().setColor(x, y, own);
            }
        }
        return w;
    }

    /** Makes one picture that will be needed and is missing; false when nothing is left. Cheap enough for a frame. */
    public static boolean warm() {
        return false;
    }
}
