package View.skybound.art.rider;

import Model.PlayerColor;

/** The bird that plays for a colour. It only shows who is who; it changes nothing in the game. */
public enum Rider {
    PEACOCK("Peacock", PlayerColor.GREEN),
    HOOPOE("Hoopoe", PlayerColor.YELLOW),
    KINGFISHER("Kingfisher", PlayerColor.BLUE),
    CARDINAL("Cardinal", PlayerColor.RED);

    private final String title;
    private final PlayerColor color;

    Rider(String title, PlayerColor color) {
        this.title = title;
        this.color = color;
    }

    public String title() {
        return title;
    }

    public PlayerColor color() {
        return color;
    }

    public static Rider of(PlayerColor color) {
        for (Rider r : values()) {
            if (r.color == color) {
                return r;
            }
        }
        throw new IllegalArgumentException("no rider for " + color);
    }
}
