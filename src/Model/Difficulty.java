package Model;

/** Game difficulty. The csv name is what goes into the history file. */
public enum Difficulty {
    EASY("easy", "קל"),
    MEDIUM("medium", "בינוני"),
    HARD("hard", "קשה");

    private final String csvName;
    private final String hebrewName;

    Difficulty(String csvName, String hebrewName) {
        this.csvName = csvName;
        this.hebrewName = hebrewName;
    }

    public String getCsvName() {
        return csvName;
    }

    public String getHebrewName() {
        return hebrewName;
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
        return hebrewName;
    }
}
