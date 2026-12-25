package View.skybound.app;

import javafx.geometry.Point3D;
import javafx.geometry.Rectangle2D;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on the {@link SkyPodium} stands and when it comes. The islands get as large as the window allows
 * while the lower part stays free for the card. No JavaFX nodes here, so the tests can look at every window size.
 */
final class PodiumPlan {

    /** How much of an island's size its picture needs to each side of its middle. */
    static final double HALF_WIDTH = 0.43;
    /** How tall a rider is, with its crest, on an island of size 1. */
    static final double RIDER = 0.52;
    /** From the deck up to the highest crest, and down to the lowest rock, on an island of size 1. */
    static final double ABOVE = 0.55;
    static final double BELOW = 0.70;
    /** The name begins here, over the last thin tip of the rock; in a low window higher, for larger islands. */
    private static final double NAME_AT = 0.57;
    private static final double NAME_HIGHER = 0.45;
    /** The plate of a name with 15 letters, in pixels at scale 1. */
    private static final double LONG_NAME = 190;
    /** Islands smaller than this, in pixels, are small. */
    private static final double SMALL = 230;

    private static final double RISE = 1.25;
    private static final double STEP = 0.55;
    private static final double FIRST = 0.35;
    /** The winner lets them wait a little. */
    private static final double PAUSE = 0.2;
    /** After the winner stands: the bow of the others, and the rest of the hawk's circle. */
    private static final double AFTERGLOW = 1.4;
    private static final double CIRCLE = 2.0;
    /** Seconds for one of the wide circles the hawk stays in. */
    private static final double WIDE = 18;

    /** Size, and how much lower than the winner a place is, for rank 1 to 4. */
    private static final double[] SIZES = {1.15, 1.0, 0.92, 0.76};
    private static final double[] LOWER = {0, 0.26, 0.38, 0.45};
    /** Pairs: the second pair is smaller, so that four islands fit. */
    private static final double[] PAIR_SIZES = {1.0, 0.80};

    /**
     * One place at rest, in pixels of the window.
     *
     * @param x the middle of the island
     * @param deck the height of its top
     * @param size the island's size: the deck is 0.8 of it wide
     * @param name the room for its number, sign and name
     */
    record Spot(int rank, double x, double deck, double size, Rectangle2D name) {

        /** What the island and its rider cover. */
        Rectangle2D body() {
            return new Rectangle2D(x - HALF_WIDTH * size, deck - ABOVE * size, 2 * HALF_WIDTH * size,
                    (ABOVE + BELOW) * size);
        }
    }

    /**
     * The hawk, seen from the winner's deck, for an island of size 1: x to the right, y down, z away from the viewer.
     *
     * @param heading radians, 0 to the right, growing to the back
     * @param climb degrees
     */
    record Flight(Point3D at, double heading, double climb, double bank, double beat, double effort) { }

    private final List<Spot> spots;
    private final Rectangle2D free;
    /** The winner's middle: between the two winners of a pair. */
    private final double middle;
    private final int steps;
    /** How far to each side the hawk's wide circle goes, for an island of size 1. */
    private final double wide;
    private final double letters;
    private final boolean pairs;

