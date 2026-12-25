package View.skybound.app;

import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import View.skybound.art.Look;
import View.skybound.art.HawkSculptor;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SnapshotParameters;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Transform;
import javafx.scene.transform.Translate;

import java.util.List;
import java.util.Map;

/**
 * The picture of the flight behind the hawk ({@link HawkCamPath}): the real board lying flat in the sky with its
 * islands and pieces, and the camera on the hawk's tail. It covers the whole window; the board plays on under it.
 */
final class HawkCam extends Pane {

    /** A piece on the board: its place, its picture's colour, and whether it is the one to be taken. */
    record Standing(Point2D at, ArtKit.PieceLook look, boolean prey) { }

    /** Which painted face a flat piece shows. */
    record Face(Model.PlayerColor color, Look.Style style, String symbol) { }

    /** The 3D picture is drawn this much smaller and enlarged: nobody sees it in a fast flight, and it stays smooth. */
    private static final double DETAIL = 0.7;

    private final HawkCamPath path;
    private final SubScene scene;
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final Affine view = new Affine();
    /** The painted sky and its banks of cloud. */
    private final List<ImageView> sky = new java.util.ArrayList<>();
    private final Region mist = new Region();
    private final VBox words;
    private final Label keys = Ui.label("Space  skip        F  speed", "caps");
    private final HawkSculptor hawk = new HawkSculptor();
    private final Translate at = new Translate();
    private final Rotate heading = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate pitch = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private final Group prey = new Group();
    private final Region[] bars = {new Region(), new Region()};
    private int frame;
    private double shown;
    private final Canvas air = CaptureBurst.air();
    private final double preyX;
    private final double preyZ;

