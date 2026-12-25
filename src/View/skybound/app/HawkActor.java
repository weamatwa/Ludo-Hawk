package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Point2D;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The living hawk: where it is, how it flies, and the pose the art draws each frame. Pure display; it never touches
 * the game.
 * <p>
 * It flies through a queue of waypoints with smooth steering: it turns at a limited rate and banks into the turn,
 * flaps while climbing or slow and glides otherwise, slows down and folds its wings to land, and while perched turns
 * its head toward the cursor (or toward the player whose turn it is). Everything is time-based, so it looks the same
 * at any frame rate.
 */
public final class HawkActor {

    /** A point to fly to, at an altitude (0 on the board, 1 high), landing there or passing through. */
    public record Waypoint(Point2D at, double altitude, boolean land) { }

    /** A short answer of the sitting hawk to what just happened; a later one is the more important. */
    public enum Reaction {
        /** A right answer: a nod. */
        NOD(0.7),
        /** A wrong answer: it shakes its head. */
        SHAKE(0.8),
        /** A six: it opens its wings and beats them. */
        FLAP(0.8),
        /** A piece is home: a longer beat, standing tall. */
        PROUD(1.0);

        final double seconds;

        Reaction(double seconds) {
            this.seconds = seconds;
        }
    }

    private enum Mode { PERCHED, FLYING, HIDDEN }

    /** Where the sitting hawk's body points: half toward the viewer, and to the right or the left. */
    private static final double REST_RIGHT = 0.5;
    private double rest = REST_RIGHT;

    private Mode mode = Mode.PERCHED;
    private final Deque<Waypoint> route = new ArrayDeque<>();
    private double x;
    private double y;
    private double heading = -Math.PI / 2;
    private double speed;
    private double altitude;
    private double fold = 1;
    private double bank;
    private double wingPhase = 0.25;
    private double flapping;
    private double headTurn;
    private double alpha = 1;
    /** 1 with the legs out and the body raised, to land and to sit. */
    private double landing = 1;
    private double perchedFor;
    private double flapBurst;
    private boolean placed;
    private Reaction reaction;
    private double reactedFor;
    /** 1 while it stares at a piece that can be captured: leaning forward, the wings half open. */
    private double alert;
    private boolean alerted;
    /** Only for the look of the flight (when it beats its wings); never for anything in the game. */
    private final java.util.Random cosmetic = new java.util.Random(11);

    /** Puts the hawk perched at {@code p} at once (a new game, a resize). */
    public void placeAt(Point2D p) {
        x = p.getX();
        y = p.getY();
        mode = Mode.PERCHED;
        route.clear();
        altitude = 0;
        fold = 1;
        speed = 0;
        alpha = 1;
        heading = rest;
        placed = true;
        reaction = null;
        alert = 0;
    }

    /** Reacts where it sits. In the air, or during a more important reaction, it goes on with what it does. */
    public void react(Reaction r) {
        if (mode == Mode.PERCHED && (reaction == null || r.compareTo(reaction) >= 0)) {
            reaction = r;
            reactedFor = 0;
        }
    }

    /** What it is reacting to now, or null. */
    Reaction reaction() {
        return reaction;
    }

    /** Whether it sees a piece it could take: it stares at it until told otherwise. */
    public void setAlert(boolean on) {
        alerted = on;
    }

    /** From 0 to 1 and back in {@code beats} waves, over the time of the reaction. */
    private double wave(double beats) {
        return reaction == null ? 0 : Math.pow(Math.sin(Math.PI * beats * reactedFor / reaction.seconds), 2);
    }

    public boolean isPlaced() {
        return placed;
    }

    public Point2D position() {
        return new Point2D(x, y);
    }

    public double heading() {
        return heading;
    }

    public boolean isPerched() {
        return mode == Mode.PERCHED;
    }

    public boolean isHidden() {
        return mode == Mode.HIDDEN;
    }

    public double perchedFor() {
        return mode == Mode.PERCHED ? perchedFor : 0;
    }

