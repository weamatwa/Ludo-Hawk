package Analysis.league;

/** The seven leagues, from the first to the highest, and what a player of each may use in a game. */
public enum League {
    BRONZE("Bronze", new Perks(0, 0, 0)),
    SILVER("Silver", new Perks(1, 0, 0)),
    GOLD("Gold", new Perks(1, 1, 0)),
    DIAMOND("Diamond", new Perks(1, 1, 1)),
    CHAMPION("Champion", new Perks(1, 2, 1)),
    LEGEND("Legend", new Perks(2, 2, 2)),
    UNREAL("Unreal", new Perks(3, 3, 3));

    /**
     * What a player may use in one game. All of it helps a person to decide; none of it touches the dice or the rules.
     *
     * @param vision Hawk Vision, more often than everyone may
     * @param hints Lucky Hint: one wrong answer of a question goes away
     * @param advice Hawk's Advice: the hawk shows the move it would make
     */
    public record Perks(int vision, int hints, int advice) {
        public static final Perks NONE = new Perks(0, 0, 0);
    }

    private final String title;
    private final Perks perks;

    League(String title, Perks perks) {
        this.title = title;
        this.perks = perks;
    }

    public String title() {
        return title;
    }

    public Perks perks() {
        return perks;
    }

    /** What is new in this league, in a few words. */
    public String news() {
        return switch (this) {
            case BRONZE -> "";
            case SILVER -> "Sharp Eyes: one more Hawk Vision each game";
            case GOLD -> "Lucky Hint: take away one wrong answer";
            case DIAMOND -> "Hawk's Advice: the hawk shows you a good move";
            case CHAMPION -> "A second Lucky Hint each game";
            case LEGEND -> "Every ability twice a game";
            case UNREAL -> "Every ability three times a game";
        };
    }
}