    /**
     * @param board the painted board, {@code layout.size()} wide
     * @param figures the pieces are the 3D board's figures; otherwise the flat board's round ones
     * @param islands the island models and where the middle of each lies on the board
     */
    HawkCam(ArtKit art, ViewSettings settings, HawkCamPath path, Canvas board,
            BoardLayout layout, Map<Node, Point2D> islands, List<Standing> pieces, boolean figures, Daylight day, String title,
            String line, double width, double height) {
        this.path = path;
        boolean night = settings.mode() == ArtKit.Mode.NIGHT;
        boolean low = settings.quality() == ArtKit.Quality.LOW;
        double cell = layout.cell();
        Group world = new Group();
        Group ground = new Group();
        Group actors = new Group();
        world.getChildren().addAll(figures ? BoardWorld.lights(night, art.scenery(), List.of(ground), List.of(actors))
                : art.islandLights(width, height));
        world.getChildren().addAll(ground, actors);
        for (Map.Entry<Node, Point2D> e : islands.entrySet()) {
            Group holder = new Group(e.getKey());
            holder.getTransforms().add(new Translate(e.getValue().getX(), 0.02 * cell, -e.getValue().getY()));
            ground.getChildren().add(holder);
        }
        ground.getChildren().add(slab(board, layout));
        Map<Face, Image> emblems = new java.util.HashMap<>();
        for (Standing s : pieces) {
            Node n = figures ? new Group(Pawn3D.of(art, s.look().color())) : piece(art, s, emblems);
            if (figures) {
                double r = s.look().radius();
                n.getTransforms().add(new Scale(r, r, r));
            }
            if (s.prey()) {
                prey.getChildren().add(n);
            } else {
                n.getTransforms().add(0, new Translate(s.at().getX(), 0, -s.at().getY()));
                actors.getChildren().add(n);
            }
        }
        Point2D p = pieces.stream().filter(Standing::prey).findFirst().map(Standing::at).orElse(Point2D.ZERO);
        preyX = p.getX();
        preyZ = -p.getY();
        actors.getChildren().add(prey);
        double size = path.scale();
        Group body = new Group(hawk.node());
        body.getTransforms().addAll(at, heading, pitch, bank, new Scale(size, size, size));
        actors.getChildren().add(body);

        scene = new SubScene(world, width * DETAIL, height * DETAIL, true, low ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        scene.getTransforms().add(new Scale(1 / DETAIL, 1 / DETAIL));
        camera.setVerticalFieldOfView(true);
        camera.setNearClip(cell * 0.2);
        camera.setFarClip(cell * 80);
        camera.getTransforms().add(view);
        scene.setCamera(camera);

        List<Image> pictures = art.skyLayers((int) Math.ceil(width), (int) Math.ceil(height));
        int w = (int) Math.ceil(width);
        int h = (int) Math.ceil(height);
        sky.add(layer(pictures.get(0), 1, width, height));
        if (day.sunset() > 0 && day.gold() < 1) {
            sky.add(layer(art.eveningSky(w, h, false), day.sunset(), width, height));
        }
        if (day.gold() > 0) {
            sky.add(layer(art.eveningSky(w, h, true), day.gold(), width, height));
        }
        if (pictures.size() > 1) {
            sky.add(layer(pictures.get(1), 1, width, height));
        }
        mist.setStyle("-fx-background-color: " + (art.scenery() != null
                ? Styles.rgb(art.scenery().sky().colors().get(1)) : night ? "#22365A" : "#EAF1F7") + ";");
        for (Region b : bars) {
            b.setStyle("-fx-background-color: #0B1424;");
        }
        Label big = Ui.label(title, "h2");
        Label small = Ui.label(line);
        for (Label l : List.of(big, small)) {
            l.setStyle("-fx-text-fill: #FFF6E2;");
        }
        keys.setStyle("-fx-text-fill: #C9BE9F;");
        words = new VBox(0, big, small);
        words.setAlignment(Pos.CENTER);
        setPrefSize(width, height);
        setMinSize(0, 0);
        setClip(new javafx.scene.shape.Rectangle(width, height));
        getChildren().addAll(sky);
        getChildren().addAll(scene, air, bars[0], bars[1], words, keys, mist);
        getChildren().forEach(n -> n.setManaged(false)); // show() places everything
        show(0);
    }

    private static ImageView layer(Image picture, double share, double width, double height) {
        ImageView v = new ImageView(picture);
        v.setFitWidth(width * 1.5);
        v.setFitHeight(height * 1.5);
        v.setOpacity(share);
        return v;
    }

    /** The board as a thin slab: its painted top, and a dark edge below so it does not look like paper. */
    private static Node slab(Canvas board, BoardLayout layout) {
        double size = layout.size();
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        double sharp = Math.min(2, 2048 / size);
        sp.setTransform(Transform.scale(sharp, sharp));
        sp.setViewport(new Rectangle2D(layout.x() * sharp, layout.y() * sharp, size * sharp, size * sharp));
        WritableImage top = board.snapshot(sp, null);
        Node face = quad(top, layout.x(), -layout.y(), size, -size, 0, 0);
        ((PhongMaterial) ((MeshView) face).getMaterial()).setDiffuseColor(Color.gray(0.92));
        Node under = quad(top, layout.x(), -layout.y(), size, -size, layout.cell() * 0.16, 0);
        ((PhongMaterial) ((MeshView) under).getMaterial()).setDiffuseColor(Color.gray(0.45));
        return new Group(under, face);
    }

    /** A flat picture lying at height {@code y}, {@code glow} of it shining by itself. */
    private static MeshView quad(Image picture, double x, double z, double w, double d, double y, double glow) {
        TriangleMesh m = new TriangleMesh();
        m.getPoints().addAll((float) x, (float) y, (float) z, (float) (x + w), (float) y, (float) z,
                (float) (x + w), (float) y, (float) (z + d), (float) x, (float) y, (float) (z + d));
        m.getTexCoords().addAll(0, 0, 1, 0, 1, 1, 0, 1);
        m.getFaces().addAll(0, 0, 2, 2, 1, 1, 0, 0, 3, 3, 2, 2);
        PhongMaterial material = new PhongMaterial(Color.WHITE);
        material.setDiffuseMap(picture);
        if (glow > 0) {
            material.setSelfIlluminationMap(dimmed(picture, glow));
        }
        MeshView v = new MeshView(m);
        v.setMaterial(material);
        v.setCullFace(javafx.scene.shape.CullFace.NONE);
        return v;
    }

    private static Image dimmed(Image picture, double share) {
        Canvas c = new Canvas(picture.getWidth() / 2, picture.getHeight() / 2);
        c.getGraphicsContext2D().drawImage(picture, 0, 0, c.getWidth(), c.getHeight());
        c.setOpacity(share);
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.BLACK);
        return new Group(c).snapshot(sp, null);
    }

