package View.skybound.app;

import View.skybound.art.HawkSculptor;
import javafx.geometry.Point2D;

/**
 * The whole capture as a function of time from 0 to 1: the hawk leaves its perch, climbs, dives on the square, closes
 * its claws, carries the piece over its island and lets go; the piece falls into its socket and bounces once or twice.
 * It holds no state, so every frame rate shows the same flight and a skip lands in the same place.
 */
final class CapturePath {

    /** How long it takes at normal speed, in seconds. */
    static final double SECONDS = 2.8;
    /** The wings are fully open. */
    private static final double OPEN = 0.12;
    /** The dive begins. */
    static final double STOOP = 0.32;
    /** The claws close on the piece. */
    static final double GRAB = 0.46;
    /** The piece leaves the square. */
    private static final double AWAY = 0.485;
    /** The claws open over the island. */
    static final double RELEASE = 0.86;
    /** The piece first touches its socket. */
    static final double TOUCH = 0.93;
    private static final double SECOND_TOUCH = 0.975;

    /** Wing beats in the whole flight. */
    private static final double BEATS = 7;

    /** One moment: the hawk, and where the piece is (on the board, and how high above it). */
    record Moment(HawkState hawk, double pieceX, double pieceY, double pieceLift) { }

    private final Point2D enter;
    private final double enterHeight;
    private final double enterHeading;
    private final double enterFold;
    private final double enterScale;
    private final Point2D target;
    private final Point2D perch;
    private final Point2D middle;
    private final double cell;

    /**
     * @param from the hawk as it is now
     * @param target the square of the capture
     * @param perch where the hawk goes afterwards
     * @param middle the middle of the board; the flight curves toward it
     */
    CapturePath(HawkState from, Point2D target, Point2D perch, Point2D middle, double cell) {
        this.enter = new Point2D(from.x(), from.y());
        this.enterHeight = from.height();
        this.enterHeading = from.heading();
        this.enterFold = from.fold();
        this.enterScale = from.scale();
        this.target = target;
        this.perch = perch;
        this.middle = middle;
        this.cell = cell;
    }

    /** How far the body is above a piece it holds, in cells. */
    static double hold() {
        return HawkSculptor.gripDepth() * HawkState.FLYING_SCALE * Math.cos(Math.toRadians(HawkStage3D.TILT)) + 0.08;
    }

    /** The moment {@code k}; {@code socket} is where the piece's socket is now (its island floats). */
    Moment at(double k, Point2D socket) {
        k = Ease.clamp(k);
        double hold = hold() * cell;
        Point2D ground;
        double heading;
        double height;
        double lift = 0;
        Point2D piece = target;
        double scale = Ease.lerp(enterScale, HawkState.FLYING_SCALE * cell, smooth(k / 0.2));
        if (k <= GRAB) {
            double u = smooth(k / GRAB);
            ground = curve(enter, target, u);
            heading = along(enter, target, Math.min(u, 0.98), enterHeading, smooth(k / 0.14));
            double high = Ease.lerp(enterHeight, ceiling(ground.getY()), smooth(k / 0.2));
            double fall = Ease.clamp((k - STOOP) / (GRAB - STOOP));
            height = Ease.lerp(high, hold, fall * fall);
        } else {
            double arrival = along(enter, target, 0.98, enterHeading, 1);
            double u = smooth((k - AWAY) / (RELEASE - AWAY));
            ground = curve(target, socket, u);
            heading = along(target, socket, Math.min(u, 0.98), arrival, smooth((k - GRAB) / 0.12));
            double room = Math.max(0, ceiling(ground.getY()) - hold);
            double up = Math.min(room, cell * 1.3) * smooth((k - AWAY) / 0.14);
            double low = Math.min(room, cell * 0.55);
            height = hold + Ease.lerp(up, low, smooth((k - RELEASE + 0.14) / 0.14));
            if (k <= RELEASE) {
                double e = Ease.clamp((k - AWAY) / (RELEASE - AWAY));
                // it swings under the claws, less and less
                double swing = cell * 0.09 * Math.sin(e * 20) * Math.exp(-2.5 * e) * smooth(e / 0.08) * (1 - e);
                piece = ground.add(swing, 0);
                lift = height - hold;
            } else {
                piece = socket;
                lift = falling(k, height - hold);
                // the hawk goes on, up and toward its perch
                double q = (k - RELEASE) / (1 - RELEASE);
                Point2D way = perch.subtract(socket);
                double far = way.magnitude();
                if (far > 1e-6) {
                    ground = socket.add(way.multiply(Math.min(far, cell * 1.4) * q * q / far));
                    heading = turn(heading, Math.atan2(way.getY(), way.getX()), smooth(q));
                }
                height = Ease.lerp(height, Math.max(height, ceiling(ground.getY())), q * q);
            }
        }
        double dive = smooth((k - STOOP + 0.03) / 0.06) * (1 - smooth((k - GRAB + 0.06) / 0.055));
        double brake = smooth((k - GRAB + 0.06) / 0.05) * (1 - smooth((k - AWAY) / 0.07));
        double sit = 1 - smooth(k / 0.08);
        double pitch = HawkState.SITTING * sit * enterFold - 46 * dive + 26 * brake + 6 * smooth((k - AWAY) / 0.1);
        double fold = Math.max(enterFold * (1 - smooth(k / OPEN)), 0.72 * dive);
        double beating = 1 - 0.75 * smooth((k - 0.2) / 0.08) + 0.75 * smooth((k - GRAB) / 0.04);
        double carry = smooth((k - GRAB) / 0.05) * (1 - smooth((k - RELEASE) / 0.08));
        double effort = smooth(k / 0.08) * beating * (1 - dive) * (1 - 0.4 * carry);
        double reach = Math.max(enterFold * (1 - smooth(k / 0.1)), smooth((k - GRAB + 0.09) / 0.07));
        reach *= 1 - 0.8 * smooth((k - RELEASE - 0.04) / 0.1);
        double grip = smooth((k - GRAB + 0.008) / 0.02) * (1 - smooth((k - RELEASE + 0.01) / 0.02));
        double wingBeat = (0.25 + k * BEATS) % 1;
        double tail = 0.3 + 0.7 * brake;
        return new Moment(new HawkState(ground.getX(), ground.getY(), height, scale, heading, pitch, 0, wingBeat,
                effort, fold, reach, grip, tail, 0, carry), piece.getX(), piece.getY(), lift);
    }