    /** Replaces the route: the hawk takes off (if perched) and flies it. */
    public void fly(List<Waypoint> waypoints) {
        if (mode == Mode.HIDDEN || waypoints.isEmpty()) {
            return;
        }
        route.clear();
        route.addAll(waypoints);
        if (mode == Mode.PERCHED) {
            mode = Mode.FLYING;
            reaction = null;
            flapBurst = 0.9; // a few strong beats to take off
            speed = Math.max(speed, 1);
        }
    }

    /** Another animation (the Hawk Dive) draws the bird for now. */
    public void hide() {
        mode = Mode.HIDDEN;
        reaction = null;
        route.clear();
    }

    /** Back from another animation, flying from {@code p}. */
    public void resumeAt(Point2D p, double heading, double altitude, List<Waypoint> then) {
        x = p.getX();
        y = p.getY();
        this.heading = heading;
        mode = Mode.FLYING;
        this.altitude = altitude;
        fold = 0;
        bank = 0;
        speed = 0;
        alpha = 1;
        route.clear();
        route.addAll(then);
        flapBurst = 0.8;
    }

    /**
     * One frame.
     *
     * @param cell the board's cell size, the hawk's unit of distance
     * @param lookAt where a perched hawk looks (a piece in danger, else the moving one), or null
     */
    public void tick(double dt, double cell, Point2D lookAt, boolean reducedMotion) {
        if (mode == Mode.HIDDEN) {
            return;
        }
        if (reducedMotion && mode == Mode.FLYING) {
            // no flight with reduced motion: it simply appears where it was going
            Waypoint last = route.peekLast();
            if (last != null) {
                x = last.at().getX();
                y = last.at().getY();
            }
            route.clear();
            land();
        }
        if (mode == Mode.PERCHED) {
            perchedFor += dt;
            if (reducedMotion) {
                reaction = null;
            }
            if (reaction != null && (reactedFor += dt) >= reaction.seconds) {
                reaction = null;
            }
            alert = Ease.approach(alert, alerted && !reducedMotion ? 1 : 0, dt, 0.35);
            boolean beating = reaction == Reaction.FLAP || reaction == Reaction.PROUD;
            fold = Ease.approach(fold, beating ? 0.1 : 1 - 0.3 * alert, dt, beating ? 0.12 : 0.3);
            altitude = Ease.approach(altitude, 0, dt, 0.3);
            bank = Ease.approach(bank, 0, dt, 0.3);
            if (beating) {
                wingPhase = (wingPhase + dt * 2.6) % 1;
            } else {
                wingPhase = Ease.approach(wingPhase, 0.25, dt, 0.3);
            }
            flapping = Ease.approach(flapping, beating ? 1 : 0, dt, 0.2);
            landing = Ease.approach(landing, 1, dt, 0.3);
            heading = wrap(heading + Ease.approach(0, wrap(rest - heading), dt, 0.9));
            double wanted = 0;
            if (lookAt != null) {
                double a = Math.atan2(lookAt.getY() - y, lookAt.getX() - x);
                wanted = Math.max(-1, Math.min(1, wrap(a - heading) / 0.9));
            }
            if (reaction == Reaction.SHAKE) {
                headTurn = 0.6 * Math.sin(4 * Math.PI * reactedFor / reaction.seconds);
            } else {
                headTurn = Ease.approach(headTurn, reducedMotion ? 0 : wanted, dt, alerted ? 0.25 : 0.45);
            }
            return;
        }
        perchedFor = 0;
        Waypoint w = route.peekFirst();
        if (w == null) {
            // nowhere to go: circle gently where it is until told
            w = new Waypoint(new Point2D(x + Math.cos(heading + 0.6) * cell * 3, y + Math.sin(heading + 0.6) * cell * 3),
                    0.8, false);
        }
        double dx = w.at().getX() - x;
        double dy = w.at().getY() - y;
        double dist = Math.hypot(dx, dy);
        double cruise = cell * 5.2;
        double target = w.land() ? Math.max(cell * 1.4, Math.min(cruise, dist * 1.6)) : cruise;
        speed = Ease.approach(speed, target, dt, 0.8);
        double desired = Math.atan2(dy, dx);
        double turn = wrap(desired - heading);
        double maxTurn = (w.land() && dist < cell * 3 ? 3.4 : 2.0) * dt;
        double step = Math.max(-maxTurn, Math.min(maxTurn, turn));
        heading = wrap(heading + step);
        bank = Ease.approach(bank, Math.max(-1, Math.min(1, step / Math.max(1e-6, dt) / 2.0)), dt, 0.35);
        x += Math.cos(heading) * speed * dt;
        y += Math.sin(heading) * speed * dt;
        double wantedAlt = w.land() ? Math.min(0.7, dist / (cell * 5)) : w.altitude();
        double climb = wantedAlt - altitude;
        altitude = Ease.approach(altitude, wantedAlt, dt, 0.9);
        fold = Ease.approach(fold, w.land() && dist < cell * 1.2 ? 0.7 : 0, dt, 0.3);
        landing = Ease.approach(landing, w.land() && dist < cell * 1.6 ? 1 : 0, dt, 0.35);
        // flap while climbing, slow, taking off or in a short burst now and then; glide otherwise
        flapBurst = Math.max(0, flapBurst - dt);
        if (flapBurst == 0 && cosmetic.nextDouble() < dt / 7) {
            flapBurst = 1.1;
        }
        boolean flap = climb > 0.05 || speed < cruise * 0.7 || flapBurst > 0;
        flapping = Ease.approach(flapping, flap ? 1 : 0, dt, 0.25);
        if (flapping > 0.05) {
            wingPhase = (wingPhase + dt * 2.1 * flapping) % 1;
        } else {
            wingPhase = Ease.approach(wingPhase, 0.25, dt, 0.4);
        }
        if (dist < cell * (w.land() ? 0.25 : 0.9)) {
            route.pollFirst();
            if (w.land()) {
                x = w.at().getX();
                y = w.at().getY();
                land();
            }
        }
    }

