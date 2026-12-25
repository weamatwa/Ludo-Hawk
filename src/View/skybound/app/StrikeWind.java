package View.skybound.app;

import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

import java.util.Random;

/**
 * Long soft streaks of air that rush through the band. They are painted once, in a picture whose right end continues
 * at its left end, so two copies side by side can run for ever and only have to be moved.
 */
final class StrikeWind extends Group {

    private static final int WIDE = 512;
    private static final int HIGH = 128;
    private static Image far;
    private static Image near;

    private final ImageView[] copies = new ImageView[4];

    /** Only on the JavaFX thread. */
    StrikeWind() {
        if (far == null) {
            far = paint(60, 0.55, 0.9, 0.50, 11);
            near = paint(11, 0.9, 3.0, 0.55, 5);
        }
        for (int i = 0; i < copies.length; i++) {
            copies[i] = new ImageView(i < 2 ? far : near);
            copies[i].setSmooth(true);
        }
        getChildren().addAll(copies);
    }

    /** @param run how far the near air has moved, in lengths of the picture */
    void show(double left, double top, double width, double height, double run) {
        for (int i = 0; i < copies.length; i++) {
            double wide = width * (i < 2 ? 1 : 1.5);
            double x = turn(i < 2 ? run * 0.55 : run) * wide;
            copies[i].setFitWidth(wide + 1);
            copies[i].setFitHeight(height);
            copies[i].setX(left + x - (i % 2 == 0 ? wide : 0));
            copies[i].setY(top);
        }
    }

    /** The part of {@code run} after the last whole round, 0 to 1. */
    static double turn(double run) {
        return run - Math.floor(run);
    }

    private static Image paint(int count, double longest, double thick, double strength, long seed) {
        double[] light = new double[WIDE * HIGH];
        Random r = new Random(seed);
        for (int i = 0; i < count; i++) {
            double y = r.nextDouble() * HIGH;
            double half = thick * (0.5 + r.nextDouble());
            double length = WIDE * longest * (0.35 + 0.65 * r.nextDouble());
            double from = r.nextDouble() * WIDE;
            double bright = strength * (0.35 + 0.65 * r.nextDouble());
            for (int row = (int) Math.max(0, y - 3 * half); row <= Math.min(HIGH - 1, y + 3 * half); row++) {
                double across = Math.exp(-(row - y) * (row - y) / (half * half));
                for (int k = 0; k < length; k++) {
                    double along = k / length;
                    // thin behind, brightest near its head
                    double body = along * along * Math.min(1, (1 - along) * 7);
                    light[row * WIDE + (int) (from + k) % WIDE] += bright * across * body;
                }
            }
        }
        int[] pixels = new int[light.length];
        for (int i = 0; i < pixels.length; i++) {
            int a = (int) (255 * Math.min(0.8, light[i]));
            pixels[i] = a << 24 | a << 16 | 246 * a / 255 << 8 | 223 * a / 255;
        }
        WritableImage out = new WritableImage(WIDE, HIGH);
        out.getPixelWriter().setPixels(0, 0, WIDE, HIGH, PixelFormat.getIntArgbPreInstance(), pixels, 0, WIDE);
        return out;
    }
}
