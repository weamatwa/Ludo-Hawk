package View;

import java.awt.Color;
import java.awt.Font;
import javax.swing.JComponent;
import Model.PlayerColor;

/** Shared colors and fonts so every screen looks the same. */
public final class Theme {

    public static final Color BACKGROUND = new Color(0xF3F5F9);
    public static final Color SURFACE = Color.WHITE;
    public static final Color BORDER = new Color(0xD5DBE5);
    public static final Color TEXT = new Color(0x1B2230);
    public static final Color MUTED = new Color(0x5F6B7D);
    public static final Color ACCENT = new Color(0x2E4C8F);
    public static final Color ACCENT_HOVER = new Color(0x3A5DA8);
    public static final Color ERROR = new Color(0xC2372F);

    public static final Color GREEN = new Color(0x2E9E57);
    public static final Color YELLOW = new Color(0xE2B000);
    public static final Color BLUE = new Color(0x2F6FD6);
    public static final Color RED = new Color(0xD23B3B);

    public static final Color BOARD_LINE = new Color(0xC3CBD8);
    public static final Color STAR = new Color(0xF2B705);

    private static final String FAMILY = "Segoe UI";

    private Theme() {
    }

    public static Font title(float size) {
        return new Font(FAMILY, Font.BOLD, Math.round(size));
    }

    public static Font body(float size) {
        return new Font(FAMILY, Font.PLAIN, Math.round(size));
    }

    public static Font bold(float size) {
        return new Font(FAMILY, Font.BOLD, Math.round(size));
    }

    public static Font mono(float size) {
        return new Font("Consolas", Font.BOLD, Math.round(size));
    }

    /** Blends {@code c} toward white. 0 keeps the color, 1 gives white. */
    public static Color lighter(Color c, double amount) {
        return mix(c, Color.WHITE, amount);
    }

    public static Color darker(Color c, double amount) {
        return mix(c, Color.BLACK, amount);
    }

    private static Color mix(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /**
     * Shows the component's text exactly as typed. Swing draws a text starting with "&lt;html&gt;" as markup, and player
     * names are typed by the players: a name like "&lt;html&gt;&lt;font size=7&gt;Mor" must show as those characters, not
     * as a huge "Mor" that pushes Leave Game off the screen. Call it before the text is set.
     */
    public static <T extends JComponent> T plainText(T component) {
        component.putClientProperty("html.disable", Boolean.TRUE);
        return component;
    }

    public static Color of(PlayerColor color) {
        switch (color) {
            case GREEN:
                return GREEN;
            case YELLOW:
                return YELLOW;
            case BLUE:
                return BLUE;
            default:
                return RED;
        }
    }
}
