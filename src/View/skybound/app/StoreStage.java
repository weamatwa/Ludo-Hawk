package View.skybound.app;

import Model.BoostDice;
import Model.PlayerColor;
import Model.StepDie;
import View.skybound.art.ArtKit;
import View.skybound.art.DieShape;
import View.skybound.art.DieSkins;
import View.skybound.art.Look;
import View.skybound.art.SymbolArt;
import View.skybound.art.TrailPainter;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.geometry.Rectangle2D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.Scene;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SnapshotParameters;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The store's turntable: the pawns in all four colours, the two dice, a piece that pulls its trail behind it, a
 * whole set together, or one of the {@link StoreScenes}. The ground (platform, shadows and trail) is painted, what
 * stands on it is a small 3D scene over it. On a computer without 3D graphics everything is painted flat. The same
 * class makes the still pictures of the cards.
 */
final class StoreStage extends Pane {

    /** What stands on it. */
    enum Show { PAWNS, DICE, TRAIL, SET, SYMBOL, CAPTURE, VICTORY, NAME, BOARD }

    /** The moment the still pictures show, and the live one with reduced motion. */
    static final double STILL = 1.5;

    private static final PlayerColor[] COLORS = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE,
        PlayerColor.RED};
    /** Seconds a particle of a trail lives, and how many appear in a second. */
    private static final double LIFE = 2.2;
    private static final double RATE = 13;

    /** How a show is laid out; lengths in radii of a piece's foot. */
    private record Plan(double tilt, double ring, double wide, double high, double lift, double die, double speed) { }

    private static final Map<Show, Plan> PLANS = new EnumMap<>(Map.of(
            Show.PAWNS, new Plan(27, 1.75, 6.5, 6.1, 0.55, 0, 0.42),
            Show.DICE, new Plan(33, 0, 7.8, 6.1, 0.75, 1.12, 0.5),
            Show.TRAIL, new Plan(38, 2.3, 7.9, 7.1, 0.35, 0, 0.95),
            Show.SET, new Plan(36, 3.3, 9.6, 8.9, 0.6, 0.66, 0.42),
            Show.SYMBOL, new Plan(24, 2.3, 8.4, 8.7, 1.6, 0, 0.42),
            Show.VICTORY, new Plan(14, 0.5, 6.2, 7.6, 2.75, 0, 0.42)));
    /** A symbol on a card: two pawns and the medallion between them, so all of it is large. */
    private static final Plan SYMBOL_CARD = new Plan(20, 2.3, 7.9, 5.8, 0.75, 0, 0);

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final boolean solid;
    private final Canvas ground = new Canvas();
    private final Group world = new Group();
    private final PointLight key = new PointLight(Color.gray(0.48));
    private final PointLight fill = new PointLight(Color.gray(0.3));
    private final SubScene scene;
    private final List<Affine> pawns = new ArrayList<>();
    private final List<Affine> dice = new ArrayList<>();
    private final List<MeshView> dieMeshes = new ArrayList<>();
    private final TriangleMesh dieShape;
    private Show show;
    private Look.Style style = Look.Style.PLAIN;
    /** Which symbol, effect or theme: the end of the item's id. */
    private String word = "";
    /** The player's row that stands here for a frame or a title. */
    private StoreScenes.Sample sample;
    /** Makes the pictures of the cards. */
    private boolean cards;
    /** The item a set is shown for: it stands out a little from the rest. */
    private Show chosen;
    private double time = STILL;

    StoreStage(ArtKit art, Supplier<ViewSettings> settings, boolean solid) {
        this.art = art;
        this.settings = settings;
        this.solid = solid;
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT); // pictures are never mirrored
        setMouseTransparent(true);
        setMinSize(0, 0);
        getChildren().add(ground);
        if (!solid) {
            scene = null;
            dieShape = null;
            return;
        }
        dieShape = new DieShape().mesh();
        scene = new SubScene(new Group(new AmbientLight(Color.gray(0.52)), key, fill, world), 10, 10, true,
                SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        scene.setCamera(new PerspectiveCamera(false));
        scene.setManaged(false);
        getChildren().add(scene);
    }

    /** One that only makes the still pictures of the cards. */
    static StoreStage forCards(ArtKit art, Supplier<ViewSettings> settings, boolean solid) {
        StoreStage s = new StoreStage(art, settings, solid);
        s.cards = true;
        return s;
    }

    /** Puts a whole set on it, with {@code item} a little larger than the rest. */
    void showSet(Look.Style in, Show item) {
        show(Show.SET, in);
        chosen = item;
        place();
    }

    /** How large one kind of thing in a set is, against its usual size. */
    private double share(Show kind) {
        return show != Show.SET || chosen == null ? 1 : chosen == kind ? 1.12 : 0.9;
    }

    /** Puts something else on it. */
    void show(Show what, Look.Style in) {
        show(what, in, "");
    }

    /** A player's row in the middle, in place of anything else. */
    void showName(StoreScenes.Sample row) {
        show(Show.NAME, Look.Style.PLAIN);
        sample = row;
        // the stage itself is never mirrored, but a name is
        row.setNodeOrientation(Words.rightToLeft() ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        getChildren().add(row);
        requestLayout();
    }

    /** @param word which symbol, effect or theme; "" for the others */
    void show(Show what, Look.Style in, String word) {
        getChildren().remove(sample);
        sample = null;
        if (what == Show.CAPTURE || what == Show.VICTORY) {
            if (what != show || !word.equals(this.word)) {
                time = StoreScenes.beginning(what);
            }
        }
        this.word = word;
        chosen = null;
        show = what;
        style = in;
        world.getChildren().clear();
        pawns.clear();
        dice.clear();
        dieMeshes.clear();
        if (solid && what != null) {
            for (int i = 0; i < standing(); i++) {
                // a trail is sold alone, so its piece is a plain one
                add(Pawn3D.of(art, color(i), what == Show.TRAIL ? Look.Style.PLAIN : in,
                        what == Show.SYMBOL ? word : ""), pawns);
            }
            for (int i = 0; (what == Show.DICE || what == Show.SET) && i < 2; i++) {
                MeshView die = new MeshView(dieShape);
                dieMeshes.add(die);
                add(new Group(die), dice);
            }
            dress();
        }
        if (solid) {
            scene.setVisible(!world.getChildren().isEmpty());
        }
        place();
    }

    private void add(Group model, List<Affine> places) {
        Affine a = new Affine();
        model.getTransforms().add(a);
        places.add(a);
        world.getChildren().add(model);
    }

    /** Whether everything on it has its surface; until then the dice are not shown. */
    boolean isReady() {
        dress();
        return dieMeshes.stream().allMatch(MeshView::isVisible);
    }

    /** The dice get their surfaces when they are made; the screen never waits for them. */
    private void dress() {
        boolean made = !dieMeshes.isEmpty() && DieSkins.isReady(style);
        for (int i = 0; i < dieMeshes.size(); i++) {
            MeshView die = dieMeshes.get(i);
            die.setVisible(made);
            if (made && die.getMaterial() == null) {
                die.setMaterial(i == 0 ? DieSkins.of(style).step : DieSkins.of(style).boost);
            }
        }
    }

    /** Shows the moment {@code t}, in seconds. */
    void at(double t) {
        time = t;
        if (show != Show.BOARD && show != Show.NAME) { // those two never move
            place();
        }
    }

    /** A still picture of what stands on it, for a place {@code w} by {@code h}. */
    Image picture(double w, double h) {
        if (getScene() == null) {
            setManaged(false); // it has the size it is told
            new Scene(new Group(this)); // 3D is drawn only inside a scene
        }
        // twice as large as shown: smooth edges, and sharp on screens that enlarge everything
        resize(2 * w, 2 * h);
        fit();
        at(STILL);
        SnapshotParameters how = new SnapshotParameters();
        how.setFill(Color.TRANSPARENT);
        how.setViewport(new Rectangle2D(0, 0, 2 * w, 2 * h));
        return snapshot(how, null);
    }

    double time() {
        return time;
    }

    @Override
    protected void layoutChildren() {
        fit();
        if (sample != null) {
            sample.fit(getWidth() * 0.86, getHeight() * 0.6, 1.5);
            sample.autosize();
            sample.relocate((getWidth() - sample.getWidth()) / 2, (getHeight() - sample.getHeight()) / 2);
        }
    }

    private void fit() {
        double w = Math.max(1, getWidth());
        double h = Math.max(1, getHeight());
        if (ground.getWidth() == w && ground.getHeight() == h) {
            return;
        }
        ground.setWidth(w);
        ground.setHeight(h);
        if (solid) {
            scene.setWidth(w);
            scene.setHeight(h);
        }
        place();
    }

    private Plan plan() {
        return show == Show.SYMBOL && cards ? SYMBOL_CARD : PLANS.get(show);
    }

    /** One foot radius in pixels, so the whole show fits. */
    private double unit(Plan p) {
        return Math.min(ground.getWidth() / p.wide, ground.getHeight() / p.high);
    }

    /** The ground: x to the right, y down, z away; tipped toward the viewer around the middle of the view. */
    private Affine floor(Plan p) {
        double u = unit(p);
        Affine a = new Affine();
        a.appendTranslation(ground.getWidth() / 2, ground.getHeight() / 2 + p.lift * u, 0);
        a.appendRotation(p.tilt, Point3D.ZERO, new Point3D(1, 0, 0));
        a.appendScale(u, u, u);
        return a;
    }

    /** Where piece {@code i} stands at {@code t}. */
    private Point3D pieceAt(Plan p, double t, int i) {
        return switch (show) {
            // side by side, the outer ones a little nearer, so every medallion is seen
            case SYMBOL -> cards ? new Point3D(i == 0 ? -2.55 : 2.55, 0, 0)
                    : new Point3D(-2.52 + 1.68 * i, 0, i == 0 || i == 3 ? -0.2 : 0.5);
            case VICTORY -> Point3D.ZERO;
            default -> onRing(p, angle(p, t, i));
        };
    }

    /** How piece {@code i} is turned, in degrees. A symbol is on the front, so its pawns only look about a little. */
    private double turn(Plan p, int i) {
        return switch (show) {
            case SYMBOL -> cards ? 0 : 24 * Math.sin((time - STILL) * 0.9 + i * 0.5);
            case VICTORY -> 20 * Math.sin((time - STILL) * 0.9);
            default -> Math.toDegrees(-time * p.speed * 1.4) + 20;
        };
    }

    /** Where the piece at {@code angle} stands on the ring. */
    private static Point3D onRing(Plan p, double angle) {
        return new Point3D(Math.cos(angle) * p.ring, 0, -Math.sin(angle) * p.ring);
    }

    private double angle(Plan p, double t, int i) {
        // the still picture of a set has its pieces in the corners and the dice between them
        // and that of a trail has all of it in front
        double first = STILL * p.speed + switch (show) {
            case SET -> Math.PI / 4;
            case TRAIL -> 0.75;
            default -> -0.28;
        };
        return first - t * p.speed + i * Math.PI / 2;
    }

    /** Where die {@code i} is: beside the other one, and in a set floating over the middle. */
    private Point3D dieAt(Plan p, int i, double t) {
        double x = (i == 0 ? -1 : 1) * p.die * (show == Show.SET ? 1.3 : 1.42);
        double up = show == Show.SET ? 1.35 : 1.75;
        return new Point3D(x, -up - 0.12 * Math.sin(t * 1.3 + i * 2), 0);
    }

    private void place() {
        if (ground.getWidth() < 2 || ground.getHeight() < 2) {
            return;
        }
        GraphicsContext g = ground.getGraphicsContext2D();
        g.clearRect(0, 0, ground.getWidth(), ground.getHeight());
        if (show == null) {
            return;
        }
        double wide = ground.getWidth();
        double high = ground.getHeight();
        switch (show) {
            case CAPTURE -> StoreScenes.capture(g, art, settings.get(), word, wide, high, time);
            case VICTORY -> StoreScenes.sky(g, art, settings.get(), word, wide, high, time);
            case BOARD -> StoreScenes.theme(g, art, word, wide, high);
            case NAME -> glow(g);
            default -> { }
        }
        Plan p = plan();
        if (p == null) {
            return;
        }
        Affine floor = floor(p);
        double u = unit(p);
        platform(g, p, floor);
        trails(g, p, floor, u);
        shadows(g, p, floor, u);
        if (show == Show.SYMBOL) {
            double size = cards ? 3.3 : 2.9;
            SymbolArt.paint(g, word, ground.getWidth() / 2, ground.getHeight() / 2 + (cards ? -0.95 : -2.7) * u,
                    size * u, art.palette().gold());
        }
        if (!solid) {
            paintFlat(g, p, floor, u);
            return;
        }
        double w = ground.getWidth();
        double h = ground.getHeight();
        key.setTranslateX(w / 2 - u * 6);
        key.setTranslateY(h / 2 - u * 9);
        key.setTranslateZ(-u * 11);
        fill.setTranslateX(w / 2 + u * 7);
        fill.setTranslateY(h / 2 + u * 2);
        fill.setTranslateZ(-u * 11);
        for (int i = 0; i < pawns.size(); i++) {
            Point3D at = pieceAt(p, time, i);
            Affine a = new Affine(floor);
            a.appendTranslation(at.getX(), at.getY(), at.getZ());
            a.appendRotation(turn(p, i), Point3D.ZERO, new Point3D(0, 1, 0));
            a.appendScale(share(Show.PAWNS), share(Show.PAWNS), share(Show.PAWNS));
            pawns.get(i).setToTransform(a);
        }
        for (int i = 0; i < dice.size(); i++) {
            Point3D at = dieAt(p, i, time);
            Affine a = new Affine(floor);
            a.appendTranslation(at.getX(), at.getY(), at.getZ());
            a.appendRotation((i == 0 ? 28 : -34) + Math.toDegrees(time * p.speed) * (i == 0 ? 1 : -1), Point3D.ZERO,
                    new Point3D(0, 1, 0));
            a.appendRotation(i == 0 ? 14 : -12, Point3D.ZERO, new Point3D(1, 0, 0.5));
            double size = p.die * share(Show.DICE);
            a.appendScale(size, size, size);
            dice.get(i).setToTransform(a);
        }
    }

    private Point2D seen(Affine floor, Point3D p) {
        return IslandStage3D.project(floor.transform(p), ground.getWidth(), ground.getHeight());
    }

    /** How much larger or smaller something at {@code p} looks than in the middle. */
    private double near(Affine floor, Point3D p, double u) {
        double x = seen(floor, p.add(0.5, 0, 0)).getX() - seen(floor, p.subtract(0.5, 0, 0)).getX();
        return x / u;
    }

    /** A soft light behind everything. */
    private void glow(GraphicsContext g) {
        boolean night = settings.get().mode() == ArtKit.Mode.NIGHT;
        Color light = night ? Color.web("#7FA3DC") : Color.WHITE;
        g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, alpha(light, night ? 0.26 : 0.85)), new Stop(1, alpha(light, 0))));
        g.fillOval(0, 0, ground.getWidth(), ground.getHeight());
    }

    /** A soft light and a round stone everything stands on. */
    private void platform(GraphicsContext g, Plan p, Affine floor) {
        double r = show == Show.VICTORY ? 1.7 : Math.max(p.ring + 1.35, 2.85);
        Point2D left = seen(floor, new Point3D(-r, 0, 0));
        Point2D right = seen(floor, new Point3D(r, 0, 0));
        double top = seen(floor, new Point3D(0, 0, r)).getY();
        double bottom = seen(floor, new Point3D(0, 0, -r)).getY();
        double cx = (left.getX() + right.getX()) / 2;
        double rx = (right.getX() - left.getX()) / 2;
        double ry = (bottom - top) / 2;
        boolean night = settings.get().mode() == ArtKit.Mode.NIGHT;
        Color gold = art.palette().gold();
        if (show != Show.VICTORY) {
            glow(g);
        }
        double edge = ry * 0.10;
        g.setFill(night ? Color.web("#0B1526", 0.85) : Color.web("#A9B4C4", 0.75));
        g.fillOval(cx - rx, top + edge, 2 * rx, 2 * ry);
        g.setFill(new RadialGradient(0, 0, 0.5, 0.42, 0.62, true, CycleMethod.NO_CYCLE,
                new Stop(0, night ? Color.web("#2C405F") : Color.web("#FFFDF7")),
                new Stop(1, night ? Color.web("#182740") : Color.web("#DDE3EC"))));
        g.fillOval(cx - rx, top, 2 * rx, 2 * ry);
        g.setStroke(alpha(gold, 0.85));
        g.setLineWidth(Math.max(1, rx / 130));
        g.strokeOval(cx - rx, top, 2 * rx, 2 * ry);
        g.setStroke(alpha(gold, 0.30));
        g.strokeOval(cx - rx * 0.93, top + ry * 0.065, 2 * rx * 0.93, 2 * ry * 0.93);
    }

    private void shadows(GraphicsContext g, Plan p, Affine floor, double u) {
        for (int i = 0; i < standing(); i++) {
            shadow(g, floor, pieceAt(p, time, i), u, 1.5, 0.42);
        }
        for (int i = 0; p.die > 0 && i < 2; i++) {
            Point3D at = dieAt(p, i, time);
            shadow(g, floor, new Point3D(at.getX(), 0, 0), u, p.die * 1.75, 0.30);
        }
    }

    private int standing() {
        return switch (show) {
            case TRAIL, VICTORY -> 1;
            case PAWNS, SET -> 4;
            case SYMBOL -> cards ? 2 : 4;
            default -> 0;
        };
    }

    /** Whose piece {@code i} is. */
    private PlayerColor color(int i) {
        return standing() == 1 ? StoreScenes.OWN : COLORS[show == Show.SYMBOL && cards ? 2 + i : i];
    }

    private void shadow(GraphicsContext g, Affine floor, Point3D at, double u, double r, double dark) {
        Point2D c = seen(floor, at);
        double rx = r * u * near(floor, at, u);
        double ry = rx * Math.sin(Math.toRadians(plan().tilt));
        Color ink = Color.web("#061124");
        g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE, new Stop(0, alpha(ink, dark)),
                new Stop(0.5, alpha(ink, dark * 0.6)), new Stop(1, alpha(ink, 0))));
        g.fillOval(c.getX() + rx * 0.1 - rx, c.getY() - ry, 2 * rx, 2 * ry);
    }

    /** What the pieces leave behind on their way round. It follows from the time alone, so a still picture has it. */
    private void trails(GraphicsContext g, Plan p, Affine floor, double u) {
        if (show != Show.TRAIL && show != Show.SET || style == Look.Style.PLAIN) {
            return;
        }
        boolean low = settings.get().quality() == ArtKit.Quality.LOW;
        double rate = low ? RATE / 2 : RATE;
        // in a set the pieces are slower and nearer to each other, so their trails last as long as the gap allows
        double life = show == Show.SET ? 2.3 : LIFE;
        for (int i = 0; i < standing(); i++) {
            Color own = art.palette().player(color(i));
            for (int n = (int) Math.ceil((time - life) * rate); n <= time * rate; n++) {
                double born = n / rate;
                Point3D at = onRing(p, angle(p, born, i));
                Point2D c = seen(floor, at);
                g.save();
                g.setGlobalAlpha(share(Show.TRAIL) < 1 ? 0.6 : 1);
                TrailPainter.paint(g, style, own, c.getX(), c.getY() - u * 0.12, 0.75 * u * near(floor, at, u),
                        Ease.clamp((time - born) / life), n * 31 + i * 7);
                g.restore();
            }
        }
    }

    /** Without 3D: the pieces and dice as the flat board paints them, the far ones first. */
    private void paintFlat(GraphicsContext g, Plan p, Affine floor, double u) {
        Map<PlayerColor, Look> before = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, Look> worn = new EnumMap<>(PlayerColor.class);
        Look look = show == Show.TRAIL ? Look.PLAIN
                : new Look(style, style, style, show == Show.SYMBOL ? word : "", "", "", "", "");
        for (PlayerColor c : COLORS) {
            before.put(c, art.look(c));
            worn.put(c, look);
        }
        art.setLooks(worn);
        try {
            java.util.stream.IntStream.range(0, standing()).boxed()
                    .sorted(java.util.Comparator.comparingDouble(i -> -pieceAt(p, time, i).getZ()))
                    .forEach(i -> {
                        Point3D at = pieceAt(p, time, i);
                        Point2D c = seen(floor, at);
                        art.paintPiece(g, new ArtKit.PieceLook(color(i), c.getX(),
                                c.getY() - u * 0.5, u * near(floor, at, u) * 1.12, 0, 0, 0, 0, false, time));
                    });
            for (int i = 0; p.die > 0 && i < 2; i++) {
                Point2D c = seen(floor, dieAt(p, i, time).add(0, show == Show.SET ? 1.6 : 1.1, 0));
                art.paintDie(g, c.getX(), c.getY(), u * p.die * 2, i == 0 ? 6 : BoostDice.FACES,
                        i == 0 ? StepDie.FACES : BoostDice.FACES, 0, i == 0 ? -0.12 : 0.14, i == 1, style);
            }
        } finally {
            art.setLooks(before);
        }
    }

    private static Color alpha(Color c, double a) {
        return Color.color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }
}
