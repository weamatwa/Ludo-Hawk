package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.art.Look.Style;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** The painted faces of the dice in every style, checked as plain pixels without a window. */
class DieSkinsTest {

    private static final int[] SIX = DieShape.values(6);

    /** Average brightness (WCAG relative luminance) of the pips or of the flat middle of the faces round them. */
    private static double light(Style style, boolean multiplier, boolean pips) {
        int[] skin = DieShape.skin(SIX, multiplier, style);
        boolean[] mask = DieShape.pipMask(SIX, DieShape.PX);
        double sum = 0;
        int count = 0;
        for (int i = 0; i < skin.length; i++) {
            int x = i % (DieShape.COLUMNS * DieShape.PX) % DieShape.PX;
            int y = i / (DieShape.COLUMNS * DieShape.PX) % DieShape.PX;
            int margin = DieShape.PX / 7;
            boolean middle = Math.min(x, y) > margin && Math.max(x, y) < DieShape.PX - margin;
            if (middle && mask[i] == pips) {
                sum += luminance(skin[i]);
                count++;
            }
        }
        return sum / count;
    }

    private static double luminance(int argb) {
        return 0.2126 * linear(argb >> 16) + 0.7152 * linear(argb >> 8) + 0.0722 * linear(argb);
    }

    private static double linear(int channel) {
        double c = (channel & 255) / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double contrast(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    @Test
    @DisplayName("the plain dice are painted exactly as before there were styles")
    void plainUnchanged() {
        // hash codes of the pixels, taken from the version before the store
        int[][] sets = {new int[6], DieShape.values(3), SIX};
        int[] step = {1802731393, -125512191, -1457314559};
        int[] multiplier = {1218483713, 1528521089, 944550209};
        int[] bumps = {-1968209919, -180123007, -731364159};
        for (int i = 0; i < sets.length; i++) {
            assertEquals(step[i], Arrays.hashCode(DieShape.skin(sets[i], false, Style.PLAIN)));
            assertEquals(multiplier[i], Arrays.hashCode(DieShape.skin(sets[i], true, Style.PLAIN)));
            assertEquals(bumps[i], Arrays.hashCode(DieShape.bump(sets[i])));
        }
    }

    @Test
    @DisplayName("pips stand out on both dice in every style")
    void pipsStandOut() {
        for (Style style : Style.values()) {
            for (boolean multiplier : new boolean[]{false, true}) {
                double c = contrast(light(style, multiplier, true), light(style, multiplier, false));
                assertTrue(c > 5.5, style + (multiplier ? " multiplier " : " step ") + c);
            }
        }
    }

    @Test
    @DisplayName("no crack, star or leaf close to a pip comes near its brightness")
    void calmRoundPips() {
        int wide = DieShape.COLUMNS * DieShape.PX;
        boolean[] mask = DieShape.pipMask(SIX, DieShape.PX);
        for (Style style : Style.values()) {
            for (boolean multiplier : new boolean[]{false, true}) {
                int[] skin = DieShape.skin(SIX, multiplier, style);
                double pips = light(style, multiplier, true);
                double worst = 99;
                for (int i = 0; i < mask.length; i++) {
                    // four to six pixels beside a pip: past its soft edge and its rim
                    int x = i % wide;
                    if (!mask[i] && x > 6 && x < wide - 7
                            && (mask[i - 6] && !mask[i - 4] || mask[i + 6] && !mask[i + 4])) {
                        worst = Math.min(worst, contrast(luminance(skin[i]), pips));
                    }
                }
                assertTrue(worst > 4.5, style + (multiplier ? " multiplier " : " step ") + worst);
            }
        }
    }

    @Test
    @DisplayName("the flat painted dice have the same strong contrast")
    void flatPipsStandOut() {
        for (Style style : Style.values()) {
            for (boolean multiplier : new boolean[]{false, true}) {
                if (style != Style.PLAIN) {
                    DieSkins.Paint p = DieSkins.paint(style, multiplier);
                    for (Color ground : new Color[]{p.body(), p.rim()}) {
                        double c = contrast(luminance(p.pip()), luminance(ground));
                        assertTrue(c > 5.5, style + (multiplier ? " multiplier " : " step ") + c);
                    }
                }
            }
        }
    }

    private static double luminance(Color c) {
        return luminance((int) Math.round(c.getRed() * 255) << 16 | (int) Math.round(c.getGreen() * 255) << 8
                | (int) Math.round(c.getBlue() * 255));
    }

    @Test
    @DisplayName("every style has dice of its own")
    void noTwoStylesAlike() {
        Set<Integer> seen = new HashSet<>();
        for (Style style : Style.values()) {
            assertTrue(seen.add(Arrays.hashCode(DieShape.skin(SIX, false, style))), style + " step");
            assertTrue(seen.add(Arrays.hashCode(DieShape.skin(SIX, true, style))), style + " multiplier");
        }
    }

    @Test
    @DisplayName("the step die is light and the multiplier die dark in every style")
    void twoDifferentDice() {
        for (Style style : Style.values()) {
            double step = light(style, false, false);
            double multiplier = light(style, true, false);
            assertTrue(step > multiplier && contrast(step, multiplier) > 6, style + " " + step + " " + multiplier);
        }
    }
}