    /** A piece: a gold foot, a coloured body, and the painted emblem on top. */
    static Node piece(ArtKit art, Standing s, Map<Face, Image> emblems) {
        double r = s.look().radius();
        double tall = r * 0.55;
        Cylinder foot = new Cylinder(r * 1.04, tall * 0.3, 40);
        foot.setTranslateY(-tall * 0.15);
        foot.setMaterial(shiny(art.rim(s.look().color())));
        Look worn = art.look(s.look().color());
        Look.Style style = worn.pawns();
        Node body;
        if (style == Look.Style.PLAIN) {
            Cylinder round = new Cylinder(r * 0.97, tall, 40);
            round.setTranslateY(-tall * 0.5);
            round.setMaterial(shiny(art.palette().player(s.look().color())));
            body = round;
        } else {
            body = new Group(PawnSkin.round(art.palette().player(s.look().color()), style).toArray(Node[]::new));
            body.getTransforms().add(new Scale(r, r, r));
        }
        double box = r * 2.6;
        Image emblem = emblems.computeIfAbsent(new Face(s.look().color(), style, worn.symbol()), face -> {
            Canvas c = new Canvas(box * 3, box * 3);
            c.getGraphicsContext2D().scale(3, 3);
            art.paintPiece(c.getGraphicsContext2D(), new ArtKit.PieceLook(face.color(), box / 2, box / 2, r, 0, 0, 0, 0,
                    false, 0));
            SnapshotParameters sp = new SnapshotParameters();
            sp.setFill(Color.TRANSPARENT);
            return c.snapshot(sp, null);
        });
        return new Group(foot, body, disc(emblem, r, box, -tall - 0.3));
    }

