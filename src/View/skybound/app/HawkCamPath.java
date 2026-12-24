package View.skybound.app;

import View.skybound.art.HawkSculptor;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;

/**
 * The flight behind the hawk, for a revenge or a very big capture: over the board, a dive, and the claws close on the
 * piece. Then the board shows the rest of the capture ({@link CapturePath}, from {@link CapturePath#GRAB} on). A pure
 * function of time. Its world is the board lying flat: x to the right, z away from the viewer, y down, in the board's
 * own pixels.
 */
final class HawkCamPath {

    /** Seconds for the whole way without the slow motion. */
    private static final double PACE = 5.2;
    /** How much longer every moment takes in the middle of the slow motion, around the catch. */
    private static final double SLOW = 2.0;
    /** The camera starts beside the hawk's head and is behind it from here on. */
    private static final double BEHIND = 0.44;
    private static final double SWING = 2.3;
    /** The dive begins. */
    static final double STOOP = 0.56;
    /** The claws close on the piece. */
    static final double GRAB = 0.88;
    /** The flight is fully seen from here; before, it comes out of the mist. */
    private static final double CLEAR = 0.10;
    /** The mist closes again, and the board is behind it. */
    static final double CLOSED = 0.96;
    /** How long the flight is, in cells. */
    private static final double LENGTH = 16;
    private static final double HIGH = 3.1;
    private static final double BEATS = 10;
    /** When each thousandth of the way is reached, in seconds. */
    private static final double[] WHEN = new double[1001];

    static {
        for (int i = 1; i < WHEN.length; i++) {
            double k = (i - 0.5) / 1000;
            double slow = smooth((k - 0.78) / 0.05) * (1 - smooth((k - GRAB - 0.005) / 0.03));
            WHEN[i] = WHEN[i - 1] + PACE / 1000 * (1 + SLOW * slow);
        }
    }

    /** Seconds at normal speed. */
    static final double SECONDS = WHEN[1000];

    /**
     * One moment of the flight.
     *
     * @param hawk where the hawk's body is
     * @param heading its direction on the board, in radians as on the screen (y down)
     * @param pitch how far its beak is raised, in degrees
     * @param bank how far it leans, -1 to 1
     * @param eye where the camera is
     * @param look what the camera looks at
     * @param angle the camera's vertical angle of view, in degrees
     * @param mist how much the mist hides, 0 to 1
     * @param words how much the caption shows, 0 to 1
     */
    record Moment(Point3D hawk, double heading, double pitch, double bank, HawkSculptor.Pose pose, Point3D eye,
                  Point3D look, double angle, double mist, double words) { }

    private final Point2D target;
    private final Point2D way;
    private final Point2D side;
    private final double cell;

    /** @param from where the flight comes from: the island of the player who takes the piece */
    HawkCamPath(Point2D from, Point2D target, double cell) {
        this.target = target;
        Point2D d = target.subtract(from);
        this.way = d.magnitude() < cell ? new Point2D(0, -1) : d.normalize();
        this.side = new Point2D(-way.getY(), way.getX());
        this.cell = cell;
    }

    /** How far on its way (0 to 1) the flight is after {@code seconds}: slower around the catch. */
    static double wayAt(double seconds) {
        int i = java.util.Arrays.binarySearch(WHEN, seconds);
        if (i >= 0) {
            return i / 1000.0;
        }
        int next = -i - 1;
        if (next == 0 || next > 1000) {
            return next == 0 ? 0 : 1;
        }
        return (next - 1 + (seconds - WHEN[next - 1]) / (WHEN[next] - WHEN[next - 1])) / 1000;
    }

    /** After how many seconds {@code k} of the way is done. */
    static double secondsAt(double k) {
        return WHEN[(int) Math.round(Ease.clamp(k) * 1000)];
    }

    /** The size of the hawk: a little smaller than over the board, so more of the way ahead is seen. */
    double scale() {
        return 0.8 * HawkState.FLYING_SCALE * cell;
    }

    /** A square of the board. */
    double cell() {
        return cell;
    }

    /** How far the body is above a piece it holds. */
    double hold() {
        return HawkSculptor.gripDepth() * scale() + 0.1 * cell;
    }

