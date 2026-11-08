package Model;

/** The four player colors, listed in board order (clockwise from the top left corner). */
public enum PlayerColor {
    GREEN("ירוק"),
    YELLOW("צהוב"),
    BLUE("כחול"),
    RED("אדום");

    private final String hebrewName;

    PlayerColor(String hebrewName) {
        this.hebrewName = hebrewName;
    }

    public String getHebrewName() {
        return hebrewName;
    }

    @Override
    public String toString() {
        return hebrewName;
    }
}
