package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.MeshView;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The Sky Chronicle: a finished game as a sculpture. Every player is a ribbon; along it goes the game, its height is
 * the way home, and its end is the player's own island. Captures are sharp drops with a gem in the capturer's colour;
 * a gold ring marks the turning point, and from there the winner's ribbon has gold edges. Drag to walk around it,
 * click a moment to choose it. It shows the numbers it is given and decides nothing.
 */
public final class ChronicleView extends Pane implements FrameLoop.Part {

    /**
     * One player's game.
     *
     * @param home pieces home at the end
     * @param progress the share of the way home after every roll, 0 to 1
     */
    public record Flight(String name, PlayerColor color, int place, int home, List<Double> progress) { }

    /** What a mark looks like. */
    public enum Sign { CAPTURE, TURNING_POINT, FINISH }

    /** One moment: whose ribbon it is on, and whose colour it has. */
    public record Mark(Sign sign, int roll, PlayerColor on, PlayerColor by, String text) { }

    /** What the buttons do; the numbers are places in the list of marks. */
    public record Actions(IntConsumer watch, IntConsumer whatIf, Runnable close) { }

    private static final double LANE = 430;
    /** Not the size of the board's islands: the art keeps one model for each size, and a model has one place. */
    private static final double ISLAND = 330.5;
    private static final double ISLAND_GAP = 170;
    private static final int CHUNKS = 26;
    private static final double REVEAL = 3.8;
    private static final double PICK = 26;
    private static final double YAW = -47;
    private static final double PITCH = 15;
    /** What the whole view turns around: a little toward the islands, which are nearer and need more room. */
    private static final Point3D MIDDLE = new Point3D(330, -RibbonPath.HEIGHT * 0.44, 0);

    /** A piece of a ribbon with its curtain; it grows along the line while the game unfolds. */
    private record Chunk(double x0, double y0, double x1, double y1, Scale grow, List<MeshView> views) { }

    private record Lane(Flight flight, RibbonPath path, double z, List<Chunk> chunks, Group curtains, MeshView head,
                        ArtKit.Island3D island, Group holder, HBox name) { }

    private record Placed(Mark mark, Point3D at, MeshView node, Scale size, Rotate spin) { }

    private final ArtKit art;
    private final ViewSettings settings;
    private final SoundBank sound;
    private final int rolls;
    private final Group world = new Group();
    private final Group curtains = new Group();
    private final SubScene scene;
    private final OrbitCamera camera = new OrbitCamera();
    private final List<Lane> lanes = new ArrayList<>();
    private final List<Placed> marks = new ArrayList<>();
    private final Region touch = new Region();
    private final Pane names = new Pane();
    private final Circle glow = new Circle(64);
    private final Label bubble = Ui.label("", "bubble");
    private final VBox heading;
    private final HBox bar;
    private final Label what = Ui.label("", "h3");
    private final Label when = Ui.label("", "small", "muted");
    private final Button watch;
    private int selected = -1;
    private int hovered = -1;
    private double shown;
    private double time;
    private double sway = 1;
    private boolean touched;
    private boolean started;
    private boolean fromBehind;
    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;

    /** False on a computer without 3D graphics; the Hunt Report's chart shows the same numbers there. */
    public static boolean isSupported() {
        return Platform.isSupported(ConditionalFeature.SCENE3D);
    }

