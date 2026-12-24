package Analysis.proof;

import Model.DiceStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * How often every number of steps came up, beside how often it should. The expected share is counted from the faces:
 * each pair of step die and multiplier die is equally likely. Immutable, so another thread can read it at any time.
 */
public final class DiceCount {

    private final List<Integer> steps;
    private final double[] expected;
    private final long[] counts;
    private final long rolls;

    private DiceCount(List<Integer> steps, double[] expected, long[] counts, long rolls) {
        this.steps = steps;
        this.expected = expected;
        this.counts = counts;
        this.rolls = rolls;
    }

    /** No rolls yet, for dice with these multiplier faces (0: the step die alone). */
    public static DiceCount empty(int multiplierFaces) {
        Map<Integer, Integer> ways = new TreeMap<>();
        int all = 0;
        for (int step = 1; step <= Model.StepDie.FACES; step++) {
            for (int m = Math.min(1, multiplierFaces); m <= multiplierFaces; m++) {
                ways.merge(new Model.DiceRoll(step, m).steps(), 1, Integer::sum);
                all++;
            }
        }
        double[] share = new double[ways.size()];
        int i = 0;
        for (int w : ways.values()) {
            share[i++] = (double) w / all;
        }
        return new DiceCount(List.copyOf(new ArrayList<>(ways.keySet())), share, new long[share.length], 0);
    }

    /** These counts and {@code n} more rolls of {@code dice}, rolled by the model's own dice classes. */
    public DiceCount roll(DiceStrategy dice, int n) {
        long[] next = counts.clone();
        for (int i = 0; i < n; i++) {
            next[steps.indexOf(dice.roll().steps())]++;
        }
        return new DiceCount(steps, expected, next, rolls + n);
    }

    /** The possible numbers of steps, smallest first. */
    public List<Integer> steps() {
        return steps;
    }

    public long rolls() {
        return rolls;
    }

    /** The share outcome {@code i} should have, 0 to 1. */
    public double expected(int i) {
        return expected[i];
    }

    /** The share outcome {@code i} had, 0 to 1. */
    public double rolled(int i) {
        return rolls == 0 ? 0 : (double) counts[i] / rolls;
    }

    /** The largest distance between a rolled and an expected share. */
    public double largestGap() {
        double gap = 0;
        for (int i = 0; i < counts.length; i++) {
            gap = Math.max(gap, Math.abs(rolled(i) - expected[i]));
        }
        return gap;
    }

    /** Pearson's chi-square: the sum of (rolled - expected)² / expected over the counts. */
    public double chiSquare() {
        double sum = 0;
        for (int i = 0; i < counts.length && rolls > 0; i++) {
            double e = expected[i] * rolls;
            sum += (counts[i] - e) * (counts[i] - e) / e;
        }
        return sum;
    }

    /** How often fair dice give a chi-square at least this large. Near 0 means the dice are probably not fair. */
    public double pValue() {
        return chance(chiSquare(), counts.length - 1);
    }

    /** The upper tail of the chi-square distribution: 1 - P(k/2, x/2), with the series of the incomplete gamma. */
    static double chance(double x, int freedom) {
        if (x <= 0) {
            return 1;
        }
        double a = freedom / 2.0;
        double h = x / 2;
        if (h > a + 60 + 12 * Math.sqrt(a)) {
            return 0; // so far out that the series would only add rounding errors
        }
        double term = 1 / a;
        double sum = term;
        for (int n = 1; n < 2000 && term > sum * 1e-15; n++) {
            term *= h / (a + n);
            sum += term;
        }
        // gamma(k/2) from gamma(1/2) or gamma(1), upwards
        double logGamma = freedom % 2 == 0 ? 0 : Math.log(Math.PI) / 2;
        for (double g = freedom % 2 == 0 ? 1 : 0.5; g < a; g++) {
            logGamma += Math.log(g);
        }
        return Math.max(0, Math.min(1, 1 - sum * Math.exp(a * Math.log(h) - h - logGamma)));
    }
}
