package View;

import java.awt.Color;
import java.awt.Font;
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
