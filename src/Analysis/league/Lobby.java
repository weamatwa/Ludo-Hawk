package Analysis.league;

import Analysis.flock.Personality;
import Model.Difficulty;

import java.util.Collection;
import java.util.List;

/**
 * The lobby of a ranked game. It has the rank of the highest player who comes in, so nobody can bring a strong friend
 * to an easy table. The rank sets the computer opponents, the questions and the time for a choice; everything else about
 * the game is the same for all.
 */
public record Lobby(Rank rank) {

    private static final int[] SOLO = {60, 20, -15, -35};
    private static final int DUO_WON = 45;
    private static final int DUO_LOST = -25;
    /** For every step the lobby is above a player, up to {@link #MOST_ABOVE}: more for a win, less off for a loss. */
    private static final int ABOVE = 3;
    private static final int MOST_ABOVE = 30;
    private static final int LEAST_LOSS = 5;
    private static final int RIGHT = 2;
    private static final int MOST_RIGHT = 10;

    /** The lobby for these players: the highest rank among them. */
    public static Lobby of(Collection<Rank> players) {
        return at(players.stream().mapToInt(Rank::index).max().orElse(0));
    }

    /** The lobby of rank number {@code index}; a number that is no rank becomes the nearest one. */
    public static Lobby at(int index) {
        return new Lobby(Rank.at(Math.max(0, Math.min(Rank.TOP, index))));
    }

    public String title() {
        return rank.title() + " lobby";
    }

    /** Every ranked game has the course's questions; from Diamond on they are the hard ones. */
    public Difficulty level() {
        return rank.league().compareTo(League.DIAMOND) >= 0 ? Difficulty.HARD : Difficulty.MEDIUM;
    }

    /** How long a player may think about one choice. */
    public int seconds() {
        return switch (rank.league()) {
            case BRONZE, SILVER -> 60;
            case GOLD, DIAMOND -> 45;
            default -> 30;
        };
    }

    /** The computer players for {@code seats} empty seats, one to three: the strongest of this league's three. */
    public List<Personality> opponents(int seats) {
        List<Personality> all = switch (rank.league()) {
            case BRONZE -> List.of(Personality.SPARROW, Personality.SPARROW, Personality.FALCON);
            case SILVER -> List.of(Personality.SPARROW, Personality.FALCON, Personality.OWL);
            case GOLD -> List.of(Personality.FALCON, Personality.OWL, Personality.OWL);
            case DIAMOND -> List.of(Personality.FALCON, Personality.OWL, Personality.HAWK);
            case CHAMPION -> List.of(Personality.OWL, Personality.HAWK, Personality.HAWK);
            case LEGEND, UNREAL -> List.of(Personality.HAWK, Personality.HAWK, Personality.HAWK);
        };
        return all.subList(3 - seats, 3);
    }

    /**
     * What a finished game does to a player's points.
     *
     * @param duo two against two: both partners win or lose together
     * @param place 1 to 4; in a duo 1 and 2 have won
     * @param own the player's rank number before the game
     * @param right the questions the player answered right
     */
    public int change(boolean duo, int place, int own, int right) {
        int base = duo ? place <= 2 ? DUO_WON : DUO_LOST : SOLO[place - 1];
        int above = Math.max(0, Math.min(MOST_ABOVE, ABOVE * (rank.index() - own)));
        int answers = Math.min(MOST_RIGHT, RIGHT * right);
        if (base > 0) {
            return base + above + answers;
        }
        // half as much in Bronze I, a third more at the top: a beginner climbs, and the top has to be held
        int loss = (int) Math.round(base * (0.5 + 0.8 * own / Rank.TOP));
        return Math.min(0, Math.min(-LEAST_LOSS, loss + above) + answers);
    }

    /** The most a player can lose: what leaving the game costs. */
    public int stake(boolean duo, int own) {
        return -change(duo, 4, own, 0);
    }
}