    private void land() {
        mode = Mode.PERCHED;
        speed = 0;
        perchedFor = 0;
    }

    private static double wrap(double a) {
        while (a > Math.PI) {
            a -= 2 * Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }

    /** The side a sitting hawk faces. */
    void faceLeft(boolean left) {
        rest = left ? Math.PI - REST_RIGHT : REST_RIGHT;
    }

    /** The perch itself moves a little (the islands float): a sitting hawk goes with it. */
    void follow(Point2D perch, double dt) {
        if (mode == Mode.PERCHED) {
            x = Ease.approach(x, perch.getX(), dt, 0.12);
            y = Ease.approach(y, perch.getY(), dt, 0.12);
        }
    }

    /** The hawk to draw now. */
    HawkState state(double cell) {
        double size = Ease.lerp(HawkState.FLYING_SCALE, HawkState.PERCHED_SCALE,
                Math.max(fold, 1 - Ease.clamp(altitude * 2.5)));
        double lean = mode != Mode.PERCHED ? 0 : 20 * alert + (reaction == Reaction.NOD ? 24 * wave(2) : 0)
                - (reaction == Reaction.PROUD ? 10 * wave(1) : 0);
        return new HawkState(x, y, (HawkState.STAND + HawkState.CRUISE * altitude) * cell, size * cell, heading,
                HawkState.SITTING * landing - lean, bank, wingPhase, flapping, fold, landing, 0.3 * fold, 0.3 + 0.6 * landing * (1 - fold),
                mode == Mode.PERCHED ? headTurn : 0, 0);
    }

    /** The pose to draw now. */
    public ArtKit.HawkPose pose(double cell) {
        boolean perched = mode == Mode.PERCHED;
        double scale = perched ? cell / 92.0 : cell / 70.0 * (1 + 0.25 * altitude);
        return new ArtKit.HawkPose(x, y, scale, heading, wingPhase, bank, fold, perched && fold > 0.85, headTurn,
                altitude, alpha);
    }
}
