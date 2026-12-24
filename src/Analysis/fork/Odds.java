package Analysis.fork;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the simulated futures say about the options of a fork. Option 0 is the choice really made; the others are
 * compared with it future by future, on the same dice, so luck that helps both cancels out.
 *
 * @param games futures flown for each option
 * @param wins how many of them the player won, by option
 * @param gained futures this option won and option 0 did not
 * @param lost futures option 0 won and this option did not
 */
public record Odds(int games, List<Integer> wins, List<Integer> gained, List<Integer> lost) {

    /** A difference counts only above this many standard errors (about 1 false alarm in 100). */
    static final double CLEAR = 2.6;
    /** Fewer differing futures than this prove nothing. */
    static final int FEWEST = 10;

    public Odds {
        wins = List.copyOf(wins);
        gained = List.copyOf(gained);
        lost = List.copyOf(lost);
    }

    static Odds empty(int options) {
        List<Integer> zero = Collections.nCopies(options, 0);
        return new Odds(0, zero, zero, zero);
    }

    /** One more future, with who won it for each option. */
    Odds plus(boolean[] won) {
        List<Integer> w = new ArrayList<>(wins);
        List<Integer> g = new ArrayList<>(gained);
        List<Integer> l = new ArrayList<>(lost);
        for (int i = 0; i < won.length; i++) {
            if (won[i]) {
                w.set(i, w.get(i) + 1);
            }
            if (won[i] && !won[0]) {
                g.set(i, g.get(i) + 1);
            }
            if (!won[i] && won[0]) {
                l.set(i, l.get(i) + 1);
            }
        }
        return new Odds(games + 1, w, g, l);
    }

    /** The share of futures won with {@code option}, 0 to 1. */
    public double chance(int option) {
        return games == 0 ? 0 : (double) wins.get(option) / games;
    }

    /** Half the width of the 95% interval around {@link #chance}. */
    public double margin(int option) {
        double p = chance(option);
        return games == 0 ? 0 : 1.96 * Math.sqrt(p * (1 - p) / games);
    }

    /** How much more often {@code option} wins than the choice really made, -1 to 1. */
    public double gain(int option) {
        return games == 0 ? 0 : (double) (gained.get(option) - lost.get(option)) / games;
    }

    /** Whether {@code option} and the choice really made differ by more than chance explains (McNemar's test). */
    public boolean isClear(int option) {
        int differing = gained.get(option) + lost.get(option);
        return differing >= FEWEST
                && Math.abs(gained.get(option) - lost.get(option)) > CLEAR * Math.sqrt(differing);
    }

    /**
     * The option the futures clearly favour: another one if it clearly beats the choice made, 0 if that choice clearly
     * beats all the others, and -1 when it is too close to call.
     */
    public int best() {
        int best = -1;
        boolean beatsAll = true;
        for (int i = 1; i < wins.size(); i++) {
            boolean clear = isClear(i);
            if (clear && gain(i) > 0 && (best < 0 || wins.get(i) > wins.get(best))) {
                best = i;
            }
            beatsAll &= clear && gain(i) < 0;
        }
        return best > 0 ? best : beatsAll ? 0 : -1;
    }
}
