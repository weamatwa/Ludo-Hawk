package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * The four floating islands as real 3D models, in one transparent 3D sub-scene laid exactly over the board. Each
 * island floats in its open corner of the board, tilted toward the viewer so its top and its whole underside show; it
 * bobs and sways slowly and leans a little with the cursor. The pieces are not part of the 3D scene: the board draws
 * them where {@link #socket} projects each socket this frame, so they ride the islands exactly.
 */
public final class IslandStage3D {

    /** How far the islands lean toward the viewer, in degrees. */
    static final double TILT = 32;

    private final Group root = new Group();
    private int frame;
    private final SubScene scene;
    private final Map<PlayerColor, Placed> islands = new EnumMap<>(PlayerColor.class);

    private record Placed(ArtKit.Island3D model, Group holder, Translate move, Rotate sway, Rotate tilt,
                          double phase) { }

    public IslandStage3D(double width, double height) {
        scene = new SubScene(root, width, height, true, SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        // a camera whose z = 0 plane maps one to one onto the board's pixels
        scene.setCamera(new PerspectiveCamera(false));
        scene.setMouseTransparent(true);
        AmbientLight ambient = new AmbientLight(Color.gray(0.52));
        PointLight sun = new PointLight(Color.web("#FFF1D6"));
        sun.setTranslateX(-width * 0.4);
        sun.setTranslateY(-height * 0.6);
        sun.setTranslateZ(-Math.max(width, height) * 1.2);
        root.getChildren().addAll(ambient, sun);
    }

    public SubScene node() {
        return scene;
    }

    public void resize(double width, double height) {
        scene.setWidth(width);
        scene.setHeight(height);
    }

    /** Builds (or rebuilds) the islands for this board. Returns false when the art has no 3D islands. */
    public boolean build(ArtKit art, BoardLayout layout, Set<PlayerColor> seated, Map<PlayerColor, Integer> home) {
        root.getChildren().removeIf(n -> n instanceof Group);
        islands.clear();
        java.util.List<javafx.scene.LightBase> lights = art.islandLights(scene.getWidth(), scene.getHeight());
        if (!lights.isEmpty()) {
            // the art's own light rig replaces the simple default lights
            root.getChildren().removeIf(n -> n instanceof javafx.scene.LightBase);
            root.getChildren().addAll(0, lights);
        }
        double size = layout.cell() * 6;
        for (PlayerColor c : PlayerColor.values()) {
            ArtKit.Island3D model = art.island3D(c, size, home.getOrDefault(c, 0), seated.contains(c));
            if (model == null) {
                return false;
            }
            Point2D center = layout.sanctuaryCenter(c);
            Group holder = new Group(model.node());
            // the top sits in the upper part of the opening; the underside hangs into the rest of it
            Translate move = new Translate(center.getX(), center.getY() - size * 0.2, 0);
            Rotate tilt = new Rotate(TILT, Rotate.X_AXIS);
            Rotate sway = new Rotate(0, Rotate.Y_AXIS);
            holder.getTransforms().addAll(move, tilt, sway);
            root.getChildren().add(holder);
            islands.put(c, new Placed(model, holder, move, sway, tilt, c.ordinal() * 1.7));
        }
        clipToOpenings(layout);
        return true;
    }

    /** Nothing of the islands (waterfalls, spray, drifting rocks) shows outside the four openings in the board. */
    void clipToOpenings(BoardLayout layout) {
        Group clip = new Group();
        double size = layout.cell() * 6;
        for (PlayerColor c : PlayerColor.values()) {
            Point2D corner = layout.corner(layout.sanctuaryCorner(c));
            clip.getChildren().add(new javafx.scene.shape.Rectangle(corner.getX(), corner.getY(), size, size));
        }
        scene.setClip(clip);
    }

    public boolean isEmpty() {
        return islands.isEmpty();
    }

    /** The island models, for another 3D scene to show meanwhile; {@link #takeBack} brings them here again. */
    Map<PlayerColor, javafx.scene.Node> lend() {
        Map<PlayerColor, javafx.scene.Node> out = new EnumMap<>(PlayerColor.class);
        islands.forEach((c, p) -> out.put(c, p.model().node()));
        return out;
    }

    void takeBack() {
        islands.values().forEach(p -> p.holder().getChildren().setAll(p.model().node()));
    }

    /** Where socket {@code i} would be on the board if {@code color}'s island lay flat in its opening. */
    Point2D flatSocket(PlayerColor color, int i, BoardLayout layout) {
        Placed p = islands.get(color);
        if (p == null) {
            return layout.slot(color, i);
        }
        Point3D s = p.model().socket(i);
        return layout.sanctuaryCenter(color).add(s.getX(), -s.getZ());
    }

    /**
     * One frame: bob, sway and lean.
     *
     * @param shared the models are shown by another scene
     * @param lean -1 to 1 from the cursor (left/right), 0 with reduced motion
     */
    public void tick(double t, BoardLayout layout, double leanX, double leanY, boolean still, boolean shared) {
        double cell = layout.cell();
        frame++;
        for (Map.Entry<PlayerColor, Placed> e : islands.entrySet()) {
            Placed p = e.getValue();
            Point2D center = layout.sanctuaryCenter(e.getKey());
            double bob = still ? 0 : Math.sin(t * 0.9 + p.phase()) * cell * 0.06;
            p.move().setX(center.getX());
            p.move().setY(center.getY() - cell * 6 * 0.2 + bob);
            p.sway().setAngle(still ? 0 : Math.sin(t * 0.35 + p.phase()) * 4 + leanX * 3);
            p.tilt().setAngle(TILT + (still ? 0 : leanY * 2));
            // seen from above in the 3D view, every other frame is enough: the islands are the dearest part of it
            if (!shared || (frame + e.getKey().ordinal()) % 2 == 0) {
                p.model().animate(still ? 0 : t);
            }
        }
    }

    /**
     * Where socket {@code i} of {@code color}'s island is on screen now, in the sub-scene's own coordinates (the
     * board's, since the sub-scene covers the board pane from its top left corner).
     */
    public Point2D socket(PlayerColor color, int i) {
        Placed p = islands.get(color);
        if (p == null) {
            return null;
        }
        // into the sub-scene's 3D world (no projection), then through the camera
        Point3D w = p.model().node().localToScene(p.model().socket(i), false);
        return project(w, scene.getWidth(), scene.getHeight());
    }

    /** Where the hawk sits on {@code color}'s island now: between the two sockets at the back. */
    public Point2D perch(PlayerColor color) {
        Placed p = islands.get(color);
        if (p == null) {
            return null;
        }
        Point3D between = p.model().socket(2).midpoint(p.model().socket(3)).multiply(0.7);
        return project(p.model().node().localToScene(between, false), scene.getWidth(), scene.getHeight());
    }

    /** The island's top rim on screen now: {@code n} points on a circle of {@code radius} around the deck centre. */
    public java.util.List<Point2D> rim(PlayerColor color, double radius, int n) {
        Placed p = islands.get(color);
        java.util.List<Point2D> out = new java.util.ArrayList<>();
        if (p == null) {
            return out;
        }
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            Point3D w = p.model().node().localToScene(new Point3D(Math.cos(a) * radius, 0, Math.sin(a) * radius),
                    false);
            out.add(project(w, scene.getWidth(), scene.getHeight()));
        }
        return out;
    }

    /**
     * The perspective camera's projection: the eye sits in front of the centre of the view, at the distance where
     * the z = 0 plane shows one pixel per unit (vertical field of view 30 degrees). Points nearer the eye (negative z)
     * spread out, points behind the plane draw together.
     */
    static Point2D project(Point3D w, double width, double height) {
        double d = (height / 2) / Math.tan(Math.toRadians(15));
        double k = d / (d + w.getZ());
        return new Point2D(width / 2 + (w.getX() - width / 2) * k, height / 2 + (w.getY() - height / 2) * k);
    }
}
