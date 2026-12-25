package View.skybound.app;

import Model.PlayerColor;
import Model.StepDie;
import View.skybound.art.ArtKit;
import View.skybound.art.DieShape;
import View.skybound.art.DieSkins;
import View.skybound.art.Look;
import View.skybound.art.Scenery;
import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import View.skybound.art.rider.RiderFigure;
import View.skybound.art.rider.RiderPortraits;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Affine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * "Who starts?", asked and answered before the first turn: the riders stand on floating stones, one die falls to each
 * of them, and the highest one starts. The game has already chosen the starter; the dice come from {@link DrawRolls}
 * and only show it. The board stays under a thin veil and comes back without a cut.
 */
public final class SkyDraw extends CutScene {

    /** A player, in the order of the turns. */
    public record Seat(PlayerColor color, String name) { }

    static final double SECONDS = 4.2;
    static final double VEIL_IN = 0.5;
    static final double RISE = 0.4;
    static final double FALL = 0.9;
    /** All dice are at rest and the highest one begins to glow. */
    static final double RESULT = 2.5;
    static final double SINK = 3.4;
    /** One die, from the clouds to rest. */
    static final double THROW = 1.25;
    private static final double RISING = 0.55;
    private static final double[] YAW = {0.24, -0.2, 0.17, -0.26};

    // the stage; lengths in halves of a rider's height
    /** Half an edge of a die. */
    static final double HALF = 0.4;
    /** The dish a die falls into: in front of the rider, tipped toward the viewer so the upper face can be read. */
    static final Point3D DISH = new Point3D(0, 0.76, -1.56);
    static final double TIP = 52;
    private static final double DISH_SIZE = 0.86;
    private static final double STONE_SIZE = 0.98;
    /** How steeply the camera looks down, and how far away it is. */
    private static final double PITCH = 13;
    private static final double EYE = 16;
    /** Room for one rider with half-open wings, and for a rider above its dish, crest to rim. */
    private static final double WIDE = 3.05;
    private static final double TALL = 4.75;
    /** The outer two of three or four stand nearer, so they reach a little lower. */
    private static final double NEARER = 0.3;
    /** The highest point of a proud rider over its stone. */
    static final double CREST = 2.35;

    private static final Color INK = Color.web("#101B30");
    /** Under the light of this stage a white die would lose its edges. */
    private static final Color IVORY = Color.web("#EFE8DC");
    private static final Color SHADE = Color.web("#0A1428");

    // ---- where and when, without a window -----------------------------------------------------------------------

    /**
     * Where everything goes in a window.
     *
     * @param unit pixels of one length of the stage
     * @param gap from one rider to the next, in lengths of the stage
     * @param headline middle of the line of text at the top
     * @param stage where the middle of the stage is on screen, from the top
     * @param names middle of the line of names
     */
    record Plan(double width, double height, int players, boolean mirrored, double unit, double gap, double headline,
                double headlineSize, double stage, double names, double nameSize, double nameWidth) {

        static Plan of(double w, double h, double scale, int players, boolean mirrored) {
            double head = Math.min(Math.max(38 * scale, h * 0.055), h * 0.075);
            double name = Math.min(Math.max(21 * scale, h * 0.025), h * 0.046);
            double slot = w * 0.9 / players;
            double tall = players < 3 ? TALL : TALL + NEARER;
            double free = h * 0.92 - head * 1.7 - name * 2.1;
            double unit = Math.min(slot / WIDE, free / tall);
            // the headline, the stage and the names are one block in the middle of the window
            double block = head * 1.7 + unit * tall + name * 2.1;
            double top = (h - block) / 2;
            double gap = Math.min(slot / unit, 4.1);
            return new Plan(w, h, players, mirrored, unit, gap, top + head * 0.85, head,
                    top + head * 1.7 + unit * TALL * 0.5, top + block - name * 1.05, name,
                    Math.min(slot, gap * unit) - name);
        }

        /** Where rider {@code i} stands. With three or four, the outer ones are a little nearer: a shallow half circle. */
        Point3D place(int i) {
            double side = side(i);
            return new Point3D(side * (players - 1) / 2.0 * gap, 0, players < 3 ? 0 : -0.5 * side * side);
        }

        /** -1 for the outermost on the left, 1 on the right. The first player is where reading begins. */
        private double side(int i) {
            int at = mirrored ? players - 1 - i : i;
            return players == 1 ? 0 : 2.0 * at / (players - 1) - 1;
        }

        /** The middle of a name {@code wide} pixels wide that belongs at {@code x}: the whole name stays in the window. */
        double inside(double x, double wide) {
            double least = wide / 2 + width * 0.012;
            return Math.max(least, Math.min(width - least, x));
        }

        /** How far below its place something has to be so nobody sees it. */
        double below() {
            return (height - stage) / unit + CREST + 1.2;
        }

        /** How far above its dish a die has to be so nobody sees it. */
        double above() {
            return stage / unit + 2.6;
        }

        /** The camera at {@code near} (0 far, 1 moved in on the starter): sideways, up or down, and distance. */
        double[] eye(double near, int starter) {
            return new double[]{place(starter).getX() * 0.03 * near, (height / 2 - stage) / unit,
                    EYE * (1 - 0.04 * near)};
        }

        /** Where a point of the stage is on screen. The camera itself is set from the same numbers. */
        Point2D project(Point3D p, double near, int starter) {
            double[] eye = eye(near, starter);
            double c = Math.cos(Math.toRadians(PITCH));
            double s = Math.sin(Math.toRadians(PITCH));
            double y = p.getY() - MIDDLE;
            double k = unit * EYE / (y * s + p.getZ() * c + eye[2]);
            return new Point2D(width / 2 + (p.getX() - eye[0]) * k,
                    height / 2 + (y * c - p.getZ() * s - eye[1]) * k);
        }

        double fieldOfView() {
            return Math.toDegrees(2 * Math.atan(height / 2 / (unit * EYE)));
        }
    }

