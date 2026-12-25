package View.skybound.art.rider;

import java.util.Arrays;
import java.util.List;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.LightBase;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Rotate;

/**
 * A rider as a 3D figure, built in code. It stands on y = 0, up is -y, it looks towards the viewer (-z) and is
 * {@link #HEIGHT} tall. Inside, y goes up and the bird looks along +z; one turn at the root joins the two.
 */
public final class RiderFigure {

    /** Height of a calm bird with its crest. */
    public static final double HEIGHT = 2.0;

    private final Group node = new Group();
    private final Skin skin;
    private final Face face;
    private final Feathering feathers;
    private final Plumes[] wings;
    private final Plumes tail;
    private final Plumes crest;
    private final Affine body = new Affine();
    private final Affine head = new Affine();
    private final Affine collar = new Affine();
    private final Rotate sway = new Rotate(0, Rotate.X_AXIS);
    /** Keeps the peacock's long folded train off the ground when the body leans back. */
    private final Rotate level = new Rotate(0, Rotate.X_AXIS);
    private final boolean train;
    private final double[] now = new double[Feelings.COUNT];
    /** What the feathers show, to leave them alone while they rest. */
    private final double[] shown = new double[Feelings.COUNT];
    /** The middle of the resting head. */
    private final double[] middle;

    /**
     * The first figure of a rider in a colour paints and shapes everything, which takes a moment; {@link #prepare} can
     * do that earlier and elsewhere. Later figures are quick.
     *
     * @param own the player's colour in the palette in use
     */
    public RiderFigure(Rider rider, Color own) {
        Blueprint plan = Blueprint.of(rider, own);
        middle = plan.shape.head;
        sway.setPivotY(middle[1]);
        sway.setPivotZ(middle[2]);
        skin = new Skin(plan.skin);
        feathers = plan.feathers;
        face = new Face(plan);
        wings = new Plumes[]{new Plumes(plan.wings[0]), new Plumes(plan.wings[1])};
        tail = new Plumes(plan.tail);
        crest = new Plumes(plan.crest);
        MeshView[] skins = skin.views(plan.down);
        Group behind = new Group(tail.view(plan.vane));
        behind.getTransforms().add(level);
        train = rider == Rider.PEACOCK;
        level.setPivotY(.56);
        level.setPivotZ(-.36);
        Group onBody = new Group(skins[0], wings[0].view(plan.vane), wings[1].view(plan.vane), behind);
        onBody.getTransforms().add(body);
        Group plumes = new Group(crest.view(plan.vane));
        plumes.getTransforms().add(sway);
        Group onHead = new Group(skins[1], face.node(), plumes);
        onHead.getTransforms().add(head);
        Group onNeck = new Group(Trimmings.collar(plan));
        onNeck.getTransforms().add(collar);
        Group inner = new Group(onBody, onHead, onNeck, Trimmings.legs(plan));
        inner.getTransforms().add(new Rotate(180, Rotate.X_AXIS));
        node.getChildren().add(inner);
        // the shared meshes were made in this pose
        Feelings.blend(Mood.CALM, Mood.CALM, 1, 0, shown);
        pose(Mood.CALM, Mood.CALM, 1, 0);
    }

    /**
     * Shapes and paints a rider in a colour, so that its figures are quick to build afterwards. The only method here
     * that may, and should, run on another thread. Calling it again costs nothing.
     */
    public static void prepare(Rider rider, Color own) {
        Blueprint.of(rider, own);
    }

    public Group node() {
        return node;
    }

    /** A warm key light, a soft fill, a cool light on the edges and a little of the sky, for a camera on the -z side. */
    public static List<LightBase> lights(boolean night) {
        DirectionalLight key = new DirectionalLight(Color.web(night ? "#D8CDBE" : "#E6D8BE"));
        key.setDirection(new Point3D(.62, .66, .74));
        DirectionalLight fill = new DirectionalLight(Color.web(night ? "#2F3A58" : "#434C5E"));
        fill.setDirection(new Point3D(-.85, .10, .60));
        DirectionalLight rim = new DirectionalLight(Color.web(night ? "#8FA6DC" : "#90A8CC"));
        rim.setDirection(new Point3D(-.70, .42, -.72));
        return List.of(key, fill, rim, new AmbientLight(Color.web(night ? "#565A70" : "#6E6C70")));
    }

