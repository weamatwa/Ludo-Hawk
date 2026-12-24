package View.skybound.app;

import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.transform.Affine;
import javafx.scene.transform.NonInvertibleTransformException;

/**
 * A camera that circles a point: turn, tilt, distance. It glides to where it is wanted. {@link #project} says where a
 * point of the world is on the screen, for the names and marks drawn over the 3D scene.
 */
final class OrbitCamera {

    /** The vertical view angle in degrees. */
    static final double VIEW_ANGLE = 34;
    static final double LOWEST = 3;
    static final double HIGHEST = 70;
    static final double NEAREST = 900;
    static final double FARTHEST = 6500;
    private static final double NEAR_CLIP = 40;

    private Point3D target = Point3D.ZERO;
    private Point3D wantedTarget = Point3D.ZERO;
    private double yaw;
    private double wantedYaw;
    private double pitch = 15;
    private double wantedPitch = 15;
    private double distance = 4000;
    private double wantedDistance = 4000;
    /** While a board arrives: so many degrees higher, and so many times farther away, than where the camera is. */
    private double higher;
    private double farther = 1;
    private final Affine place = new Affine();

    /** Goes there at once. */
    void place(Point3D target, double yaw, double pitch, double distance) {
        glide(target, yaw, pitch, distance);
        this.target = wantedTarget;
        this.yaw = wantedYaw;
        this.pitch = wantedPitch;
        this.distance = wantedDistance;
        update(0);
    }

    /** Goes there over the next frames. */
    void glide(Point3D target, double yaw, double pitch, double distance) {
        wantedTarget = target;
        wantedYaw = yaw;
        wantedPitch = clamp(pitch, LOWEST, HIGHEST);
        wantedDistance = clamp(distance, NEAREST, FARTHEST);
    }

    void turn(double yawBy, double pitchBy) {
        wantedYaw += yawBy;
        wantedPitch = clamp(wantedPitch + pitchBy, LOWEST, HIGHEST);
    }

    /** {@code steps} above 0 go away, below 0 come nearer. */
    void zoom(double steps) {
        wantedDistance = clamp(wantedDistance * Math.pow(1.12, steps), NEAREST, FARTHEST);
    }

    double wantedYaw() {
        return wantedYaw;
    }

    double wantedPitch() {
        return wantedPitch;
    }

    double wantedDistance() {
        return wantedDistance;
    }

    /** One frame. {@code sway} turns the picture a little more, in degrees, without changing where it is wanted. */
    void tick(double dt, double seconds, double sway) {
        target = new Point3D(Ease.approach(target.getX(), wantedTarget.getX(), dt, seconds),
                Ease.approach(target.getY(), wantedTarget.getY(), dt, seconds),
                Ease.approach(target.getZ(), wantedTarget.getZ(), dt, seconds));
        yaw = Ease.approach(yaw, wantedYaw, dt, seconds);
        pitch = Ease.approach(pitch, wantedPitch, dt, seconds);
        distance = Ease.approach(distance, wantedDistance, dt, seconds);
        update(sway);
    }

    /**
     * How the board comes in on the menu: seen from high above and far away, turning, until it stands in its place.
     *
     * @param left 1 at the start, 0 when it has arrived
     * @return how many degrees it is still turned away
     */
    double arrive(double left) {
        higher = left * (HIGHEST - pitch);
        farther = 1 + 2.2 * left;
        return left * 260;
    }

    private void update(double sway) {
        Affine a = new Affine();
        a.appendTranslation(target.getX(), target.getY(), target.getZ());
        a.appendRotation(yaw + sway, Point3D.ZERO, new Point3D(0, 1, 0));
        a.appendRotation(-pitch - higher, Point3D.ZERO, new Point3D(1, 0, 0));
        a.appendTranslation(0, 0, -distance * farther);
        place.setToTransform(a);
    }

    /** For the JavaFX camera; it follows this one. */
    Affine transform() {
        return place;
    }

    /** How far {@code p} is in front of the viewer. */
    double depth(Point3D p) {
        return local(p).getZ();
    }

    /** Where {@code p} is on a screen of this size, or null when it is behind the viewer. */
    Point2D project(Point3D p, double width, double height) {
        Point3D l = local(p);
        if (l.getZ() < NEAR_CLIP) {
            return null;
        }
        double k = height / 2 / Math.tan(Math.toRadians(VIEW_ANGLE / 2)) / l.getZ();
        return new Point2D(width / 2 + l.getX() * k, height / 2 + l.getY() * k);
    }

    private Point3D local(Point3D p) {
        try {
            return place.inverseTransform(p);
        } catch (NonInvertibleTransformException e) {
            throw new IllegalStateException(e); // turns and moves can always be undone
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