    /** How many strokes of the wings have been heard by {@code k}: each downstroke while they really beat. */
    static int strokes(double k) {
        int n = 0;
        for (int i = 0; i <= BEATS; i++) {
            double at = i / BEATS + 0.02;
            boolean beating = at < 0.2 || at > AWAY && at < 1;
            if (beating && at <= k) {
                n++;
            }
        }
        return n;
    }

    /** The highest the hawk flies over a point: lower near the top of the board, so it stays on the screen. */
    private double ceiling(double groundY) {
        double most = (HawkState.STAND + HawkState.CRUISE) * cell;
        return Math.max(hold() * cell, Math.min(most, groundY - 0.9 * cell));
    }

    /** The piece after the claws open: it falls, bounces, bounces a little, and lies still. */
    private double falling(double k, double from) {
        if (k < TOUCH) {
            double q = (k - RELEASE) / (TOUCH - RELEASE);
            return from * (1 - q * q);
        }
        double q = k < SECOND_TOUCH ? (k - TOUCH) / (SECOND_TOUCH - TOUCH) : (k - SECOND_TOUCH) / (1 - SECOND_TOUCH);
        return Math.max(0, 4 * q * (1 - q)) * cell * (k < SECOND_TOUCH ? 0.16 : 0.045);
    }

    /** From {@code a} to {@code b} in a flat arc that leans toward the middle of the board. */
    private Point2D curve(Point2D a, Point2D b, double u) {
        Point2D c = bend(a, b);
        double v = 1 - u;
        return a.multiply(v * v).add(c.multiply(2 * v * u)).add(b.multiply(u * u));
    }

    private double direction(Point2D a, Point2D b, double u, double none) {
        Point2D c = bend(a, b);
        Point2D d = c.subtract(a).multiply(1 - u).add(b.subtract(c).multiply(u));
        return d.magnitude() < 1e-6 ? none : Math.atan2(d.getY(), d.getX());
    }

    /**
     * The heading on the arc from {@code a} to {@code b} after {@code share} of the turn from {@code from}. The side it
     * turns to is chosen once, at the start of the arc, so a turn of nearly half a circle never changes its mind.
     */
    private double along(Point2D a, Point2D b, double u, double from, double share) {
        double first = direction(a, b, 0, from);
        double later = turn(0, direction(a, b, u, from) - first, 1);
        return turn(from, first, share) + later * share;
    }

    private Point2D bend(Point2D a, Point2D b) {
        Point2D mid = a.midpoint(b);
        Point2D in = middle.subtract(mid);
        double most = a.distance(b) * 0.22;
        return in.magnitude() <= most ? middle : mid.add(in.normalize().multiply(most));
    }

    private static double turn(double from, double to, double share) {
        double d = to - from;
        return from + Math.atan2(Math.sin(d), Math.cos(d)) * share;
    }

    private static double smooth(double t) {
        t = Ease.clamp(t);
        return t * t * (3 - 2 * t);
    }
}