    /**
     * The same input always gives the same picture.
     *
     * @param k how far it is from {@code from} to {@code to}, 0 to 1
     * @param time seconds, for breathing and blinking; keep it still for a still picture
     */
    public void pose(Mood from, Mood to, double k, double time) {
        Feelings.blend(from, to, k, time, now);
        double breath = Feelings.breath(time);
        double wide = 1 + .009 * breath;
        double deep = 1 + .016 * breath;
        skin.pose(now, wide, deep);
        double[] t = skin.bodyTurn;
        body.setToTransform(t[0] * wide, t[1], t[2] * deep, skin.bodyAt[0], t[3] * wide, t[4], t[5] * deep,
                skin.bodyAt[1], t[6] * wide, t[7], t[8] * deep, skin.bodyAt[2]);
        sway.setAngle(Feelings.sway(time));
        level.setAngle(train ? -now[Feelings.LEAN] * (1 - now[Feelings.FAN]) : 0);
        Face.affine(head, skin.headTurn, skin.headAt[0], skin.headAt[1], skin.headAt[2], 1);
        Face.affine(collar, skin.collarTurn, skin.collarAt[0], skin.collarAt[1], skin.collarAt[2], 1);
        face.pose(now);
        feather();
    }

    private void feather() {
        for (int i = 0; i < 2; i++) {
            if (moved(Feelings.LEFT + i) || moved(Feelings.LEFT_LIFT + i) || moved(Feelings.DROOP)) {
                wings[i].begin();
                feathers.wing(wings[i], i == 0 ? -1 : 1, now[Feelings.LEFT + i], now[Feelings.LEFT_LIFT + i],
                        now[Feelings.DROOP]);
                wings[i].end();
            }
        }
        if (moved(Feelings.FAN) || moved(Feelings.TAIL)) {
            tail.begin();
            feathers.tail(tail, now[Feelings.FAN], now[Feelings.TAIL]);
            tail.end();
        }
        if (moved(Feelings.CREST)) {
            crest.begin();
            feathers.crest(crest, now[Feelings.CREST]);
            crest.end();
        }
        System.arraycopy(now, 0, shown, 0, now.length);
    }

    private boolean moved(int what) {
        return now[what] != shown[what];
    }

    /** Where the middle of the head is in this pose, in the node's own coordinates. */
    public Point3D head() {
        double[] t = skin.headTurn;
        double y = middle[1];
        double z = middle[2];
        return new Point3D(t[1] * y + t[2] * z + skin.headAt[0], -(t[4] * y + t[5] * z + skin.headAt[1]),
                -(t[7] * y + t[8] * z + skin.headAt[2]));
    }

    // ---- for tests -----------------------------------------------------------------------------------------------

    /** Every number that a pose sets, one after the other. */
    double[] state() {
        float[][] parts = {skin.points(), wings[0].points(), wings[1].points(), tail.points(), crest.points()};
        double[] all = new double[Arrays.stream(parts).mapToInt(p -> p.length).sum() + now.length + 24];
        int at = 0;
        for (float[] p : parts) {
            for (float v : p) {
                all[at++] = v;
            }
        }
        for (double[] p : new double[][]{now, skin.headTurn, skin.headAt, skin.collarTurn, skin.collarAt}) {
            for (double v : p) {
                all[at++] = v;
            }
        }
        return all;
    }

    int triangles() {
        return triangles(node);
    }

    private static int triangles(Node n) {
        if (n instanceof MeshView v) {
            return ((TriangleMesh) v.getMesh()).getFaces().size() / 9;
        }
        return n instanceof Parent p ? p.getChildrenUnmodifiable().stream().mapToInt(RiderFigure::triangles).sum() : 0;
    }
}