    /**
     * @param marks the moments in the order of the game
     * @param turningPoint the roll from which the winner led for good, or -1
     */
    public ChronicleView(ArtKit art, ViewSettings settings, SoundBank sound, List<Flight> flights, List<Mark> marks,
                         int turningPoint, Actions actions) {
        this.art = art;
        this.settings = settings;
        this.sound = sound;
        this.rolls = flights.isEmpty() ? 0 : flights.get(0).progress().size();
        boolean low = settings.quality() == ArtKit.Quality.LOW;
        scene = new SubScene(world, 100, 100, true, low ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        PerspectiveCamera eye = new PerspectiveCamera(true);
        eye.setFieldOfView(OrbitCamera.VIEW_ANGLE);
        eye.setVerticalFieldOfView(true);
        eye.setNearClip(60);
        eye.setFarClip(14000);
        eye.getTransforms().add(camera.transform());
        scene.setCamera(eye);

        world.getChildren().addAll(art.islandLights(ISLAND, ISLAND));
        names.setMouseTransparent(true);
        buildLanes(flights, turningPoint, low);
        buildMarks(marks);
        world.getChildren().add(curtains);

        Color gold = art.palette().gold();
        glow.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#FFF3CF", 0.95)), new Stop(0.35, gold.deriveColor(0, 1, 1.25, 0.6)),
                new Stop(1, gold.deriveColor(0, 1, 1, 0))));
        glow.setMouseTransparent(true);
        glow.setVisible(false);
        bubble.setMouseTransparent(true);
        bubble.setVisible(false);

