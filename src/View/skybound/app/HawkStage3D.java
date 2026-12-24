package View.skybound.app;

import View.skybound.art.HawkSculptor;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

/**
 * The 3D hawk over the board. Its scene is a small transparent square that travels with the bird, so only the pixels
 * around it are drawn in 3D. We look down at it at an angle, which shows its back and the piece under its claws.
 */
final class HawkStage3D {

    /** How far the view looks down, in degrees: 0 from the side, 90 from straight above. */
    static final double TILT = 38;
    /** The square's side, in cells. */
    private static final double SIDE = 6.4;

    private final HawkSculptor hawk = new HawkSculptor();
    private final SubScene scene;
    private final Translate middle = new Translate();
    private final Rotate heading = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate pitch = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private final Scale size = new Scale(1, 1, 1);

    HawkStage3D() {
        Group body = new Group(hawk.node());
        body.getTransforms().addAll(middle, new Rotate(TILT, Rotate.X_AXIS), heading, pitch, bank, size);
        Group root = new Group(body);
        root.getChildren().addAll(HawkSculptor.lights());
        scene = new SubScene(root, 10, 10, true, SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        scene.setCamera(new PerspectiveCamera(false)); // z = 0 shows one unit as one pixel
        scene.setMouseTransparent(true);
        scene.setManaged(false);
        scene.setVisible(false);
    }

    SubScene node() {
        return scene;
    }

    /** Shows the hawk like this, {@code share} of it (0 to 1), or nothing for null. */
    void show(HawkState s, double cell, double share) {
        boolean seen = s != null && share > 0.01;
        scene.setVisible(seen);
        if (!seen) {
            return;
        }
        scene.setOpacity(share > 0.99 ? 1 : share);
        double side = Math.ceil(SIDE * cell);
        if (scene.getWidth() != side) {
            scene.setWidth(side);
            scene.setHeight(side);
            middle.setX(side / 2);
            middle.setY(side / 2);
        }
        scene.setLayoutX(s.x() - side / 2);
        scene.setLayoutY(s.y() - s.height() - side / 2);
        heading.setAngle(yaw(s.heading()));
        pitch.setAngle(-s.pitch());
        bank.setAngle(35 * s.bank());
        size.setX(s.scale());
        size.setY(s.scale());
        size.setZ(s.scale());
        hawk.pose(new HawkSculptor.Pose(s.beat(), s.effort(), s.fold(), s.reach(), s.grip(), s.tail(), s.headTurn(),
                s.raise(), s.pitch()));
    }

    /** The turn of the model, in degrees, that makes it point along {@code heading} on the tilted screen. */
    static double yaw(double heading) {
        return Math.toDegrees(Math.atan2(Math.sin(heading) / Math.sin(Math.toRadians(TILT)), Math.cos(heading)));
    }
}
