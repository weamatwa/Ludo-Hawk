package Analysis.league;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The rank points of everyone who has played on this computer, by name (capitals do not matter). Only ranked games
 * change them.
 * <p>
 * A ranked game begins with a stake: what it costs to leave it. The stake stays open until the game is finished or
 * left, also when the program was closed in between, and is paid when the player begins another ranked game instead.
 * A finished game counts only once, for the stake it was begun with.
 */
public final class Careers {

    private static final int MOST = 10_000_000;

    private final Map<String, Integer> experience = new TreeMap<>();
    private final Map<String, Stake> open = new TreeMap<>();
    /** A fair game: ranks are shown and earned, but nobody has abilities. */
    private boolean fair;

    /** The ranked game a player has begun, by its seed, and what leaving it costs. */
    private record Stake(long game, int loss) { }

    public int experience(String name) {
        return experience.getOrDefault(key(name), 0);
    }

    public Rank rank(String name) {
        return Rank.of(experience(name));
    }

    /** What {@code name} may use in a game now. */
    public League.Perks perks(String name) {
        return fair ? League.Perks.NONE : rank(name).league().perks();
    }

    public void earn(String name, int points) {
        if (points > 0 && !key(name).isEmpty()) {
            experience.put(key(name), (int) Math.min(MOST, (long) experience(name) + points));
        }
    }

    /** {@code name} begins a ranked game. Another one that is still open is lost by this. */
    public void begin(String name, long game, int loss) {
        Stake was = open.get(key(name));
        if (was != null && was.game() == game) {
            return;
        }
        leave(name);
        open.put(key(name), new Stake(game, loss));
    }

    /** Whether {@code name} is in this ranked game: begun, and neither finished nor left. */
    public boolean isIn(String name, long game) {
        Stake s = open.get(key(name));
        return s != null && s.game() == game;
    }

    /** A ranked game is over: {@code change} counts if the player was still in it. Nobody falls below 0. */
    public boolean finish(String name, long game, int change) {
        if (!isIn(name, game)) {
            return false;
        }
        open.remove(key(name));
        experience.put(key(name), (int) Math.max(0, Math.min(MOST, (long) experience(name) + change)));
        return true;
    }

    /** Pays the stake of the game {@code name} has left, if there is one. */
    public void leave(String name) {
        Stake s = open.get(key(name));
        if (s != null) {
            finish(name, s.game(), -s.loss());
        }
    }

    /** Forgets everyone. */
    public void clear() {
        open.clear();
        experience.clear();
    }

    public boolean isFair() {
        return fair;
    }

    public void setFair(boolean fair) {
        this.fair = fair;
    }

    /** The name as the files keep it: capitals and extra spaces do not matter. Empty when there is no name. */
    public static String key(String name) {
        return name == null ? "" : name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** One line for the switch, one for each open game, then one for each player: the points, a space, the name. */
    public List<String> toLines() {
        List<String> out = new ArrayList<>();
        out.add("fair " + fair);
        open.forEach((name, s) -> out.add("open " + s.game() + " " + s.loss() + " " + name));
        experience.forEach((name, points) -> out.add(points + " " + name));
        return out;
    }

    /** Reads the lines back; a damaged line is left out and the rest is kept. */
    public static Careers fromLines(List<String> lines) {
        Careers c = new Careers();
        for (String line : lines) {
            int space = line.indexOf(' ');
            if (space < 1) {
                continue;
            }
            String first = line.substring(0, space);
            String rest = line.substring(space + 1);
            if (first.equals("fair")) {
                c.fair = rest.strip().equals("true");
            } else if (first.equals("open")) {
                String[] f = rest.split(" ", 3);
                if (f.length == 3 && f[0].matches("-?\\d{1,18}") && f[1].matches("\\d{1,4}") && !key(f[2]).isEmpty()) {
                    c.open.put(key(f[2]), new Stake(Long.parseLong(f[0]), Integer.parseInt(f[1])));
                }
            } else if (first.matches("\\d{1,8}") && !key(rest).isEmpty()) {
                c.experience.put(key(rest), Math.min(MOST, Integer.parseInt(first)));
            }
        }
        return c;
    }
}
