package View.skybound.app;

import Model.PlayerColor;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;

/**
 * The opening's running order: where the camera is at each moment, and when the mist, the hawk, the logo and the menu
 * come and go. Pure numbers, no screen code, so the whole opening can be checked in tests.
 * <p>
 * The world uses the 3D islands' own units (an island is {@value #ISLAND} across) with y pointing down, so the camera
 * rises toward negative y. It looks along positive z.
 */
final class AscentPath {

    /** Seconds from the first frame to the finished menu. */
    static final double LENGTH = 15;
    /** The moment the camera looks down on all four islands. */
    static final double OVERLOOK = 9.6;
    static final double ISLAND = 512;
    /** The camera's vertical field of view, in degrees. */
    static final double VIEW_ANGLE = 40;
    /** How far the camera looks down at the overlook, in degrees. */
    private static final double DOWN = 24;

    private static final Track Y = new Track(0, 1150, 2, 980, 5, 250, 7.6, -590, OVERLOOK, -930, 11.4, -1040,
            LENGTH, -1900);
    private static final Track Z = new Track(0, -100, 4.5, -120, OVERLOOK, -640, LENGTH, -820);
    private static final Track PITCH = new Track(0, 6, 4.6, 0, 8.8, -DOWN, 10.8, -DOWN, 13.4, 10, LENGTH, 12);
    private static final Track MIST = new Track(0, 1, 1, 0.96, 3.8, 0);
    private static final Track WORLD = new Track(0, 1, 12.4, 1, 14.4, 0);
    private static final Track LOGO = new Track(11.8, 0, 14.0, 1);
    private static final Track ITEMS = new Track(13.2, 0, LENGTH, 1);
    private static final Track BARS = new Track(0.3, 0, 1.8, 1, 11.4, 1, 13.4, 0);
    private static final Track GLOW = new Track(3, 0, 8, 0.35, 12.8, 1, LENGTH, 0);
    private static final double HAWK_FROM = 7.8;
    private static final double HAWK_TO = 12.4;

    /**
     * One moment.
     *
     * @param y the camera's height (down is positive)
     * @param z the camera's depth
     * @param pitch degrees the camera looks up (negative: down)
     * @param mist the white-out, 0 to 1
     * @param world how solid the islands and clouds are, 0 to 1
     * @param hawk 0 to 1 along its crossing, or -1 when it is not there
     * @param logo 0 to 1, the logo settling into its place in the menu
     * @param items 0 to 1, the menu's choices arriving
     * @param bars the dark bars of the cinema picture, 0 (away) to 1
     * @param glow the golden light, 0 to 1
     */
    record Frame(double y, double z, double pitch, double mist, double world, double hawk, double logo,
                 double items, double bars, double glow) {

        /** How far the view is turned down, 0 to 1: the painted sky behind follows it. */
        double gaze() {
            return Ease.clamp(-pitch / DOWN);
        }

        /** This moment on its way out, {@code k} from 0 to 1: the world fades and the menu is there. */
        Frame leaving(double k) {
            return new Frame(y, z, Ease.lerp(pitch, Math.max(0, pitch), k), mist * (1 - k), world * (1 - k),
                    k >= 1 ? -1 : hawk, Ease.lerp(logo, 1, k), Ease.lerp(items, 1, k),
                    bars * (1 - k), glow * (1 - k));
        }
    }

    private AscentPath() {
    }

    static Frame at(double t) {
        double hawk = t < HAWK_FROM || t > HAWK_TO ? -1 : (t - HAWK_FROM) / (HAWK_TO - HAWK_FROM);
        return new Frame(Y.at(t), Z.at(t), PITCH.at(t), MIST.at(t), WORLD.at(t), hawk, LOGO.at(t), ITEMS.at(t),
                BARS.at(t), GLOW.at(t));
    }

    /**
     * The hawk's way past the camera, {@code k} from 0 to 1, seen from the camera itself (x right, y down, z away): from
     * the lower right it glides close by, then away to the upper left.
     */
    static Point3D hawk(double k) {
        double u = 1 - k;
        double a = u * u * u;
        double b = 3 * u * u * k;
        double c = 3 * u * k * k;
        double d = k * k * k;
        return new Point3D(a * 960 + b * 80 + c * -140 + d * -1300, a * 230 + b * 170 + c * -40 + d * -380,
                a * 1150 + b * 560 + c * 640 + d * 1600);
    }

    /** Where a colour's island floats. Narrow windows bring the islands closer together. */
    static Point3D berth(PlayerColor c, double aspect) {
        double spread = Math.min(1, aspect / (16 / 9.0));
        return switch (c) {
            case GREEN -> new Point3D(-430 * spread, 160, 1080);
            case BLUE -> new Point3D(480 * spread, 20, 1250);
            case RED -> new Point3D(-560 * spread, -130, 1650);
            case YELLOW -> new Point3D(400 * spread, -330, 1550);
        };
    }

    /** Where a point of the world is on a screen of this size, as the 3D camera shows it. */
    static Point2D project(Frame f, Point3D p, double width, double height) {
        double a = Math.toRadians(f.pitch());
        double dy = p.getY() - f.y();
        double dz = p.getZ() - f.z();
        double depth = dz * Math.cos(a) - dy * Math.sin(a);
        double down = dy * Math.cos(a) + dz * Math.sin(a);
        double k = height / 2 / Math.tan(Math.toRadians(VIEW_ANGLE / 2)) / depth;
        return new Point2D(width / 2 + p.getX() * k, height / 2 + down * k);
    }
}
