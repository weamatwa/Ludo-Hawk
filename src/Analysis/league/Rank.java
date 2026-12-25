package Analysis.league;

/**
 * Where a player stands: a league and its step I, II or III. Unreal, the top, has no steps. The rank follows from the
 * points alone, which ranked games add and take away.
 */
public record Rank(League league, int step) {

    /** Steps in each league below the top. */
    public static final int STEPS = 3;
    /** The highest rank, counted from 0. */
    public static final int TOP = (League.values().length - 1) * STEPS;
    private static final int FIRST = 100;
    private static final int MORE = 25;

    /** The experience at which rank number {@code index} begins: every step takes a little longer than the last. */
    public static int startOf(int index) {
        return index * FIRST + MORE * index * (index - 1) / 2;
    }

    public static Rank of(int experience) {
        int i = 0;
        while (i < TOP && experience >= startOf(i + 1)) {
            i++;
        }
        return at(i);
    }

    static Rank at(int index) {
        return new Rank(League.values()[index / STEPS], index % STEPS + 1);
    }

    /** This rank's number, from 0 (Bronze I) to {@link #TOP} (Unreal). */
    public int index() {
        return league.ordinal() * STEPS + step - 1;
    }

    /** How much of the way to the next rank is done, 0 to 1; 1 at the top. */
    public static double progress(int experience) {
        int i = of(experience).index();
        return i == TOP ? 1 : (double) (experience - startOf(i)) / (startOf(i + 1) - startOf(i));
    }

    /** "Gold II", or "Unreal". */
    public String title() {
        return league == League.UNREAL ? league.title() : league.title() + " " + "I".repeat(step);
    }
}
