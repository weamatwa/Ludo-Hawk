package Model;

/** The four player colors, listed in board order (clockwise from the top left corner). */
public enum PlayerColor {
    GREEN("Green"),
    YELLOW("Yellow"),
    BLUE("Blue"),
    RED("Red");

    private final String label;

    PlayerColor(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