    /**
     * @param count how many places, 2 to 4
     * @param pairs two against two: places 1 and 2 belong together, and 3 and 4
     * @param ui the scale of the texts
     */
    PodiumPlan(int count, boolean pairs, double width, double height, double ui) {
        this.pairs = pairs && count == 4;
        double part = Math.min(height * 0.6, Math.max(height * 0.3, 210 * ui));
        free = new Rectangle2D(0, height - part, width, part);
        steps = this.pairs ? 2 : count;

        double edge = 14;
        double[] across = across(count);
        double reach = 0;
        for (int i = 0; i < count; i++) {
            reach = Math.max(reach, Math.abs(across[i]) + HALF_WIDTH * size(i));
        }
        double most = (width / 2 - edge) / reach;
        double at = NAME_AT;
        double unit = Math.min(most, fitting(count, free.getMinY() - 2 * edge - nameHeight(ui), at));
        if (unit < SMALL) {
            at = NAME_HIGHER;
            unit = Math.min(most, fitting(count, free.getMinY() - 2 * edge - nameHeight(ui), at));
        }
        // beside large islands the names may be larger too
        letters = ui * Math.max(1, Math.min(1.3, unit / 340));
        double tall = nameHeight(letters);
        unit = Math.min(unit, fitting(count, free.getMinY() - 2 * edge - tall, at));
        // on a wide window the places move apart, but they stay one group; long names may need more room than that
        double closest = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < i; j++) {
                closest = Math.min(closest, Math.abs(across[i] - across[j]));
            }
        }
        double needed = LONG_NAME * letters / (closest * unit);
        double spread = Math.min(Math.max(this.pairs ? 1.12 : 1.4, needed), most / unit);
        double top = edge + ABOVE * size(0) * unit;

        double[] x = new double[count];
        double low = 0;
        for (int i = 0; i < count; i++) {
            x[i] = width / 2 + across[i] * unit * spread;
            low = Math.max(low, lower(i) + at * size(i));
        }
        // what is left above the highest and below the lowest is shared
        top += Math.max(0, free.getMinY() - edge - tall - top - low * unit) * 0.45;
        List<Spot> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double half = Math.min(150 * letters, Math.min(x[i], width - x[i]) - 6);
            for (int j = 0; j < count; j++) {
                if (j != i) {
                    double apart = Math.abs(x[i] - x[j]);
                    half = Math.min(half, Math.min(apart / 2 - 4, apart - HALF_WIDTH * size(j) * unit - 4));
                }
            }
            double deck = top + lower(i) * unit;
            all.add(new Spot(rank(i), x[i], deck, size(i) * unit,
                    new Rectangle2D(x[i] - half, deck + at * size(i) * unit, 2 * half, tall)));
        }
        spots = List.copyOf(all);
        middle = this.pairs ? (x[0] + x[1]) / 2 : x[0];
        wide = Math.max(0.75, Math.min(1.35, Math.min(middle, width - middle) / (size(0) * unit) - 0.15));
    }

    /** The largest islands whose names all end within {@code room} pixels. */
    private double fitting(int count, double room, double at) {
        double unit = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            unit = Math.min(unit, room / (ABOVE * size(0) + lower(i) + at * size(i)));
        }
        return unit;
    }

    /** The scale of the letters under the islands. */
    double letters() {
        return letters;
    }

    /** Two lines: the place, and the name. */
    static double nameHeight(double ui) {
        return Math.ceil(49 * ui);
    }

    private int rank(int i) {
        return pairs ? 1 + i / 2 : i + 1;
    }

    private double size(int i) {
        return pairs ? PAIR_SIZES[i / 2] : SIZES[i];
    }

    private double lower(int i) {
        return pairs ? i / 2 * 0.34 : LOWER[i];
    }

    /** The middles of the islands, from the middle of the window, for islands of size 1. */
    private double[] across(int count) {
        if (pairs) {
            return new double[]{-1.22, -0.32, 0.64, 1.36};
        }
        return switch (count) {
            case 2 -> new double[]{0.42, -0.62};
            case 3 -> new double[]{0, -1.02, 0.98};
            default -> new double[]{0, -1.05, 0.95, 1.74};
        };
    }

    /** The places, the best first. */
    List<Spot> spots() {
        return spots;
    }

    /** The part of the window that stays free for the card. */
    Rectangle2D free() {
        return free;
    }

    double middle() {
        return middle;
    }

    /** The widest gap between two islands near the winner: there the sun shows. */
    double sunX() {
        Spot a = spots.get(pairs ? 1 : 0);
        Spot b = spots.get(pairs ? 2 : 1);
        double left = Math.min(a.x(), b.x());
        double right = Math.max(a.x(), b.x());
        double leftHalf = HALF_WIDTH * (a.x() < b.x() ? a.size() : b.size());
        double rightHalf = HALF_WIDTH * (a.x() < b.x() ? b.size() : a.size());
        return (left + leftHalf + right - rightHalf) / 2;
    }

    // ---- time ----------------------------------------------------------------------------------------------------

    /** When place {@code i} begins to rise: the last place first, partners together. */
    double start(int i) {
        int before = steps - rankStep(i);
        return FIRST + STEP * before + (rankStep(i) == 1 ? PAUSE : 0);
    }

    private int rankStep(int i) {
        return pairs ? 1 + i / 2 : i + 1;
    }

    /** When place {@code i} has reached its height, near enough to be greeted. */
    double stands(int i) {
        return start(i) + RISE * 0.72;
    }

    /** From here on only the quiet life goes on. */
    double settled() {
        return stands(0) + AFTERGLOW + 0.1;
    }

    /** 0 hidden in the clouds, 1 at its height; it comes up fast and arrives softly. */
    double risen(int i, double t) {
        double left = 1 - Ease.clamp((t - start(i)) / RISE);
        return 1 - left * left * left;
    }

    /** How much of its name shows. */
    double named(int i, double t) {
        return smooth((t - stands(i) + 0.15) / 0.4);
    }

    /** The warm light on the winner. */
    double warm(double t) {
        return smooth((t - start(0) - 0.35) / 1.3);
    }

    /** How proud the winner is. */
    double proud(double t) {
        return smooth((t - stands(0)) / 0.7);
    }

    /** The others from the third place on: a short, small sigh when the winner stands, and it is over. */
    double sigh(int i, double t) {
        double k = Ease.clamp((t - stands(0) - 0.05) / (AFTERGLOW - 0.05));
        return rank(i) < 3 ? 0 : 0.5 * Math.pow(Math.sin(Math.PI * k), 2);
    }

    /** The hawk: once around the winner from below, then for good in a wide circle behind the islands. */
    Flight hawk(double t) {
        double from = settled() - CIRCLE;
        double u = Math.max(0, t - from);
        Point3D at = way(u);
        Point3D on = way(u + 0.02).subtract(at);
        double level = Math.hypot(on.getX(), on.getZ());
        double calm = smooth((u - 0.6 * CIRCLE) / (0.4 * CIRCLE));
        double again = (u - CIRCLE) % 9; // a few wing beats now and then keep it up
        double strokes = u < CIRCLE ? 0 : smooth((again - 6) / 0.5) * (1 - smooth((again - 8.2) / 0.6)) * 0.6;
        return new Flight(at, Math.atan2(on.getZ(), on.getX()), Math.toDegrees(Math.atan2(-on.getY(), level)) * 0.8,
                Ease.lerp(0.85, 0.35, calm), (0.25 + u * 1.7) % 1, Math.max(0.9 * (1 - calm), strokes));
    }

    /** Whether the hawk is there yet. */
    double hawkSeen(double t) {
        return smooth((t - settled() + CIRCLE) / 0.35);
    }

    private Point3D way(double u) {
        double k = Ease.clamp(u / CIRCLE);
        double turn = 2 * Math.PI / WIDE;
        double a = turn * u + (2 * Math.PI - turn * CIRCLE) * (1 - (1 - k) * (1 - k));
        double b = smooth((k - 0.5) / 0.5);
        double near = 0.60 + 1.5 * Math.pow(1 - k, 6);
        double x = Math.cos(a) * Ease.lerp(near, wide, b);
        double z = -Math.sin(a) * Ease.lerp(near, 0.30, b) + 0.85 * b;
        double y = Ease.lerp(0.34 - 0.64 * smooth(k / 0.45), -0.09, b);
        return new Point3D(x, y, z);
    }

    private static double smooth(double k) {
        double c = Ease.clamp(k);
        return c * c * (3 - 2 * c);
    }
}