    /** The height of the stage's middle: between the crest and the lower rim of the dish. */
    private static final double MIDDLE = -0.08;

    /** From 0 to 1 between two moments, soft at both ends. */
    static double during(double t, double from, double to) {
        double s = Ease.clamp((t - from) / (to - from));
        return s * s * (3 - 2 * s);
    }

    /** How much of the veil hides the board; none of it at the first and at the last moment. */
    static double veil(double t) {
        return during(t, 0, VEIL_IN) * (1 - during(t, SINK + 0.2, SECONDS));
    }

    /** How far down stone {@code i} is, as a share of the way out of the window. */
    static double down(double t, int i) {
        double up = Ease.LIFT.at((t - RISE - i * 0.05) / RISING);
        double sink = Ease.clamp((t - SINK) / 0.6);
        return 1 - up + sink * sink;
    }

    /** When the die of player {@code i} begins to fall: one after another, and the last is at rest before the result. */
    static double fall(int i, int players) {
        return FALL + (players < 2 ? 0 : i * Math.min(0.14, (RESULT - 0.05 - THROW - FALL) / (players - 1)));
    }

    /** The own time of a die, 0 to 1. */
    static double thrown(double t, int i, int players) {
        return Ease.clamp((t - fall(i, players)) / THROW);
    }

    /** How high a die is over its dish, for one that begins {@code from} above it: it falls, then bounces twice. */
    static double air(double u, double from) {
        double hit = DiceThrow.CONTACTS.get(0).at();
        if (u < hit) {
            double s = Math.max(0, u) / hit;
            return from * (1 - 0.25 * s - 0.75 * s * s);
        }
        return DiceThrow.hop(u) * 2.1 * HALF;
    }

    /** The turn of rider {@code i} toward the starter, in degrees. */
    static double glance(Plan p, int i, int starter) {
        double away = p.place(starter).getX() - p.place(i).getX();
        return i == starter ? 0 : -Math.signum(away) * Math.min(46, 26 + 4 * Math.abs(away));
    }

    /** {@code c}, made darker or lighter until it can be read as text on {@code behind}. */
    static Color legible(Color c, Color behind) {
        Color to = light(behind) > 0.3 ? Color.BLACK : Color.WHITE;
        for (int i = 0; i <= 20; i++) {
            Color made = c.interpolate(to, i / 20.0);
            if (contrast(made, behind) >= 5.5) {
                return made;
            }
        }
        return to;
    }

    static double contrast(Color a, Color b) {
        double x = light(a) + 0.05;
        double y = light(b) + 0.05;
        return Math.max(x, y) / Math.min(x, y);
    }

