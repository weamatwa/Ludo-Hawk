package View.skybound.app;

import java.util.ArrayList;
import java.util.List;

/**
 * One player's race as a line in the sky: forward (x) is the game, up (-y) is the way home. The line goes through the
 * real values only. Between two of them it is straight, falls stay sharp, and long waits stay flat.
 */
public final class RibbonPath {

    /** The whole game, from the first roll to the last. */
    public static final double LENGTH = 3000;
    /** All four pieces home. */
    public static final double HEIGHT = 850;

    /** The player's share of the way home after roll {@code roll}. */
    public record Knot(int roll, double value) { }

    private final List<Knot> knots = new ArrayList<>();
    private final int last;

    /**
     * @param progress the share of the way home after every roll, 0 to 1
     * @param patience a value that stays the same for more rolls than this is drawn as a flat wait
     * @param wanted a roll that gets a point of its own, or -1
     */
    public RibbonPath(List<Double> progress, int patience, int wanted) {
        last = progress.size() - 1;
        for (int i = 0; i <= last; i++) {
            if (i == 0) {
                add(progress, 0);
                continue;
            }
            double before = progress.get(i - 1);
            double now = progress.get(i);
            if (now != before) {
                if (now < before || i - knots.get(knots.size() - 1).roll() > patience) {
                    add(progress, i - 1);
                }
                add(progress, i);
            } else if (i == wanted || i == last) {
                add(progress, i);
            }
        }
    }

    private void add(List<Double> progress, int roll) {
        if (knots.isEmpty() || knots.get(knots.size() - 1).roll() < roll) {
            knots.add(new Knot(roll, progress.get(roll)));
        }
    }

    public List<Knot> knots() {
        return knots;
    }

    public double x(double roll) {
        return last <= 0 ? -LENGTH / 2 : -LENGTH / 2 + LENGTH * roll / last;
    }

    public double y(double roll) {
        return -HEIGHT * value(roll);
    }

    /** The height of the line at {@code roll}, 0 to 1. */
    public double value(double roll) {
        for (int i = 1; i < knots.size(); i++) {
            Knot b = knots.get(i);
            if (roll == b.roll()) {
                return b.value(); // the real value, without rounding
            }
            if (roll < b.roll()) {
                Knot a = knots.get(i - 1);
                return Ease.lerp(a.value(), b.value(), Ease.clamp((roll - a.roll()) / (b.roll() - a.roll())));
            }
        }
        return knots.isEmpty() ? 0 : knots.get(knots.size() - 1).value();
    }
}
