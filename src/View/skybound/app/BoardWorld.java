package View.skybound.app;

import Model.Piece;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import View.skybound.art.Look;
import View.skybound.art.HawkSculptor;
import View.skybound.art.Scenery;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.LightBase;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The board as a real 3D place. The painted board and everything the game draws on it (routes, Hawk Vision, rings) lie
 * flat in the scene as they are; the tiles' edges, the islands, the pieces and the hawk are models around it. The
 * camera can be turned and moved nearer with the mouse.
 * <p>
 * Board pixels (x, y) and a height above them become (x - middle, -height, middle - y) in the scene.
 */
final class BoardWorld {

    /** The board is always painted this large here, whatever the window: only the camera changes. */
    static final double SIDE = 1400;
    /** Free space around the painted board, for rings and shadows at its edge. */
    static final double MARGIN = 60;
    static final double CANVAS = SIDE + 2 * MARGIN;
    /** The view a game starts with, and the one on the menu. */
    static final double PITCH = 50;
    static final double MENU_PITCH = 30;
    private static final double THICK = 0.36;
    private static final double MIDDLE = CANVAS / 2;

    /** One frame of a piece. */
    record Solid(Piece piece, double x, double y, double height, double radius, double squash, boolean seen,
                 double light) { }

    private static final class Figure {
        private static final PhongMaterial LIGHT = new PhongMaterial(Color.web("#F5BE3D"));

        final Group node;
        final Translate at = new Translate();
        final Scale size = new Scale();
        final Look.Style style;
        final String symbol;
        /** A gold disc under a piece that can leave its castle; the ring on the ground is hidden by the island. */
        final Cylinder light = new Cylinder(1.55, 0.06);

        Figure(Node model, Look.Style style, String symbol) {
            this.style = style;
            this.symbol = symbol;
            light.setMaterial(LIGHT);
            light.setTranslateY(-0.32); // over the island, which tilts a little
            light.setVisible(false);
            node = new Group(light, model);
            node.getTransforms().addAll(at, size);
        }
    }

    private final ArtKit art;
    private final Group root = new Group();
    private final Group islands = new Group();
    private final Group edges = new Group();
    private final Group flat = new Group();
    private final Group figures = new Group();
    private final Map<Piece, Figure> pieces = new HashMap<>();
    private final Map<PlayerColor, Translate> afloat = new EnumMap<>(PlayerColor.class);
    private final HawkSculptor hawk = new HawkSculptor();
    private final Group bird = new Group(hawk.node());
    private final Translate birdAt = new Translate();
    private final Rotate heading = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate pitch = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private final Scale birdSize = new Scale();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final OrbitCamera orbit = new OrbitCamera();
    private final Scale enlarge = new Scale(1, 1);
    private SubScene scene;
    /** The holder the screen shows; the sub-scene in it changes with the graphics setting. */
    private final Group holder = new Group();
    private ArtKit.Quality quality;
    private String look = "";
    /** The light and shade behind the board; only its place and picture change, never per frame. */
    private final ImageView light = new ImageView();
    private Vignette.Tone tone;
    private List<Object> lit = List.of();

    private double width = 1;
    private double height = 1;
    /** Where on the screen the middle of the board belongs, and how much room it has. */
    private double middleX;
    private double middleY;
    private double room = 1;
    private boolean turning;
    private boolean moved;
    private Point2D focus;
    private double turned;
    private double arriving = ARRIVAL;
    /** Seconds the board needs to come in on the menu. */
    private static final double ARRIVAL = 3.2;
    private double frame;

    BoardWorld(ArtKit art) {
        this.art = art;
        flat.getTransforms().addAll(new Translate(-MIDDLE, 0, MIDDLE), new Rotate(-90, Rotate.X_AXIS));
        bird.getTransforms().addAll(birdAt, heading, pitch, bank, birdSize);
        // what lies lower is drawn first, so that it shows through the board's openings
        root.getChildren().addAll(islands, edges, flat, figures, bird);
        camera.setVerticalFieldOfView(true);
        camera.setFieldOfView(OrbitCamera.VIEW_ANGLE);
        camera.setNearClip(OrbitCamera.NEAREST / 12);
        camera.setFarClip(OrbitCamera.FARTHEST * 2.2);
        camera.getTransforms().add(orbit.transform());
        holder.setMouseTransparent(true);
        holder.setManaged(false);
    }

    Node node() {
        return holder;
    }

    /** The canvases that lie on the ground, the lowest first. */
    void lay(Node... canvases) {
        flat.getChildren().setAll(canvases);
        for (int i = 0; i < canvases.length; i++) {
            canvases[i].setTranslateZ(-1.2 * i); // a hair above the one before, so they never flicker
        }
    }

