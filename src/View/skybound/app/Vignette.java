package View.skybound.app;

import View.skybound.art.Scenery;
import java.util.Arrays;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * The light of the whole game screen in one still picture between the clouds and the 3D board: warm air around the
 * sun, a soft shadow under the board (moonlight at night, when the board is the darker one) and calmer lower corners.
 * It is worked out small, once for each window size, and the graphics card enlarges it.
 */
final class Vignette {

    /** One picture point stands for this many screen pixels: everything in it is soft. */
    private static final int COARSE = 8;
    /** The last player's lines end above this, in pixels, also with the largest texts. */
    private static final double LAST_NAME = 590;

    /**
     * The colours of the three parts and how strong each is, 0 to 1.
     *
     * @param air the light around the sun
     * @param names what lies behind the players' names, so they stay readable on every cloud: light by day, dark at
     *              night
     * @param under what separates the board from the clouds
     * @param corner the lower corners
     */
    record Tone(Color air, double airShare, Color names, double namesShare,
                Color under, double underShare, Color corner, double cornerShare) {

        static Tone of(boolean night, Scenery theme) {
            if (theme != null) {
                Scenery.Sky s = theme.sky();
                Color deep = s.cloudBase().deriveColor(0, 1.25, night ? 0.5 : 0.62, 1);
                return night ? new Tone(s.glow(), 0.06, s.colors().get(0), 0.70, s.cloudLight(), 0.30, deep, 0.62)
                        : new Tone(s.glow(), 0.30, s.cloudLight().interpolate(Color.WHITE, 0.5), 0.70, deep, 0.46,
                                deep, 0.34);
            }
            return night ? new Tone(Color.web("#A9BFE8"), 0.08, Color.web("#071024"), 0.70, Color.web("#7F9FD6"), 0.34,
                    Color.web("#030817"), 0.62)
                    : new Tone(Color.web("#FFF3D6"), 0.40, Color.web("#FFF8E8"), 0.70,
                            Color.web("#17477F"), 0.48, Color.web("#1B4B80"), 0.40);
        }
    }

    private Vignette() {
    }

    /** The picture for a window whose board has its middle at ({@code x}, {@code y}) and is {@code side} wide. */
    static Image of(double w, double h, double x, double y, double side, Tone tone) {
        int across = Math.max(2, (int) Math.ceil(w / COARSE));
        int down = Math.max(2, (int) Math.ceil(h / COARSE));
        int[] pixels = new int[across * down];
        double[] corner = parts(tone.corner());
        double[] under = parts(tone.under());
        double[] names = parts(tone.names());
        double[] air = parts(tone.air());
        boolean dark = tone.names().getBrightness() < 0.5; // light may lie over the sun, but no dark over the moon
        double[] sum = new double[4]; // red, green, blue (times alpha) and alpha
        for (int j = 0; j < down; j++) {
            double py = (j + 0.5) * h / down;
            for (int i = 0; i < across; i++) {
                double px = (i + 0.5) * w / across;
                double sun = Math.hypot(px - w * 0.055, py - h * 0.07) / h;
                Arrays.fill(sum, 0);
                over(sum, corner, tone.cornerShare() * corner(px / w, py / h));
                over(sum, under, tone.underShare() * under((px - x) / side, (py - y) / side));
                over(sum, names, tone.namesShare() * names(px, py, x - side / 2, dark ? sun : 1));
                over(sum, air, tone.airShare() * air(sun));
                double grain = grain(i, j);
                int alpha = (int) Math.min(255, sum[3] * 255 + grain);
                int argb = alpha << 24;
                for (int k = 0; k < 3; k++) {
                    argb |= Math.min(alpha, (int) (sum[k] * 255 + grain)) << (16 - 8 * k);
                }
                pixels[j * across + i] = argb;
            }
        }
        WritableImage out = new WritableImage(across, down);
        out.getPixelWriter().setPixels(0, 0, across, down, PixelFormat.getIntArgbPreInstance(), pixels, 0, across);
        return out;
    }

    /** How much of the corners' colour is seen: nothing in the upper half, where dark names stand on the sky. */
    static double corner(double u, double v) {
        double across = Math.abs(u - 0.5) * 2;
        double low = smooth((v - 0.5) / 0.5);
        return low * (0.35 + 0.65 * smooth((across - 0.25) / 0.75));
    }

    /** How much of the board's shadow is seen {@code dx}, {@code dy} away from its middle, in lengths of its side. */
    static double under(double dx, double dy) {
        double a = Math.abs(dx - 0.02) / 0.76;
        double b = Math.abs(dy - 0.06) / 0.60;
        double r = Math.cbrt(a * a * a + b * b * b); // rounder than a square, squarer than a circle
        return 1 - smooth((r - 0.45) / 0.55);
    }

    /** How much of the sun's air is seen, {@code r} window heights away from the sun. */
    static double air(double r) {
        double left = 1 - smooth(r / 0.95);
        return left * left;
    }

    /** How much of the names' colour is seen on the left, up to {@code edge} where the board begins, in pixels: down
     * to the last name, with a gap for the
     * moon, {@code r} window heights away. */
    static double names(double px, double py, double edge, double r) {
        return (1 - smooth((px / edge - 0.55) / 0.75)) * smooth((r - 0.04) / 0.018)
                * (1 - smooth((py - LAST_NAME) / 200));
    }

    private static double smooth(double t) {
        double c = Ease.clamp(t);
        return c * c * (3 - 2 * c);
    }

    private static void over(double[] sum, double[] colour, double share) {
        if (share > 0) {
            for (int k = 0; k < 4; k++) {
                sum[k] = sum[k] * (1 - share) + colour[k] * share;
            }
        }
    }

    private static double[] parts(Color c) {
        return new double[]{c.getRed(), c.getGreen(), c.getBlue(), 1};
    }

    /** Rounds some points up and some down, or the soft edges would show as bands. */
    private static double grain(int i, int j) {
        int k = i * 374761393 + j * 668265263;
        k = (k ^ (k >>> 13)) * 1274126177;
        return ((k ^ (k >>> 16)) & 255) / 256.0;
    }
}