    /** The round middle of a piece's picture, lying at height {@code y}. */
    private static MeshView disc(Image picture, double r, double box, double y) {
        TriangleMesh m = new TriangleMesh();
        int n = 40;
        m.getPoints().addAll(0, (float) y, 0);
        m.getTexCoords().addAll(0.5f, 0.5f);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            double x = Math.cos(a) * r * 0.98;
            double z = Math.sin(a) * r * 0.98;
            m.getPoints().addAll((float) x, (float) y, (float) z);
            m.getTexCoords().addAll((float) (0.5 + x / box), (float) (0.5 - z / box));
        }
        for (int i = 0; i < n; i++) {
            int a = 1 + i;
            int b = 1 + (i + 1) % n;
            m.getFaces().addAll(0, 0, a, a, b, b);
        }
        PhongMaterial material = new PhongMaterial(Color.WHITE);
        material.setDiffuseMap(picture);
        MeshView v = new MeshView(m);
        v.setMaterial(material);
        v.setCullFace(javafx.scene.shape.CullFace.NONE);
        return v;
    }

    private static PhongMaterial shiny(Color c) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSpecularColor(Color.gray(0.5));
        m.setSpecularPower(28);
        return m;
    }

    /** Shows a burst where the claws close, at the moment of the last {@link #show(double)}. */
    void show(CaptureBurst burst, double now, boolean low) {
        if (shown >= HawkCamPath.CLOSED) {
            return;
        }
        HawkCamPath.Moment m = path.at(shown);
        Point3D to = new Point3D(preyX, 0, preyZ).subtract(m.eye());
        double deep = to.dotProduct(m.look().subtract(m.eye()).normalize());
        double unit = getPrefHeight() / 2 / Math.tan(Math.toRadians(m.angle() / 2)) / deep;
        double x = to.dotProduct(view.getMxx(), view.getMyx(), view.getMzx());
        double y = to.dotProduct(view.getMxy(), view.getMyy(), view.getMzy());
        burst.paint(air, deep <= 0 ? null : new Point2D(getPrefWidth() / 2 + x * unit,
                getPrefHeight() / 2 + y * unit), path.cell() * unit, now, low);
    }

    /** Draws the moment {@code k} of the flight. */
    void show(double k) {
        shown = k;
        HawkCamPath.Moment m = path.at(k);
        double w = getPrefWidth();
        double h = getPrefHeight();
        boolean flying = k < HawkCamPath.CLOSED;
        for (Node n : getChildren()) {
            n.setVisible(flying || n == mist);
        }
        mist.resizeRelocate(0, 0, w, h);
        mist.setOpacity(m.mist());
        if (!flying) {
            return;
        }
        at.setX(m.hawk().getX());
        at.setY(m.hawk().getY());
        at.setZ(m.hawk().getZ());
        heading.setAngle(Math.toDegrees(m.heading()));
        pitch.setAngle(-m.pitch());
        bank.setAngle(35 * m.bank());
        if (frame++ % 2 == 0 || Math.abs(k - HawkCamPath.GRAB) < 0.03) {
            hawk.pose(m.pose()); // every feather is bent anew: every other picture is enough
        }
        Point3D held = k < HawkCamPath.GRAB ? new Point3D(preyX, 0, preyZ) : path.piece(k);
        prey.setTranslateX(held.getX());
        prey.setTranslateY(held.getY());
        prey.setTranslateZ(held.getZ());

        Point3D forward = m.look().subtract(m.eye()).normalize();
        Point3D right = new Point3D(0, 1, 0).crossProduct(forward).normalize();
        Point3D down = forward.crossProduct(right);
        double lean = Math.toRadians(6 * m.bank());
        Point3D r = right.multiply(Math.cos(lean)).add(down.multiply(Math.sin(lean)));
        Point3D d = forward.crossProduct(r);
        view.setToTransform(r.getX(), d.getX(), forward.getX(), m.eye().getX(),
                r.getY(), d.getY(), forward.getY(), m.eye().getY(),
                r.getZ(), d.getZ(), forward.getZ(), m.eye().getZ());
        camera.setFieldOfView(m.angle());

        // the painted sky turns with the camera: its horizon stays on the real one
        double unit = h / 2 / Math.tan(Math.toRadians(m.angle() / 2));
        double dip = Math.asin(Ease.clamp(forward.getY()));
        double horizon = h / 2 - Math.tan(dip) * unit;
        double turn = forward.getZ() * w * 0.12;
        for (int i = 0; i < sky.size(); i++) {
            // the nearer banks slide more when the hawk leans into a curve
            int near = i == sky.size() - 1 ? 1 : 0;
            sky.get(i).relocate(-w * 0.25 + turn * (1 + near * 0.4) + m.bank() * near * w * 0.012,
                    Math.max(-h * 0.5, Math.min(0, horizon - h * 0.75)));
        }

        double bar = Math.max(h * 0.11, words.prefHeight(-1) + 14);
        bars[0].resizeRelocate(0, 0, w, bar);
        bars[1].resizeRelocate(0, h - bar, w, bar + 1);
        words.autosize();
        words.relocate((w - words.getWidth()) / 2, h - (bar + words.getHeight()) / 2);
        words.setOpacity(m.words());
        keys.autosize();
        keys.relocate(w - keys.getWidth() - 28, (bar - keys.getHeight()) / 2);
        keys.setOpacity(m.words());
    }
}
