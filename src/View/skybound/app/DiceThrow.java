package View.skybound.app;

import View.skybound.art.DieShape;

import java.util.List;
import java.util.Random;

/**
 * How one die moves from the throw to rest. The end is fixed first, with the model's value on top, and the tumble is
 * added to it as turns that run out to zero; so the die can't settle on anything else. Lengths are in half edges of
 * the die, time runs from 0 (thrown) to 1 (at rest).
 */
final class DiceThrow {

    /** The die touches the table at time {@code at}; {@code force} is 0 to 1, for the sound. */
    record Contact(double at, double force) { }

    /** The hops end here; at the very end the die falls flat. */
    static final List<Contact> CONTACTS = List.of(new Contact(0.46, 1), new Contact(0.70, 0.6),
            new Contact(0.83, 0.35), new Contact(1, 0.5));

    private static final double[] APEX = {1.15, 0.4, 0.1};

    /** Where the die is: its turn (3x3, row by row), its centre over the table, and its offset from its place. */
    record Pose(double[] turn, double x, double height, double z) { }

    private final double[] rest;
    private final double yaw;
    private final double side;

    /**
     * @param yaw how the die lies on the table at rest, in radians; its sign is also the side it swings out to
     */
    DiceThrow(int value, int faces, long seed, double yaw) {
        Random r = new Random(seed);
        int[] values = DieShape.values(faces);
        int face = r.nextInt(6);
        while (values[face] != value) {
            face = (face + 1) % 6;
        }
        rest = times(turnY(r.nextInt(4) * Math.PI / 2), toTop(face));
        this.yaw = yaw;
        this.side = Math.signum(yaw);
    }

    Pose at(double time) {
        double u = Ease.clamp(time);
        double left = 1 - u;
        // whole quarter turns at the start, so the throw begins exactly where a resting die stands
        double roll = Math.toRadians(810) * Math.pow(left, 1.35);
        double twist = Math.toRadians(270) * Math.pow(Math.max(0, 1 - u / 0.7), 1.3);
        double spin = yaw + side * Math.PI / 2 * left * left;
        double[] turn = times(turnY(spin), times(turnX(roll), times(turnZ(twist), rest)));
        // the die rolls away from the player: near the end one quarter turn moves it one edge
        double z = -1.1 * Math.tanh(roll * 4 / Math.PI / 1.1) * smooth(u / 0.4);
        double x = -side * 0.35 * Math.sin(Math.PI * u);
        return new Pose(turn, x, support(turn) + hop(u), z);
    }

    /** How high the die is above the point where it would touch the table. */
    static double hop(double u) {
        double from = 0;
        for (int i = 0; i < APEX.length; i++) {
            double to = CONTACTS.get(i).at();
            if (u < to) {
                double s = (u - from) / (to - from);
                return Math.max(0, 4 * APEX[i] * s * (1 - s));
            }
            from = to;
        }
        return 0;
    }

    /** The height of the centre when the lowest corner of the turned cube touches the table. */
    private static double support(double[] m) {
        return Math.abs(m[3]) + Math.abs(m[4]) + Math.abs(m[5]);
    }

    private static double smooth(double v) {
        double s = Ease.clamp(v);
        return s * s * (3 - 2 * s);
    }

    /** The turn that brings a face to the top (y points down). */
    private static double[] toTop(int face) {
        double q = Math.PI / 2;
        return switch (face) {
            case DieShape.UP -> turnX(0);
            case DieShape.DOWN -> turnX(Math.PI);
            case DieShape.FRONT -> turnX(-q);
            case DieShape.BACK -> turnX(q);
            case DieShape.RIGHT -> turnZ(-q);
            default -> turnZ(q);
        };
    }

    private static double[] turnX(double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new double[]{1, 0, 0, 0, c, -s, 0, s, c};
    }

    private static double[] turnY(double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new double[]{c, 0, s, 0, 1, 0, -s, 0, c};
    }

    private static double[] turnZ(double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new double[]{c, -s, 0, s, c, 0, 0, 0, 1};
    }

    private static double[] times(double[] a, double[] b) {
        double[] m = new double[9];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                m[3 * r + c] = a[3 * r] * b[c] + a[3 * r + 1] * b[3 + c] + a[3 * r + 2] * b[6 + c];
            }
        }
        return m;
    }
}