    /** Fits the scene to the screen, and the board into a square of {@code side} around ({@code x}, {@code y}). */
    void resize(double w, double h, double x, double y, double side, ArtKit.Quality q) {
        boolean same = w == width && h == height && x == middleX && y == middleY && side == room && q == quality;
        if (same) {
            return;
        }
        width = w;
        height = h;
        middleX = x;
        middleY = y;
        room = side;
        double detail = detail(w, h, q);
        if (scene == null || q != quality) {
            if (scene != null) {
                scene.setRoot(new Group());
                scene.setCamera(null);
            }
            quality = q;
            scene = new SubScene(root, w * detail, h * detail, true, q == ArtKit.Quality.LOW
                    ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
            scene.setFill(Color.TRANSPARENT);
            scene.setCamera(camera);
            scene.getTransforms().setAll(enlarge);
            holder.getChildren().setAll(light, scene);
        }
        enlarge.setX(1 / detail);
        enlarge.setY(1 / detail);
        scene.setWidth(w * detail);
        scene.setHeight(h * detail);
        // the middle of the picture is the middle of the board's place on the screen
        scene.setLayoutX(x - w / 2);
        scene.setLayoutY(y - h / 2);
        shine();
        home(true);
    }

    /** How much smaller the 3D picture is drawn: a large screen gets no more points than a laptop can move. */
    static double detail(double w, double h, ArtKit.Quality q) {
        double most = q == ArtKit.Quality.LOW ? 0.7 : 1;
        return Math.min(most, Math.sqrt(MOST_POINTS / Math.max(1, w * h)));
    }

    private static final double MOST_POINTS = 1_500_000;

    /** Paints the light behind the board again. The menu keeps its open sky: there the board goes around. */
    private void shine() {
        light.setVisible(!turning);
        if (turning || tone == null || width <= 1 || height <= 1) {
            return;
        }
        List<Object> now = List.of(width, height, middleX, middleY, room, tone);
        if (now.equals(lit)) {
            return;
        }
        lit = now;
        light.setImage(Vignette.of(width, height, middleX, middleY, room, tone));
        light.setFitWidth(width);
        light.setFitHeight(height);
    }

    /** On the menu the camera goes slowly around the board. */
    void setTurning(boolean on) {
        if (turning != on) {
            turning = on;
            turned = 0;
            shine();
            home(true);
        }
    }

    /** The board comes in from afar, from the next frame on. */
    void arrive() {
        arriving = 0;
    }

    /** Back to the first view. */
    void home(boolean atOnce) {
        moved = false;
        view(turning ? 28 : 0, turning ? MENU_PITCH : PITCH, atOnce);
    }

    private void view(double yaw, double tilt, boolean atOnce) {
        double far = distanceFor(room * (turning ? 1.3 : 1.17), tilt, turning);
        Point3D target = new Point3D(0, 0, turning ? 0 : -SIDE * 0.03);
        if (focus != null && !turning) { // the menu's camera only goes around, also when the window changes
            Point3D there = at(focus.getX(), focus.getY(), 0);
            target = there.multiply(0.4);
            far *= 0.82;
        }
        if (atOnce) {
            orbit.place(target, yaw, tilt, far);
        } else {
            orbit.glide(target, yaw, tilt, far);
        }
    }

    /** How far away the camera stands so the whole board fits into {@code side} pixels. */
    private double distanceFor(double side, double tilt, boolean corners) {
        double wide = corners ? SIDE * Math.sqrt(2) : SIDE * 1.0;
        double near = wide / 2 * Math.cos(Math.toRadians(tilt)); // the front edge is nearer than the middle
        double perPixel = height / 2 / Math.tan(Math.toRadians(OrbitCamera.VIEW_ANGLE / 2));
        return wide * perPixel / Math.max(1, side) + near;
    }

    /** Moves nearer to a point of the board while something happens there; null goes back. A turned view stays. */
    void focus(Point2D p) {
        focus = p;
        if (!moved && !turning) {
            view(0, PITCH, false);
        }
    }

    void turn(double dx, double dy) {
        moved = true;
        orbit.turn(dx * 0.28, dy * 0.22);
    }

    void zoom(double steps) {
        moved = true;
        orbit.zoom(steps);
    }

    boolean isMoved() {
        return moved;
    }

    void tick(double t, double dt, boolean still) {
        if (turning && !still) {
            turned += dt * 4.5;
        }
        if (still) {
            arriving = ARRIVAL;
        }
        arriving = Math.min(ARRIVAL, arriving + Math.min(dt, 0.05)); // a slow first frame must not skip it
        double away = orbit.arrive(Math.pow(1 - arriving / ARRIVAL, 3));
        double sway = away + (turning ? turned : still || moved ? 0 : Math.sin(t * 0.23) * 1.1);
        orbit.tick(dt, focus != null ? 0.55 : 0.28, sway);
        afloat.forEach((c, at) -> at.setY(-floating(c, t, still)));
    }

    /** How high an island (and what stands on it) floats now. */
    static double floating(PlayerColor c, double t, boolean still) {
        return still ? 0 : Math.sin(t * 0.9 + c.ordinal() * 1.7) * SIDE / 17 * 0.07;
    }

    // ---- what is shown -------------------------------------------------------------------------------------------

    /**
     * The light of the 3D board, also in the Hawk Cam: soft on the {@code ground}, brighter on the pieces and
     * the hawk ({@code actors}), so they stay clear when the islands lie in the dark.
     */
    static List<LightBase> lights(boolean night, Scenery theme, List<Node> ground, List<Node> actors) {
        Scenery.Light t = theme == null ? null : theme.light();
        AmbientLight sky = new AmbientLight(t != null ? t.groundSky() : Color.web(night ? "#3A4460" : "#4E5667"));
        DirectionalLight sun = new DirectionalLight(
                t != null ? t.groundSun() : Color.web(night ? "#6E7894" : "#8E7E60"));
        DirectionalLight back = new DirectionalLight(
                t != null ? t.groundBack() : Color.web(night ? "#262D42" : "#2C3548"));
        AmbientLight near = new AmbientLight(Color.web("#575C68"));
        DirectionalLight nearSun = new DirectionalLight(Color.web("#AE9A74"));
        sun.setDirection(new Point3D(0.55, 1, 0.55));
        // almost level: from higher up it would shine back at the eye and turn the tops of the pieces pale
        back.setDirection(new Point3D(-0.7, 0.04, -0.6));
        nearSun.setDirection(new Point3D(0.7, 1, 0.4)); // a little more from the side: one face lit, one in the shade
        sky.getScope().addAll(ground);
        sun.getScope().addAll(ground);
        near.getScope().addAll(actors);
        nearSun.getScope().addAll(actors);
        return List.of(sky, sun, back, near, nearSun);
    }

    /** The sides of the tiles; {@code key} changes with the board and the theme. */
    void board(BoardLayout layout, boolean night) {
        String key = layout.grid() + "" + night + layout.cell() + art.theme();
        if (key.equals(look)) {
            return;
        }
        look = key;
        tone = Vignette.Tone.of(night, art.scenery());
        shine();
        root.getChildren().removeIf(n -> n instanceof LightBase);
        root.getChildren().addAll(0, lights(night, art.scenery(), List.of(islands, edges), List.of(figures, bird)));
        TriangleMesh m = new TriangleMesh();
        m.getTexCoords().addAll(0, 0);
        double c = layout.cell();
        double in = 0.045 * c;
        for (int row = 0; row < layout.grid(); row++) {
            for (int col = 0; col < layout.grid(); col++) {
                if (!inOpening(layout, row, col)) {
                    double x = layout.x() + col * c;
                    double y = layout.y() + row * c;
                    tile(m, x + in, y + in, x + c - in, y + c - in, 1.5, THICK * c);
                }
            }
        }
        int[] groups = new int[m.getFaces().size() / 6];
        m.getFaceSmoothingGroups().addAll(groups);
        MeshView v = new MeshView(m);
        PhongMaterial stone = new PhongMaterial(art.scenery() != null ? art.scenery().light().edge()
                : Color.web(night ? "#7184AC" : "#EBDCBE"));
        stone.setSpecularColor(Color.gray(0.12));
        v.setMaterial(stone);
        edges.getChildren().setAll(v);
    }

    static boolean inOpening(BoardLayout layout, int row, int col) {
        for (PlayerColor p : PlayerColor.values()) {
            Model.Cell at = layout.sanctuaryCorner(p);
            if (row >= at.row() && row < at.row() + 6 && col >= at.col() && col < at.col() + 6) {
                return true;
            }
        }
        return false;
    }

    /** A box without a lid: the painted board is its lid. */
    private static void tile(TriangleMesh m, double x0, double y0, double x1, double y1, double top, double bottom) {
        int p = m.getPoints().size() / 3;
        double[][] corners = {{x0, y1}, {x1, y1}, {x1, y0}, {x0, y0}}; // around, seen from above against the clock
        for (double[] q : corners) {
            m.getPoints().addAll((float) (q[0] - MIDDLE), (float) bottom, (float) (MIDDLE - q[1]));
            m.getPoints().addAll((float) (q[0] - MIDDLE), (float) top, (float) (MIDDLE - q[1]));
        }
        for (int i = 0; i < 4; i++) {
            int a = p + 2 * i;
            int b = p + 2 * ((i + 1) % 4);
            m.getFaces().addAll(a, 0, b, 0, b + 1, 0, a, 0, b + 1, 0, a + 1, 0);
        }
        m.getFaces().addAll(p, 0, p + 4, 0, p + 2, 0, p, 0, p + 6, 0, p + 4, 0);
    }

    void islands(Map<PlayerColor, Node> models, BoardLayout layout) {
        islands.getChildren().clear();
        afloat.clear();
        models.forEach((c, model) -> {
            Point2D at = layout.sanctuaryCenter(c);
            Translate up = new Translate();
            Group g = new Group(model);
            g.getTransforms().addAll(new Translate(at.getX() - MIDDLE, 0.02 * layout.cell(), MIDDLE - at.getY()), up);
            islands.getChildren().add(g);
            afloat.put(c, up);
        });
    }

    void clearPieces() {
        pieces.clear();
        figures.getChildren().clear();
    }

    void piece(Solid s) {
        Look worn = art.look(s.piece().getColor());
        Figure old = pieces.get(s.piece());
        if (old != null && (old.style != worn.pawns() || !old.symbol.equals(worn.symbol()))) {
            pieces.remove(s.piece()); // its player wears something else now
            figures.getChildren().remove(old.node);
        }
        Figure f = pieces.computeIfAbsent(s.piece(), p -> {
            Figure made = new Figure(Pawn3D.of(art, p.getColor(), worn.pawns(), worn.symbol()), worn.pawns(),
                    worn.symbol());
            figures.getChildren().add(made.node);
            return made;
        });
        f.node.setVisible(s.seen());
        f.light.setVisible(s.light() > 0);
        f.light.setScaleX(0.94 + 0.12 * s.light());
        f.light.setScaleZ(0.94 + 0.12 * s.light());
        f.at.setX(s.x() - MIDDLE);
        f.at.setY(-s.height());
        f.at.setZ(MIDDLE - s.y());
        double wide = s.radius() * (1 + 0.12 * s.squash());
        f.size.setX(wide);
        f.size.setZ(wide);
        f.size.setY(s.radius() * (1 - 0.24 * s.squash()));
    }

    void hawk(HawkState s, double cell, double share) {
        boolean seen = s != null && share > 0.4;
        bird.setVisible(seen);
        if (!seen) {
            return;
        }
        // the state's height is made for a view that looks down at an angle; this is the real one
        double up = s.height() / Math.cos(Math.toRadians(HawkStage3D.TILT));
        birdAt.setX(s.x() - MIDDLE);
        birdAt.setY(-up);
        birdAt.setZ(MIDDLE - s.y());
        heading.setAngle(Math.toDegrees(s.heading()));
        pitch.setAngle(-s.pitch());
        bank.setAngle(35 * s.bank());
        birdSize.setX(s.scale());
        birdSize.setY(s.scale());
        birdSize.setZ(s.scale());
        hawk.pose(new HawkSculptor.Pose(s.beat(), s.effort(), s.fold(), s.reach(), s.grip(), s.tail(), s.headTurn(),
                s.raise(), s.pitch()));
    }

    // ---- between the screen and the board ------------------------------------------------------------------------

    private static Point3D at(double x, double y, double up) {
        return new Point3D(x - MIDDLE, -up, MIDDLE - y);
    }

    /** Where a point {@code up} above the board is on the screen, or null behind the viewer. */
    Point2D toScreen(double x, double y, double up) {
        Point2D p = orbit.project(at(x, y, up), width, height);
        return p == null ? null : p.add(middleX - width / 2, middleY - height / 2);
    }

    /** The point of the board under a point of the screen, or null when it shows the sky. */
    Point2D toBoard(double sx, double sy) {
        return onGround(orbit.transform(), sx - middleX, sy - middleY, height);
    }

    /** Where the line from the eye through ({@code dx}, {@code dy}) from the middle of the picture meets the ground. */
    static Point2D onGround(javafx.scene.transform.Affine camera, double dx, double dy, double height) {
        double deep = height / 2 / Math.tan(Math.toRadians(OrbitCamera.VIEW_ANGLE / 2));
        Point3D eye = camera.transform(Point3D.ZERO);
        Point3D way = camera.transform(new Point3D(dx, dy, deep)).subtract(eye);
        if (way.getY() <= 1e-9) {
            return null;
        }
        Point3D p = eye.add(way.multiply(-eye.getY() / way.getY()));
        return new Point2D(p.getX() + MIDDLE, MIDDLE - p.getZ());
    }
}
