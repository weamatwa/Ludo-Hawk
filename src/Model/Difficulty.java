package Model;

/** Game difficulty. The csv name is what goes into the history file. */
public enum Difficulty {
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard");

    private final String csvName;
    private final String label;

    Difficulty(String csvName, String label) {
        this.csvName = csvName;
        this.label = label;
    }

    public String getCsvName() {
        return csvName;
    }

    /** Returns null if the name doesn't match any level. */
    public static Difficulty fromCsv(String name) {
        for (Difficulty d : values()) {
            if (d.csvName.equalsIgnoreCase(name.trim())) {
                return d;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return label;
    }
}