    private static double light(Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(double v) {
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    // ---- the picture --------------------------------------------------------------------------------------------

    /** One rider's part of the stage. */
    private final class Stand {
        final Group node = new Group();
        final Affine place = new Affine();
        final RiderFigure rider;
        final Affine stance = new Affine();
        final DiceThrow roll;
        final Affine die = new Affine();
        final MeshView cube;
        final PhongMaterial dieSkin = new PhongMaterial();
        final Affine shadow = new Affine();
        final PhongMaterial shadowSkin;
        final PhongMaterial halo;
        final Canvas cloud = new Canvas();
        final HBox row;
        final Label name;

        Stand(int i) {
            Seat seat = seats.get(i);
            Color own = art.palette().player(seat.color);
            name = Ui.label(seat.name, "display");
            row = signed(name);
            double yaw = YAW[i % YAW.length];
            roll = new DiceThrow(values[i], StepDie.FACES, seed * 31 + i, yaw);
            if (!solid) {
                rider = null;
                cube = null;
                shadowSkin = null;
                halo = null;
                return;
            }
            MeshView stone = stone(own, STONE_SIZE, false);
            MeshView dish = stone(own, DISH_SIZE, true);
            Affine tipped = new Affine();
            tipped.appendTranslation(DISH.getX(), DISH.getY(), DISH.getZ());
            tipped.appendRotation(TIP, Point3D.ZERO, new Point3D(1, 0, 0));
            dish.getTransforms().add(tipped);
            rider = new RiderFigure(Rider.of(seat.color), own);
            rider.node().getTransforms().add(stance);
            DieSkins skins = DieSkins.of(Look.Style.PLAIN);
            // its own material: the kept one is shared with the dice of the game and must not change
            dieSkin.setDiffuseMap(skins.step.getDiffuseMap());
            dieSkin.setBumpMap(skins.step.getBumpMap());
            dieSkin.setSpecularColor(skins.step.getSpecularColor());
            dieSkin.setSpecularPower(skins.step.getSpecularPower());
            cube = new MeshView(DIE);
            cube.setMaterial(dieSkin);
            cube.getTransforms().add(die);
            shadowSkin = new PhongMaterial(SHADE, softSpot(), null, null, null);
            halo = new PhongMaterial(Color.TRANSPARENT, softSpot(), null, null, null);
            MeshView under = quad(shadowSkin);
            under.getTransforms().add(shadow);
            MeshView feet = quad(new PhongMaterial(glass(SHADE, 0.5),
                    softSpot(), null, null, null));
            Affine flat = new Affine();
            flat.appendTranslation(0.06, -0.012, 0.03);
            flat.appendScale(0.82, 1, 0.7);
            feet.getTransforms().add(flat);
            MeshView glow = quad(halo);
            Affine round = new Affine(tipped);
            round.appendTranslation(0, -0.03, 0);
            round.appendScale(1.3, 1, 1.3);
            glow.getTransforms().add(round);
            node.getTransforms().add(place);
            // what can be seen through comes last
            node.getChildren().addAll(stone, dish, cube, rider.node(), feet, under, glow);
        }

        /** The player's sign and name side by side. */
        private HBox signed(Label text) {
            HBox box = Words.turns(new HBox(text));
            box.setAlignment(Pos.CENTER);
            box.setManaged(false);
            return box;
        }
    }

    private static final TriangleMesh DIE = die();

    private final List<Seat> seats;
    private final int starter;
    private final long seed;
    private final int[] values;
    private final SoundBank sound;
    private final boolean solid;
    private final Region veil = new Region();
    private final Circle sun = new Circle();
    private final Pane air = new Pane();
    private final Canvas[] high = {new Canvas(), new Canvas()};
    private final Canvas hawk = new Canvas();
    private final Label question = Words.turns(Ui.label("Who starts?", "display"));
    private final Label answer;
    private final HBox answerRow;
    private final List<Stand> stands = new ArrayList<>();
    private final Affine view = new Affine();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final PointLight gold = new PointLight(Color.BLACK);
    private final Canvas flat;
    private SubScene scene;
    private Plan plan;
    private double scaled;

    /**
     * @param seats the players in the order of their turns, two to four
     * @param starter the place in {@code seats} of the player the game has chosen
     * @param seed the same one gives the same dice
     */
    public SkyDraw(ArtKit art, Supplier<ViewSettings> settings, SoundBank sound, List<Seat> seats, int starter,
                   long seed, Runnable done) {
        this(art, settings, sound, seats, starter, seed, done, Platform.isSupported(ConditionalFeature.SCENE3D));
    }

    SkyDraw(ArtKit art, Supplier<ViewSettings> settings, SoundBank sound, List<Seat> seats, int starter, long seed,
            Runnable done, boolean solid) {
        super(art, settings, SECONDS, done);
        this.sound = sound;
        this.seats = List.copyOf(seats);
        this.starter = starter;
        this.seed = seed;
        this.solid = solid;
        values = DrawRolls.of(seats.size(), starter, seed);
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT); // pictures are never mirrored
        for (int i = 0; i < seats.size(); i++) {
            stands.add(new Stand(i));
        }
        answer = Ui.label(seats.get(starter).name + " starts", "display");
        answerRow = stands.get(starter).signed(answer);
        veil.setManaged(false);
        sun.setManaged(false);
        air.setManaged(false);
        question.setManaged(false);
        Color[] sky = sky();
        veil.setStyle("-fx-background-color: linear-gradient(to bottom, " + Styles.rgb(sky[0]) + ", "
                + Styles.rgb(sky[1]) + ");");
        sun.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#FFE9AE", night() ? 0.6 : 0.95)),
                new Stop(0.45, Color.web("#FFD777", night() ? 0.26 : 0.5)), new Stop(1, Color.web("#FFD777", 0))));
        flat = solid ? null : new Canvas();
        getChildren().add(veil);
        for (Stand s : stands) {
            s.cloud.setManaged(false);
            getChildren().add(s.cloud);
        }
        getChildren().add(sun);
        if (solid) {
            getChildren().add(stage());
        } else {
            getChildren().add(flat);
        }
        air.getChildren().addAll(high);
        air.getChildren().add(hawk);
        getChildren().add(air);
        for (Stand s : stands) {
            getChildren().add(s.row);
        }
        getChildren().addAll(question, answerRow);
        for (Node n : getChildren()) {
            n.setOpacity(0);
        }
    }

    private SubScene stage() {
        DirectionalLight key = new DirectionalLight(Color.web(night() ? "#B9C6E2" : "#D8CBB4"));
        key.setDirection(new Point3D(0.5, 0.85, 0.6));
        DirectionalLight rim = new DirectionalLight(Color.web(night() ? "#4A5C82" : "#55697E"));
        rim.setDirection(new Point3D(-0.85, 0.1, 0.35));
        Group world = new Group(new AmbientLight(Color.web(night() ? "#4C5468" : "#75797F")), key, rim, gold);
        for (Stand s : stands) {
            world.getChildren().add(s.node);
        }
        gold.getScope().add(stands.get(starter).node);
        scene = new SubScene(world, 10, 10, true, settings.get().quality() == ArtKit.Quality.HIGH
                ? SceneAntialiasing.BALANCED : SceneAntialiasing.DISABLED);
        scene.setFill(Color.TRANSPARENT);
        scene.setManaged(false);
        camera.setNearClip(1);
        camera.setFarClip(60);
        camera.setVerticalFieldOfView(true);
        camera.getTransforms().add(view);
        scene.setCamera(camera);
        return scene;
    }

    private boolean night() {
        return settings.get().mode() == ArtKit.Mode.NIGHT;
    }

    /** The colours of the veil, above and below: the sky of this board. */
    private Color[] sky() {
        Scenery here = art.scenery();
        if (here != null) {
            List<Color> c = here.sky().colors();
            return new Color[]{c.get(0), c.get(c.size() - 1)};
        }
        return night() ? new Color[]{Color.web("#0B1630"), Color.web("#2C3F63")}
                : new Color[]{Color.web("#B5D3EA"), Color.web("#F6EDDC")};
    }

    // ---- fitting ------------------------------------------------------------------------------------------------

    @Override
    protected void layoutChildren() {
        fit();
    }

    /** Everything that depends only on the size of the window; the moving pictures are painted here, once. */
    private void fit() {
        double w = Math.max(1, getWidth());
        double h = Math.max(1, getHeight());
        double k = settings.get().uiScale();
        if (plan != null && plan.width == w && plan.height == h && scaled == k) {
            return;
        }
        scaled = k;
        plan = Plan.of(w, h, k, seats.size(), Words.rightToLeft());
        veil.resizeRelocate(0, 0, w, h);
        air.resizeRelocate(0, 0, w, h);
        if (solid) {
            scene.setWidth(w);
            scene.setHeight(h);
            camera.setFieldOfView(plan.fieldOfView());
        } else {
            flat.setWidth(w);
            flat.setHeight(h);
        }
        write();
        Color white = night() ? Color.web("#8E9DBD") : Color.WHITE;
        double cloud = plan.unit * 3.5;
        for (int i = 0; i < stands.size(); i++) {
            paintCloud(stands.get(i).cloud, cloud, cloud * 0.38, white, i + 3, night() ? 0.55 : 1);
        }
        for (int i = 0; i < high.length; i++) {
            paintCloud(high[i], w * 0.62, h * 0.26, white, 20 + i, night() ? 0.4 : 0.75);
        }
        // painted small and enlarged: the edges of the shadow become as soft as those of something high in the sky
        double span = 300;
        hawk.setWidth(span);
        hawk.setHeight(span);
        GraphicsContext g = hawk.getGraphicsContext2D();
        g.clearRect(0, 0, span, span);
        art.paintHawk(g, span / 2, span / 2, 0.7, Math.toRadians(160), 0.2, 0.9, true);
        hawk.setScaleX(Math.min(w, h * 1.3) * 1.05 / span);
        hawk.setScaleY(hawk.getScaleX());
    }

    /** The texts at a size at which the longest one fits its place. */
    private void write() {
        Color[] sky = sky();
        for (int i = 0; i < stands.size(); i++) {
            Stand s = stands.get(i);
            dress(s.row, s.name, seats.get(i).color,
                    fitting(s.name.getText(), plan.nameSize, plan.nameWidth - plan.nameSize * 1.6), art.palette().text());
        }
        style(question, plan.headlineSize * 0.86, art.palette().text());
        question.applyCss();
        question.autosize();
        double most = plan.width * 0.92 - plan.headlineSize * 1.6;
        Seat first = seats.get(starter);
        dress(answerRow, answer, first.color, fitting(answer.getText(), plan.headlineSize, most),
                legible(art.palette().player(first.color), sky[0]));
    }

    private void dress(HBox row, Label text, PlayerColor color, double size, Color ink) {
        style(text, size, ink);
        row.setSpacing(size * 0.45);
        row.getChildren().setAll(Ui.emblem(art, color, size * 1.15), text);
        row.applyCss();
        row.autosize();
    }

    private static void style(Label l, double size, Color ink) {
        l.setMinWidth(USE_PREF_SIZE);
        l.setStyle(String.format(java.util.Locale.ROOT, "-fx-font-family: Georgia; -fx-font-size: %.2fpx; "
                + "-fx-text-fill: %s;", size, Styles.rgb(ink)));
    }

    /** {@code size}, or less when the text would be wider than {@code width}. */
    private static double fitting(String text, double size, double width) {
        Text t = new Text(text);
        t.setFont(Font.font("Georgia", size));
        return size * Math.min(1, width / Math.max(1, t.getLayoutBounds().getWidth() * 1.02));
    }

    /** A soft bank of cloud: many round puffs, flat below. */
    private static void paintCloud(Canvas on, double w, double h, Color white, long seed, double thick) {
        on.setWidth(w);
        on.setHeight(h);
        GraphicsContext g = on.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        Random r = new Random(seed);
        for (int i = 0; i < 26; i++) {
            double side = r.nextDouble() * 2 - 1;
            double size = h * (0.24 + 0.24 * r.nextDouble()) * (1 - 0.45 * Math.abs(side));
            double x = w / 2 + side * (w / 2 - size * 1.5);
            double y = h * 0.56 + (r.nextDouble() - 0.62) * h * 0.34 * (1 - Math.abs(side));
            g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, fade(white, thick * 0.5)), new Stop(0.5, fade(white, thick * 0.24)),
                    new Stop(1, fade(white, 0))));
            g.fillOval(x - size * 1.5, y - size, size * 3, size * 2);
        }
    }

    private static Color fade(Color c, double share) {
        return Color.color(c.getRed(), c.getGreen(), c.getBlue(), share);
    }

    // ---- one moment ---------------------------------------------------------------------------------------------

    @Override
    protected void show(double t) {
        fit();
        double shown = veil(t);
        double near = Ease.TRAVEL.at((t - RESULT) / 0.9);
        double gone = 1 - during(t, SINK + 0.35, SECONDS - 0.05);
        veil.setOpacity(shown * (settings.get().highContrast() ? 0.97 : 0.92));
        if (solid) {
            scene.setOpacity(t < RISE ? 0 : gone);
            aim(near);
        }
        for (int i = 0; i < stands.size(); i++) {
            place(i, t, near);
        }
        if (!solid) {
            flat.setOpacity(t < RISE ? 0 : gone);
            paintFlat(t);
        }
        light(t, near);
        air.setOpacity(1);
        clouds(t);

        double asked = during(t, 0.1, 0.5) * (1 - during(t, RESULT - 0.12, RESULT + 0.08));
        centre(question, plan.width / 2, plan.headline);
        question.setOpacity(asked);
        double told = during(t, RESULT + 0.06, RESULT + 0.32);
        centre(answerRow, plan.width / 2, plan.headline + (1 - Ease.LIFT.at((t - RESULT - 0.06) / 0.5)) * plan.headlineSize * 0.4);
        answerRow.setOpacity(told * (1 - during(t, SINK + 0.12, SINK + 0.5)));
    }

    private void aim(double near) {
        double[] eye = plan.eye(near, starter);
        Affine a = new Affine();
        a.appendTranslation(0, MIDDLE, 0);
        a.appendRotation(-PITCH, Point3D.ZERO, new Point3D(1, 0, 0));
        a.appendTranslation(eye[0], eye[1], -eye[2]);
        view.setToTransform(a);
    }

    private void place(int i, double t, double near) {
        Stand s = stands.get(i);
        Point3D at = plan.place(i).add(0, down(t, i) * plan.below(), 0);
        Point2D foot = plan.project(plan.place(i).add(0, DISH.getY(), DISH.getZ()), near, starter);
        centre(s.row, plan.inside(foot.getX(), s.row.getWidth()), plan.names);
        s.row.setOpacity(during(t, 0.65 + i * 0.05, 1 + i * 0.05) * (1 - during(t, SINK, SINK + 0.4)));
        if (!solid) {
            return;
        }
        double facing = plan.players < 3 ? 0 : plan.place(i).getX() * 1.6;
        Affine a = new Affine();
        a.appendTranslation(at.getX(), at.getY() + 0.025 * Math.sin(t * 1.9 + i * 1.7), at.getZ());
        a.appendRotation(facing, Point3D.ZERO, new Point3D(0, 1, 0));
        s.place.setToTransform(a);

        double u = thrown(t, i, plan.players);
        double glance = Ease.TRAVEL.at((t - RESULT - 0.12) / 0.5);
        // up to the falling die, then down with it into the dish
        double hit = fall(i, plan.players) + THROW * DiceThrow.CONTACTS.get(0).at();
        double nod = -9 * during(t, FALL - 0.2, hit - 0.25) + 19 * during(t, hit - 0.25, hit + 0.12);
        a = new Affine();
        a.appendRotation(glance(plan, i, starter) * glance, Point3D.ZERO, new Point3D(0, 1, 0));
        a.appendRotation(nod * (1 - glance), Point3D.ZERO, new Point3D(1, 0, 0));
        s.stance.setToTransform(a);
        // each has its own clock: they must not all blink at once
        s.rider.pose(Mood.CALM, i == starter ? Mood.PROUD : Mood.CALM,
                i == starter ? Ease.TRAVEL.at((t - RESULT - 0.05) / 0.45) : 0, t + i * 0.83);

        DiceThrow.Pose p = s.roll.at(u);
        double up = air(u, plan.above());
        double x = p.x() * HALF * 0.6;
        double z = p.z() * HALF * 0.55 - 0.12;
        a = dish();
        a.prependTranslation(0, -up, 0);
        a.appendTranslation(x, -(p.height() - DiceThrow.hop(u)) * HALF, z);
        a.append(DiceStage3D.turn(p));
        s.die.setToTransform(a);
        s.cube.setVisible(u > 0); // until it falls its stone is still on the way up, and the die would show with it
        a = dish();
        double wide = HALF * (1.95 + Math.min(1.2, up) * 0.5);
        a.appendTranslation(x + 0.05, -0.02, z - 0.03);
        a.appendScale(wide, 1, wide);
        s.shadow.setToTransform(a);
        s.shadowSkin.setDiffuseColor(glass(SHADE, u > 0 ? 0.8 / (1 + 2.6 * up) : 0));
    }

    private static Affine dish() {
        Affine a = new Affine();
        a.appendTranslation(DISH.getX(), DISH.getY(), DISH.getZ());
        a.appendRotation(TIP, Point3D.ZERO, new Point3D(1, 0, 0));
        return a;
    }

    /** The highest die takes the light, the others step back. */
    private void light(double t, double near) {
        double glow = during(t, RESULT, RESULT + 0.4);
        Point3D at = plan.place(starter);
        Point2D heart = plan.project(at.add(0, -0.95, 0.4), near, starter);
        sun.setCenterX(heart.getX());
        sun.setCenterY(heart.getY());
        sun.setRadius(plan.unit * (1.5 + 0.75 * Ease.LIFT.at((t - RESULT) / 0.9)));
        sun.setOpacity(glow * (1 - during(t, SINK, SINK + 0.4)));
        if (!solid) {
            return;
        }
        gold.setTranslateX(at.getX() - 0.3);
        gold.setTranslateY(at.getY() - 1.1);
        gold.setTranslateZ(at.getZ() - 3.6);
        gold.setColor(Color.BLACK.interpolate(Color.web("#8A6428"), glow));
        for (int i = 0; i < stands.size(); i++) {
            Stand s = stands.get(i);
            s.dieSkin.setDiffuseColor(IVORY.interpolate(i == starter ? Color.web("#FFE2A2")
                    : Color.gray(0.76), glow));
            s.halo.setDiffuseColor(glass(Color.web("#D9962E"), i == starter ? 0.8 * glow : 0));
        }
    }

    /** A material's colour that lets {@code 1 - share} through: the graphics card expects it already weakened. */
    private static Color glass(Color c, double share) {
        return Color.color(c.getRed() * share, c.getGreen() * share, c.getBlue() * share, share);
    }

    private void clouds(double t) {
        for (int i = 0; i < stands.size(); i++) {
            Canvas c = stands.get(i).cloud;
            double sunk = down(t, i);
            Point2D at = plan.project(plan.place(i).add(0, 0.85, 0.3), 0, starter);
            c.relocate(at.getX() - c.getWidth() / 2 + Math.sin(t * 0.8 + i) * plan.unit * 0.04,
                    at.getY() - c.getHeight() / 2 + sunk * plan.below() * plan.unit * 0.6);
            c.setOpacity(Ease.clamp(1 - sunk * 1.6) * (1 - during(t, SINK, SINK + 0.45)));
        }
        double open = during(t, FALL + 0.7, RESULT);
        double there = during(t, 0.3, 0.8) * (1 - open);
        for (int i = 0; i < high.length; i++) {
            Canvas c = high[i];
            double side = i == 0 ? -1 : 1;
            c.relocate(plan.width / 2 - c.getWidth() / 2 + side * plan.width * (0.25 + 0.12 * open - 0.01 * t),
                    -c.getHeight() * (0.5 + 0.2 * open));
            c.setOpacity(there);
        }
        double u = (t - RESULT + 0.05) / 0.85;
        hawk.setVisible(u > 0 && u < 1);
        if (hawk.isVisible()) {
            hawk.relocate(plan.width * Ease.lerp(1.25, -0.25, u) - hawk.getWidth() / 2,
                    plan.height * Ease.lerp(0.2, 0.8, u) - hawk.getHeight() / 2);
            hawk.setOpacity(Math.sin(Math.PI * u) * 0.4);
        }
    }

    private static void centre(Region r, double x, double y) {
        r.relocate(x - r.getWidth() / 2, y - r.getHeight() / 2);
    }

    /** The same story on a computer without 3D graphics: portraits, and dice painted flat. */
    private void paintFlat(double t) {
        GraphicsContext g = flat.getGraphicsContext2D();
        g.clearRect(0, 0, flat.getWidth(), flat.getHeight());
        double size = plan.unit * 2.2;
        for (int i = 0; i < stands.size(); i++) {
            double drop = down(t, i) * plan.below() * plan.unit;
            Seat seat = seats.get(i);
            double x = plan.project(plan.place(i), 0, starter).getX();
            boolean proud = i == starter && t > RESULT + 0.2;
            Image picture = RiderPortraits.of(Rider.of(seat.color), art.palette().player(seat.color),
                    proud ? Mood.PROUD : Mood.CALM, 256);
            g.drawImage(picture, x - size / 2, plan.stage - size * 0.85 + drop, size, size);
            double u = thrown(t, i, plan.players);
            double tumble = 1 - Ease.LIFT.at(u);
            int value = u < 0.8 ? 1 + ((int) (u * 16) * 5 + i) % StepDie.FACES : values[i];
            if (u <= 0) {
                continue;
            }
            double y = plan.stage + plan.unit * 1.25 + drop;
            if (i == starter) {
                double glow = during(t, RESULT, RESULT + 0.4) * 0.8;
                g.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#FFD36B", glow)), new Stop(1, Color.web("#FFD36B", 0))));
                g.fillOval(x - plan.unit, y - plan.unit, plan.unit * 2, plan.unit * 2);
            } else {
                g.setGlobalAlpha(1 - 0.35 * during(t, RESULT, RESULT + 0.4));
            }
            art.paintDie(g, x, y - air(u, plan.above()) * plan.unit, plan.unit * 0.85, value, StepDie.FACES,
                    tumble < 0.03 ? 0 : tumble, Math.sin(u * 9) * 0.5 * tumble, false);
            g.setGlobalAlpha(1);
        }
    }

    @Override
    protected void hear(double before, double t) {
        if (passed(before, t, FALL)) {
            sound.play(SoundBank.Cue.DICE);
        }
        for (int i = 0; i < seats.size(); i++) {
            if (passed(before, t, fall(i, seats.size()) + THROW * DiceThrow.CONTACTS.get(2).at())) {
                sound.play(SoundBank.Cue.LAND, 0.35);
            }
        }
        if (passed(before, t, RESULT)) {
            sound.play(SoundBank.Cue.CHIME);
        }
    }

    private static boolean passed(double before, double t, double moment) {
        return before < moment && t >= moment;
    }

    @Override
    protected void release() {
        if (scene != null) {
            scene.setRoot(new Group());
        }
        getChildren().clear();
        stands.clear();
    }

    // ---- the models ---------------------------------------------------------------------------------------------

    private static final int AROUND = 48;

    /**
     * A floating stone, one wide: a smooth top, a gold band, and rock that narrows below. A dish is flatter, and its
     * top has the player's colour, on which an ivory die is easy to see.
     */
    private static MeshView stone(Color own, double size, boolean dish) {
        // radius, height (down), place on the picture; the number of a smooth part changes at every sharp edge
        double[][] rings = dish
                ? new double[][]{{0, 0, 0, 1}, {0.86, 0, 0.43, 1}, {0.9, -0.05, 0.47, 2}, {0.97, -0.05, 0.52, 2},
                    {1, -0.01, 0.56, 2}, {1, 0.07, 0.6, 4}, {0.97, 0.1, 0.66, 4}, {0.7, 0.26, 0.8, 8}, {0.34, 0.4, 0.92, 8},
                    {0, 0.46, 1, 8}}
                : new double[][]{{0, 0, 0, 1}, {0.95, 0, 0.48, 1}, {1, 0.04, 0.54, 2}, {1, 0.13, 0.6, 2},
                    {0.98, 0.16, 0.66, 4}, {0.9, 0.3, 0.72, 8}, {0.72, 0.58, 0.8, 8}, {0.44, 0.92, 0.9, 8},
                    {0.16, 1.2, 0.97, 8}, {0, 1.28, 1, 8}};
        TriangleMesh m = new TriangleMesh();
        Random r = new Random(dish ? 5 : 11);
        for (double[] ring : rings) {
            boolean rock = ring[2] > 0.67 && ring[0] > 0;
            for (int i = 0; i < AROUND; i++) {
                double a = 2 * Math.PI * i / AROUND;
                double rough = rock ? 1 + 0.07 * Math.sin(5 * a + ring[1] * 6) + 0.05 * (r.nextDouble() - 0.5) : 1;
                m.getPoints().addAll((float) (size * ring[0] * rough * Math.cos(a)), (float) (size * ring[1]),
                        (float) (size * ring[0] * rough * Math.sin(a)));
            }
            for (int i = 0; i <= AROUND; i++) {
                m.getTexCoords().addAll((float) i / AROUND, (float) ring[2]);
            }
        }
        for (int k = 1; k < rings.length; k++) {
            for (int i = 0; i < AROUND; i++) {
                int j = (i + 1) % AROUND;
                int[] p = {(k - 1) * AROUND + i, k * AROUND + i, k * AROUND + j, (k - 1) * AROUND + j};
                int[] q = {(k - 1) * (AROUND + 1) + i, k * (AROUND + 1) + i, k * (AROUND + 1) + i + 1,
                    (k - 1) * (AROUND + 1) + i + 1};
                m.getFaces().addAll(p[0], q[0], p[1], q[1], p[2], q[2], p[0], q[0], p[2], q[2], p[3], q[3]);
                int part = (int) rings[k][3];
                m.getFaceSmoothingGroups().addAll(part, part);
            }
        }
        MeshView v = new MeshView(m);
        PhongMaterial skin = new PhongMaterial(Color.WHITE);
        skin.setDiffuseMap(surface(own, dish));
        skin.setSpecularColor(Color.gray(0.18));
        skin.setSpecularPower(24);
        v.setMaterial(skin);
        return v;
    }

    /** The picture around a stone: from the middle of its top (above) to its lowest point. */
    private static Image surface(Color own, boolean dish) {
        int w = 128;
        int h = 256;
        WritableImage image = new WritableImage(w, h);
        PixelWriter out = image.getPixelWriter();
        Random r = new Random(3);
        Color ivory = Color.web("#F2EADA");
        Color metal = Color.web("#C99A45");
        Color rock = Color.web("#B9B7B4");
        Color deep = Color.web("#5D6C86");
        Color cloth = own.interpolate(INK, 0.28);
        for (int y = 0; y < h; y++) {
            double v = (y + 0.5) / h;
            for (int x = 0; x < w; x++) {
                Color c;
                if (v > 0.665) {
                    c = rock.interpolate(deep, (v - 0.665) / 0.335);
                } else if (v > 0.6) {
                    c = metal;
                } else if (dish) {
                    c = v < 0.4 ? own.interpolate(cloth, v / 0.4) : v < 0.45 ? metal : ivory;
                } else {
                    c = v > 0.375 && v < 0.43 ? own : v > 0.36 && v < 0.445 ? metal : ivory;
                }
                double grain = 1 + (r.nextDouble() - 0.5) * (v > 0.665 ? 0.12 : 0.025);
                out.setColor(x, y, c.deriveColor(0, 1, Math.min(grain, 1.06), 1));
            }
        }
        return image;
    }

    /** The die of the game at the size of this stage. Its points are made smaller, not the node: that would dim it. */
    private static TriangleMesh die() {
        TriangleMesh m = new DieShape().mesh();
        float[] p = m.getPoints().toArray(null);
        for (int i = 0; i < p.length; i++) {
            p[i] *= (float) HALF;
        }
        m.getPoints().setAll(p);
        return m;
    }

    /** A flat square, two wide, that lies on a surface and can be seen through. */
    private static MeshView quad(PhongMaterial skin) {
        TriangleMesh m = new TriangleMesh();
        m.getPoints().addAll(-1, 0, -1, 1, 0, -1, 1, 0, 1, -1, 0, 1);
        m.getTexCoords().addAll(0, 0, 1, 0, 1, 1, 0, 1);
        m.getFaces().addAll(0, 0, 1, 1, 2, 2, 0, 0, 2, 2, 3, 3);
        MeshView v = new MeshView(m);
        v.setCullFace(javafx.scene.shape.CullFace.NONE);
        v.setMaterial(skin);
        return v;
    }

    private static Image spot;

    /** A round white spot that fades to nothing; its colour comes from the material. */
    private static Image softSpot() {
        if (spot == null) {
            int n = 96;
            WritableImage w = new WritableImage(n, n);
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    double d = Math.hypot(x + 0.5 - n / 2.0, y + 0.5 - n / 2.0) / (n / 2.0);
                    w.getPixelWriter().setColor(x, y, Color.color(1, 1, 1, 1 - during(d, 0.15, 0.98)));
                }
            }
            spot = w;
        }
        return spot;
    }
}