        heading = new VBox(2, Ui.label("Sky Chronicle", "h2"),
                Ui.label("Along a ribbon goes the game. Its height is the way home."));
        heading.setMouseTransparent(true);
        watch = Ui.button("Watch", "primary", () -> choose(actions.watch()));
        bar = bar(actions);
        touch.setOnMousePressed(this::press);
        touch.setOnMouseDragged(this::drag);
        touch.setOnMouseReleased(this::release);
        touch.setOnMouseMoved(e -> hover(nearest(e.getX(), e.getY())));
        touch.setOnScroll(e -> {
            touched = true;
            camera.zoom(-Math.signum(e.getDeltaY()));
        });
        getChildren().addAll(scene, touch, glow, names, bubble, heading, bar);
    }

    // ---- building ------------------------------------------------------------------------------------------------

    private void buildLanes(List<Flight> flights, int turningPoint, boolean low) {
        List<Flight> order = new ArrayList<>(flights);
        // the winner flies at the back, where the ribbon is highest, so nobody is hidden
        order.sort(Comparator.comparingInt((Flight f) -> f.place() > 0 ? f.place() : 9).reversed());
        boolean night = settings.mode() == ArtKit.Mode.NIGHT;
        for (int i = 0; i < order.size(); i++) {
            Flight f = order.get(i);
            Color c = art.palette().player(f.color());
            RibbonPath path = new RibbonPath(f.progress(), order.size() * 2, turningPoint);
            double z = (i - (order.size() - 1) / 2.0) * LANE;
            boolean winner = f.place() == 1;
            PhongMaterial plain = shiny(RibbonMesh.bandPicture(c, null));
            PhongMaterial led = winner ? shiny(RibbonMesh.bandPicture(c, art.palette().gold())) : plain;
            PhongMaterial light = new PhongMaterial(Color.WHITE);
            light.setDiffuseMap(RibbonMesh.curtainPicture(c.interpolate(Color.WHITE, night ? 0.25 : 0.1),
                    night ? 0.62 : 0.5));
            light.setSpecularColor(Color.BLACK);
            Group veil = new Group();
            veil.setTranslateZ(z);
            List<Chunk> chunks = new ArrayList<>();
            List<RibbonPath.Knot> knots = path.knots();
            int from = 0;
            while (from < knots.size() - 1) {
                int to = chunkEnd(path, from, turningPoint);
                boolean gilded = winner && turningPoint >= 0 && knots.get(from).roll() >= turningPoint;
                double x0 = path.x(knots.get(from).roll());
                double y0 = -RibbonPath.HEIGHT * knots.get(from).value();
                Scale grow = new Scale(1, 1, 1, x0, y0, 0);
                List<MeshView> views = new ArrayList<>();
                MeshView band = RibbonMesh.band(path, from, to);
                band.setMaterial(gilded ? led : plain);
                band.setTranslateZ(z);
                band.getTransforms().add(grow);
                world.getChildren().add(band);
                views.add(band);
                if (!low) {
                    MeshView curtain = RibbonMesh.curtain(path, from, to);
                    curtain.setMaterial(light);
                    curtain.getTransforms().add(grow);
                    veil.getChildren().add(curtain);
                    views.add(curtain);
                }
                chunks.add(new Chunk(x0, y0, path.x(knots.get(to).roll()),
                        -RibbonPath.HEIGHT * knots.get(to).value(), grow, views));
                from = to;
            }
            curtains.getChildren().add(0, veil); // from the back to the front
            MeshView head = RibbonMesh.gem(30);
            head.setMaterial(new PhongMaterial(c.interpolate(Color.WHITE, 0.45)));
            head.setTranslateZ(z);
            head.setVisible(false);
            world.getChildren().add(head);

            ArtKit.Island3D island = art.island3D(f.color(), ISLAND, f.home(), true);
            Group holder = new Group();
            if (island != null) {
                holder.getChildren().add(island.node());
                holder.setTranslateX(RibbonPath.LENGTH / 2 + ISLAND_GAP);
                holder.setTranslateY(-RibbonPath.HEIGHT);
                holder.setTranslateZ(z);
                world.getChildren().add(holder);
            }
            Label name = Ui.auto(f.name(), "h3");
            name.setWrapText(false);
            HBox tag = new HBox(8, Ui.emblem(art, f.color(), 20 * settings.uiScale()), name,
                    Ui.label(f.place() > 0 ? Ui.ordinal(f.place()) : "", "muted"));
            tag.setAlignment(Pos.CENTER);
            tag.getStyleClass().add("bubble");
            names.getChildren().add(tag);
            lanes.add(new Lane(f, path, z, chunks, veil, head, island, holder, tag));
        }
    }

    /** Where the chunk that starts at knot {@code from} ends; the turning point always is an end. */
    private static int chunkEnd(RibbonPath path, int from, int turningPoint) {
        List<RibbonPath.Knot> knots = path.knots();
        double x0 = path.x(knots.get(from).roll());
        int to = from + 1;
        while (to < knots.size() - 1 && knots.get(to).roll() != turningPoint
                && path.x(knots.get(to).roll()) - x0 < RibbonPath.LENGTH / CHUNKS) {
            to++;
        }
        return to;
    }

    private static PhongMaterial shiny(Image picture) {
        PhongMaterial m = new PhongMaterial(Color.WHITE);
        m.setDiffuseMap(picture);
        m.setSpecularColor(Color.gray(0.45));
        m.setSpecularPower(34);
        return m;
    }

    private void buildMarks(List<Mark> list) {
        Map<PlayerColor, PhongMaterial> gems = new EnumMap<>(PlayerColor.class);
        PhongMaterial gold = new PhongMaterial(art.palette().gold());
        gold.setSpecularColor(Color.gray(0.8));
        for (Mark m : list) {
            Lane lane = lanes.stream().filter(l -> l.flight().color() == m.on()).findFirst().orElseThrow();
            double x = lane.path().x(m.roll());
            double y = lane.path().y(m.roll());
            MeshView node;
            switch (m.sign()) {
                case CAPTURE -> {
                    y = Math.min(y, lane.path().y(Math.max(0, m.roll() - 1))) - 62;
                    node = RibbonMesh.gem(24);
                    node.setMaterial(gems.computeIfAbsent(m.by(), c -> {
                        PhongMaterial p = new PhongMaterial(art.palette().player(c).interpolate(Color.WHITE, 0.12));
                        p.setSpecularColor(Color.gray(0.9));
                        p.setSpecularPower(20);
                        return p;
                    }));
                }
                case FINISH -> {
                    y -= 70;
                    node = RibbonMesh.gem(28);
                    node.setMaterial(gold);
                }
                default -> {
                    node = RibbonMesh.ring(86, 9);
                    node.setMaterial(gold);
                }
            }
            Point3D at = new Point3D(x, y, lane.z());
            Scale size = new Scale(1, 1, 1);
            Rotate spin = new Rotate(0, Rotate.Y_AXIS);
            node.setTranslateX(x);
            node.setTranslateY(y);
            node.setTranslateZ(lane.z());
            node.getTransforms().addAll(size, spin);
            node.setVisible(false);
            world.getChildren().add(node);
            marks.add(new Placed(m, at, node, size, spin));
        }
    }

    private HBox bar(Actions actions) {
        Button whatIf = Ui.button("What if?", "quiet", () -> choose(actions.whatIf()));
        VBox text = new VBox(0, what, when);
        text.setAlignment(Pos.CENTER);
        text.setMinWidth(290 * settings.uiScale());
        HBox box = new HBox(10, Ui.icon(Ui.Icon.LEFT, "Earlier moment", () -> step(-1)), text,
                Ui.icon(Ui.Icon.RIGHT, "Later moment", () -> step(1)), whatIf, watch,
                Ui.icon(Ui.Icon.CLOSE, "Close", actions.close()));
        for (Button b : List.of(watch, whatIf)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setDisable(marks.isEmpty());
        }
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("glass");
        box.setPadding(new Insets(10, 16, 10, 16));
        return box;
    }

    private void choose(IntConsumer action) {
        if (selected >= 0) {
            action.accept(selected);
        }
    }

    // ---- choosing moments ----------------------------------------------------------------------------------------

    /** The chosen moment, or -1 in a game without any. */
    public int selected() {
        return selected;
    }

    /** Chooses the moment before or after the chosen one and flies to it. */
    public void step(int direction) {
        if (!marks.isEmpty()) {
            select(Math.floorMod(selected + direction, marks.size()), true);
        }
    }

    /** Chooses moment {@code i}; with {@code fly} the camera goes there. */
    public void select(int i, boolean fly) {
        finishReveal();
        show(i);
        if (fly) {
            touched = true;
            Point3D at = marks.get(i).at();
            camera.glide(new Point3D(at.getX(), at.getY() + 60, at.getZ()), camera.wantedYaw(), camera.wantedPitch(),
                    Math.min(camera.wantedDistance(), 2300));
        }
    }

    private void show(int i) {
        selected = i;
        Mark m = marks.get(i).mark();
        what.setText(m.text());
        when.setText("roll " + (m.roll() + 1) + " of " + rolls + "  ·  moment " + (i + 1) + " of " + marks.size());
    }

    /** The whole sculpture again. */
    public void overview() {
        camera.glide(MIDDLE, YAW, PITCH, overviewDistance());
    }

    /** Far enough to see all of it at this window's shape. */
    private double overviewDistance() {
        double aspect = getHeight() > 0 ? getWidth() / getHeight() : 16 / 9.0;
        return 3900 * Math.max(1, 1.72 / aspect);
    }

    private int nearest(double x, double y) {
        int best = -1;
        double least = PICK * PICK;
        for (int i = 0; i < marks.size(); i++) {
            Point2D p = marks.get(i).node().isVisible() ? project(marks.get(i).at()) : null;
            if (p != null) {
                double d = (p.getX() - x) * (p.getX() - x) + (p.getY() - y) * (p.getY() - y);
                if (d < least) {
                    least = d;
                    best = i;
                }
            }
        }
        return best;
    }

    /** Where moment {@code i} is on this screen, or null when it is behind the viewer. */
    public Point2D where(int i) {
        return project(marks.get(i).at());
    }

    private Point2D project(Point3D p) {
        return camera.project(p, getWidth(), getHeight());
    }

    private void hover(int i) {
        hovered = i;
        touch.setCursor(i >= 0 ? Cursor.HAND : Cursor.DEFAULT);
    }

    private void press(MouseEvent e) {
        pressX = lastX = e.getX();
        pressY = lastY = e.getY();
    }

    private void drag(MouseEvent e) {
        touched = true;
        hover(-1);
        camera.turn((e.getX() - lastX) * 0.24, (e.getY() - lastY) * 0.16);
        lastX = e.getX();
        lastY = e.getY();
    }

    private void release(MouseEvent e) {
        if (Math.hypot(e.getX() - pressX, e.getY() - pressY) > 5) {
            return;
        }
        if (shown < 1) {
            finishReveal();
            return;
        }
        int i = nearest(e.getX(), e.getY());
        if (i >= 0) {
            select(i, true);
        } else {
            overview();
        }
    }

    // ---- moving --------------------------------------------------------------------------------------------------

    private void finishReveal() {
        if (shown < 1) {
            shown = 1;
            unfold();
        }
    }

    /** True when the whole game is drawn. */
    public boolean isUnfolded() {
        return shown >= 1;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        scene.setWidth(Math.max(1, w));
        scene.setHeight(Math.max(1, h));
        touch.resizeRelocate(0, 0, w, h);
        names.resizeRelocate(0, 0, w, h);
        heading.autosize();
        heading.relocate(34, 24);
        bar.autosize();
        bar.relocate((w - bar.getWidth()) / 2, h - bar.getHeight() - 22);
        bubble.autosize();
        if (!touched) {
            overview();
        }
    }

    @Override
    public void tick(double now, double dt) {
        if (getWidth() <= 0) {
            return;
        }
        boolean still = settings.reducedMotion();
        if (!started) {
            started = true;
            watch.requestFocus();
            overview();
            Point3D from = new Point3D(-260, -RibbonPath.HEIGHT * 0.35, 0);
            if (still) {
                shown = 1;
                camera.place(MIDDLE, YAW, PITCH, overviewDistance());
            } else {
                camera.place(from, -82, 7, overviewDistance() * 0.8);
                overview();
                sound.play(SoundBank.Cue.WIND);
            }
            if (!marks.isEmpty()) {
                show(suggested());
            }
            unfold();
        } else if (shown < 1) {
            shown = Math.min(1, shown + dt * settings.speed() / REVEAL);
            unfold();
            if (shown >= 1) {
                sound.play(SoundBank.Cue.CHIME);
            }
        }
        time += still ? 0 : dt;
        sway = Ease.approach(sway, touched || still ? 0 : 1, dt, 1);
        camera.tick(dt, still ? 0 : shown < 1 ? 5 : 1.1, Math.sin(time * 0.22) * 5 * sway);
        orderCurtains();
        for (Lane l : lanes) {
            if (l.island() != null) {
                l.holder().setTranslateY(-RibbonPath.HEIGHT + Math.sin(time * 0.9 + l.z()) * 5);
                l.island().animate(time);
            }
            l.head().setRotationAxis(Rotate.Y_AXIS);
            l.head().setRotate(time * 200 % 360);
        }
        moveMarks(dt);
        placeNames();
    }

    /** The turning point is the first thing to look at. */
    private int suggested() {
        for (int i = 0; i < marks.size(); i++) {
            if (marks.get(i).mark().sign() == Sign.TURNING_POINT) {
                return i;
            }
        }
        return 0;
    }

    /** Draws the game up to {@code shown}. */
    private void unfold() {
        double x = -RibbonPath.LENGTH / 2 + RibbonPath.LENGTH * shown;
        for (Lane l : lanes) {
            for (Chunk c : l.chunks()) {
                double s = Ease.clamp((x - c.x0()) / (c.x1() - c.x0()));
                c.grow().setX(Math.max(0.001, s));
                c.grow().setY(Math.max(0.001, s));
                c.views().forEach(v -> v.setVisible(s > 0));
                if (s > 0) {
                    l.head().setTranslateX(Ease.lerp(c.x0(), c.x1(), s));
                    l.head().setTranslateY(Ease.lerp(c.y0(), c.y1(), s));
                }
            }
            l.head().setVisible(shown > 0 && shown < 1);
        }
        for (Placed m : marks) {
            m.node().setVisible(m.at().getX() <= x + 1e-6);
        }
    }

    /** See-through things only blend over what is already drawn, so the farthest curtain comes first. */
    private void orderCurtains() {
        boolean behind = camera.depth(new Point3D(0, 0, 100)) < camera.depth(Point3D.ZERO);
        if (behind != fromBehind) {
            fromBehind = behind;
            List<javafx.scene.Node> turned = new ArrayList<>(curtains.getChildren());
            java.util.Collections.reverse(turned);
            curtains.getChildren().setAll(turned);
        }
    }

    private void moveMarks(double dt) {
        for (int i = 0; i < marks.size(); i++) {
            Placed m = marks.get(i);
            boolean on = i == selected || i == hovered;
            double grow = m.mark().sign() == Sign.TURNING_POINT ? 1.18 : 1.6;
            double s = Ease.approach(m.size().getX(), on ? grow : 1, dt, settings.reducedMotion() ? 0 : 0.25);
            m.size().setX(s);
            m.size().setY(s);
            m.size().setZ(s);
            if (m.mark().sign() != Sign.TURNING_POINT) {
                m.spin().setAngle(time * 40 % 360);
            }
        }
        Point2D at = selected >= 0 && marks.get(selected).node().isVisible() ? where(selected) : null;
        glow.setVisible(at != null);
        if (at != null) {
            glow.setCenterX(at.getX());
            glow.setCenterY(at.getY());
            glow.setOpacity(0.8 + 0.2 * Math.sin(time * 2.4));
        }
        Point2D tip = hovered >= 0 && hovered != selected ? where(hovered) : null;
        bubble.setVisible(tip != null);
        if (tip != null) {
            bubble.setText(marks.get(hovered).mark().text());
            bubble.autosize();
            bubble.relocate(Math.max(6, Math.min(getWidth() - bubble.getWidth() - 6,
                    tip.getX() - bubble.getWidth() / 2)), Math.max(6, tip.getY() - bubble.getHeight() - 22));
        }
    }

    /** The names stand over the islands, never on each other. */
    private void placeNames() {
        double show = Ease.clamp((shown - 0.8) / 0.2);
        List<Lane> order = new ArrayList<>(lanes);
        Map<Lane, Point2D> at = new java.util.HashMap<>();
        for (Lane l : lanes) {
            l.name().setOpacity(show);
            Point2D p = project(new Point3D(RibbonPath.LENGTH / 2 + ISLAND_GAP, -RibbonPath.HEIGHT - 60, l.z()));
            l.name().setVisible(p != null && show > 0);
            if (p == null) {
                order.remove(l);
            } else {
                at.put(l, p);
            }
        }
        order.sort(Comparator.comparingDouble((Lane l) -> at.get(l).getY()).reversed());
        List<double[]> taken = new ArrayList<>();
        for (Lane l : order) {
            HBox n = l.name();
            n.autosize();
            double w = n.getWidth();
            double h = n.getHeight();
            double x = at.get(l).getX() - w / 2;
            if (x + w / 2 > 0 && x + w / 2 < getWidth()) { // over an island in view: all of the name, too
                x = Math.max(8, Math.min(getWidth() - w - 8, x));
            }
            double y = at.get(l).getY() - h - 6;
            for (double[] t : taken) { // from the lowest up, so moving up is always free
                if (x < t[0] + t[2] + 6 && t[0] < x + w + 6 && y + h + 4 > t[1]) {
                    y = Math.min(y, t[1] - h - 4);
                }
            }
            taken.add(new double[]{x, y, w});
            n.relocate(x, y);
        }
    }
}