    Moment at(double k) {
        k = Ease.clamp(k);
        Point3D body = body(k);
        Point3D before = body(k - 0.012);
        Point3D after = body(k + 0.012);
        Point3D move = after.subtract(before);
        double flat = Math.hypot(move.getX(), move.getZ());
        double heading = Math.atan2(-move.getZ(), move.getX());
        double slope = Math.toDegrees(Math.atan2(-move.getY(), flat));
        double brake = smooth((k - GRAB + 0.07) / 0.06) * (1 - smooth((k - GRAB - 0.03) / 0.06));
        double dive = smooth((k - STOOP) / 0.08) * (1 - smooth((k - GRAB + 0.08) / 0.07));
        double pitch = 0.8 * slope * (1 - brake) + 24 * brake;
        double bank = 0.75 * Math.cos(Math.PI * 1.15 * Ease.clamp(k / STOOP)) * (1 - smooth((k - STOOP + 0.12) / 0.2));
        double effort = (1 - smooth((k - 0.30) / 0.08) + smooth((k - GRAB) / 0.03)) * (1 - dive);
        double reach = smooth((k - GRAB + 0.10) / 0.08);
        double grip = smooth((k - GRAB + 0.006) / 0.014);
        HawkSculptor.Pose pose = new HawkSculptor.Pose((0.25 + k * BEATS) % 1, Ease.clamp(effort), 0.62 * dive,
                reach, grip, 0.25 + 0.75 * brake, 0, grip, pitch);

        // the camera hangs behind on a long string: it is where the hawk was a moment ago
        Point3D past = body(k - 0.05);
        double close = smooth((k - STOOP) / (GRAB - STOOP - 0.04));
        double back = (Ease.lerp(5.2, 4.1, smooth(k / 0.5)) - 1.5 * close) * cell;
        double above = (Ease.lerp(1.9, 1.5, smooth(k / 0.5)) - 0.3 * close) * cell;
        // first the hawk's face, then the camera swings round to its tail
        double round = 1 - smooth(k / BEHIND);
        Point2D from = way.multiply(-Math.cos(SWING * round)).add(side.multiply(Math.sin(SWING * round)))
                .multiply(back * (1 - 0.25 * round));
        above *= 1 - 0.7 * round;
        Point3D eye = new Point3D(past.getX() + from.getX(), Math.min(past.getY() - above, -1.6 * cell),
                past.getZ() - from.getY());
        Point3D ahead = new Point3D(target.getX(), -0.3 * cell, -target.getY());
        Point3D look = body.interpolate(ahead, 0.45 * (1 - round) * (1 - round) * (1 - smooth((k - GRAB) / 0.1)));
        double angle = Ease.lerp(46, 58, dive);
        double mist = k < CLEAR ? 1 - smooth((k - 0.03) / (CLEAR - 0.03)) : smooth((k - 0.925) / (CLOSED - 0.925));
        if (k > CLOSED) {
            mist = 1 - smooth((k - CLOSED - 0.005) / (1 - CLOSED - 0.005));
        }
        double words = smooth((k - 0.12) / 0.06) * (1 - smooth((k - GRAB) / 0.03));
        return new Moment(body, heading, pitch, bank, pose, eye, look, angle, mist, words);
    }

    /** Where the claws' piece is. */
    Point3D piece(double k) {
        Point3D b = body(Math.max(k, GRAB));
        return new Point3D(b.getX(), Math.min(0, b.getY() + hold()), b.getZ());
    }

    private Point3D body(double k) {
        double q = k / GRAB;
        // steady, then faster and faster in the dive; past the piece it slows and climbs
        double done = q <= 1 ? 0.8 * q + 0.2 * Math.pow(Math.max(0, q), 4) : 1 + 0.5 * (q - 1);
        double along = (done - 1) * LENGTH * cell;
        double swerve = q >= 1 ? 0 : 1.5 * cell * Math.sin(Math.PI * 1.15 * Math.max(0, k) / STOOP)
                * (1 - smooth((k - STOOP * 0.6) / (GRAB - STOOP * 0.6)));
        double height;
        if (k <= GRAB) {
            double fall = Ease.clamp((k - STOOP) / (GRAB - STOOP));
            height = Ease.lerp(HIGH * cell, hold(), fall * fall * (1.6 - 0.6 * fall));
        } else {
            height = hold() + 5.5 * cell * Math.pow((k - GRAB) / (1 - GRAB), 1.6) * 0.5;
        }
        Point2D p = target.add(way.multiply(along)).add(side.multiply(swerve));
        return new Point3D(p.getX(), -height, -p.getY());
    }

    private static double smooth(double t) {
        t = Ease.clamp(t);
        return t * t * (3 - 2 * t);
    }
}
