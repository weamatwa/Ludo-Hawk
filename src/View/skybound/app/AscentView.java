package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.HawkSculptor;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The opening: a live 3D flight up through the clouds, past the four islands, until the menu settles over the open
 * sky. It draws the world between the painted sky and the menu; what happens when is {@link AscentPath}'s. It has no
 * timer of its own: the screens' {@link FrameLoop} moves it, and the caller removes it when {@code onDone} runs.
 */
public final class AscentView extends Pane implements FrameLoop.Part {

    /** Frames shown before the clock starts, so loading the models onto the graphics card happens inside the mist. */
    private static final int SETTLE_FRAMES = 4;
    private static final double HAWK_BOX = 460;
    /** Where on its way across the hawk screams: just after it comes into the picture. */
    private static final double CRY_AT = 0.24;
    private static final double HAWK_SIZE = 175;
    private static final int DUST = 38;

    /** A cloud: which picture, where its middle is, and how wide it is. Only the first ones show in Low quality. */
    private record Cloud(int picture, double x, double y, double z, double width) { }

    private static final List<Cloud> CLOUDS = List.of(
            new Cloud(0, 0, 1000, 2300, 3400),
            new Cloud(1, -900, 760, 1900, 2000),
            new Cloud(2, 950, 700, 1750, 2000),
            new Cloud(1, 260, 640, 760, 900),
            new Cloud(2, -700, 60, 1450, 1000),
            new Cloud(0, 800, -140, 1800, 1100),
            // High quality only
            new Cloud(2, -330, 830, 520, 760),
            new Cloud(0, 420, 330, 620, 620),
            new Cloud(1, 40, -60, 1900, 760),
            new Cloud(2, 60, 420, 2600, 2400),
            new Cloud(1, 1200, 260, 2400, 1500),
            new Cloud(0, -1300, 180, 2500, 1600));
    private static final int LOW_CLOUDS = 6;

    private record Placed(ArtKit.Island3D model, Translate move, Rotate sway, double x, double y, double phase) { }

    private final ArtKit art;
    private final ViewSettings settings;
    private final SoundBank sound;
    private final Consumer<AscentPath.Frame> onFrame;
    private final Runnable onDone;
    private final AscentRun run = new AscentRun();
    private final Group world = new Group();
    private final SubScene scene;
    private final Translate eye = new Translate();
    private final Rotate look = new Rotate(0, Rotate.X_AXIS);
    private final Map<PlayerColor, Placed> islands = new EnumMap<>(PlayerColor.class);
    private final Canvas hawk = new Canvas(HAWK_BOX, HAWK_BOX);
    /** The real hawk, or null without 3D graphics: then it is painted. */
    private final HawkSculptor bird = Platform.isSupported(ConditionalFeature.SCENE3D) ? new HawkSculptor() : null;
    private final Group birdHolder = new Group();
    private final Translate birdAt = new Translate();
    private final Rotate heading = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate climb = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private int frames;
    private final Region glow = new Region();
    private final Region[] bars = {new Region(), new Region()};
    private final List<Circle> dust = new ArrayList<>();
    private final java.util.concurrent.CompletableFuture<float[]> music =
            java.util.concurrent.CompletableFuture.supplyAsync(OpeningMusic::make);
    private boolean musicPlayed;
    private final Region mist = new Region();
    private final Label hint = Ui.label("Press any key to skip", "caps");
    private int settling = SETTLE_FRAMES;
    private boolean windPlayed;
    private boolean cried;
    private boolean finished;

    /**
     * @param onFrame told every frame, so the sky and the menu move with the flight
     * @param onDone runs once, when the menu is complete
     */
    AscentView(ArtKit art, SoundBank sound, ViewSettings settings, Consumer<AscentPath.Frame> onFrame,
               Runnable onDone) {
        this.art = art;
        this.sound = sound;
        this.settings = settings;
        this.onFrame = onFrame;
        this.onDone = onDone;
        boolean low = settings.quality() == ArtKit.Quality.LOW;
        scene = new SubScene(world, 100, 100, true, low ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(AscentPath.VIEW_ANGLE);
        camera.setVerticalFieldOfView(true);
        camera.setNearClip(20);
        camera.setFarClip(6000);
        camera.getTransforms().addAll(eye, look);
        scene.setCamera(camera);
        build(low);
        boolean night = settings.mode() == ArtKit.Mode.NIGHT;
        mist.setStyle("-fx-background-color: linear-gradient(to bottom, "
                + (night ? "#22365A, #3A517A" : "#EAF1F7, #C9DAE8") + ");");
        hawk.setVisible(false);
        hint.setStyle("-fx-text-fill: #C9BE9F;"); // it stands on the dark bar
        glow.setStyle("-fx-background-color: radial-gradient(center 50% 42%, radius 75%, "
                + (night ? "rgba(214,190,140,0.34), rgba(120,130,190,0.14) 45%, transparent"
                : "rgba(255,206,120,0.48), rgba(255,222,160,0.22) 45%, transparent") + ");");
        for (Region b : bars) {
            b.setStyle("-fx-background-color: #0B1424;");
        }
        Color gold = night ? Color.web("#FFE3A6") : Color.web("#E2A93A");
        for (int i = 0; i < (low ? DUST / 3 : DUST); i++) {
            Circle c = new Circle(2.6 + 6.5 * part(i, 0.38), new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
                    CycleMethod.NO_CYCLE, new Stop(0, gold), new Stop(0.35, gold.deriveColor(0, 1, 1, 0.5)),
                    new Stop(1, Color.TRANSPARENT)));
            dust.add(c);
        }
        hint.setOpacity(0);
        setMouseTransparent(true);
        getChildren().addAll(scene, hawk, glow);
        getChildren().addAll(dust);
        getChildren().addAll(mist, bars[0], bars[1], hint);
        dust.forEach(c -> c.setManaged(false));
        apply();
    }

    /** Fills the world from the back to the front: see-through pictures only blend over what is already drawn. */
    private void build(boolean low) {
        record Part(double z, javafx.scene.Node node) { }
        List<Part> parts = new ArrayList<>();
        for (PlayerColor c : PlayerColor.values()) {
            ArtKit.Island3D model = art.island3D(c, AscentPath.ISLAND, 0, true);
            if (model == null) {
                continue;
            }
            Point3D at = AscentPath.berth(c, 16 / 9.0);
            Translate move = new Translate(at.getX(), at.getY(), at.getZ());
            Rotate sway = new Rotate(0, Rotate.Y_AXIS);
            Group holder = new Group(model.node());
            javafx.scene.Node spray = holder.lookup("#" + ArtKit.Island3D.SPRAY);
            if (spray != null) {
                spray.setDepthTest(javafx.scene.DepthTest.DISABLE); // or it cuts a hole into a cloud drawn after it
            }
            holder.getTransforms().addAll(move, sway);
            islands.put(c, new Placed(model, move, sway, at.getX(), at.getY(), c.ordinal() * 1.7));
            parts.add(new Part(at.getZ(), holder));
        }
        List<Image> pictures = art.cloudPictures();
        for (int i = 0; i < (pictures.isEmpty() ? 0 : low ? LOW_CLOUDS : CLOUDS.size()); i++) {
            Cloud c = CLOUDS.get(i);
            ImageView v = new ImageView(pictures.get(c.picture() % pictures.size()));
            v.setFitWidth(c.width());
            v.setPreserveRatio(true);
            v.setSmooth(true);
            v.setTranslateX(c.x() - c.width() / 2);
            v.setTranslateY(c.y() - c.width() / 4);
            v.setTranslateZ(c.z());
            parts.add(new Part(c.z(), v));
        }
        parts.sort(Comparator.comparingDouble(Part::z).reversed());
        world.getChildren().addAll(art.islandLights(AscentPath.ISLAND, AscentPath.ISLAND));
        parts.forEach(p -> world.getChildren().add(p.node()));
        if (bird != null) {
            birdHolder.getChildren().add(bird.node());
            // the camera's own place first: the hawk's way is measured from the camera
            birdHolder.getTransforms().addAll(eye, look, birdAt, heading, climb, bank,
                    new Scale(HAWK_SIZE, HAWK_SIZE, HAWK_SIZE));
            birdHolder.setVisible(false);
            world.getChildren().add(birdHolder);
        }
    }

    /** Any key or click: the menu comes at once. */
    public void skip() {
        run.skip();
        if (musicPlayed) {
            sound.fade(music.join(), 0.7);
        }
        musicPlayed = true; // not started any more
    }

    public double time() {
        return run.time();
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        scene.setWidth(Math.max(1, w));
        scene.setHeight(Math.max(1, h));
        mist.resizeRelocate(0, 0, w, h);
        hint.autosize();
        glow.resizeRelocate(0, 0, w, h);
        double bar = Math.ceil(h * 0.105);
        bars[0].resizeRelocate(0, 0, w, bar);
        bars[1].resizeRelocate(0, h - bar, w, bar);
        hint.relocate((w - hint.getWidth()) / 2, h - (bar + hint.getHeight()) / 2);
    }

    @Override
    public void tick(double now, double dt) {
        if (finished) {
            return;
        }
        if (settling > 0) {
            settling--;
        } else {
            run.tick(dt); // at its own pace: the game speed is for the game
        }
        apply();
        if (run.isDone()) {
            finished = true;
            onDone.run();
        }
    }

    private void apply() {
        AscentPath.Frame f = run.frame();
        double t = run.time();
        eye.setY(f.y());
        eye.setZ(f.z());
        look.setAngle(f.pitch());
        double aspect = getHeight() > 0 ? getWidth() / getHeight() : 16 / 9.0;
        for (Map.Entry<PlayerColor, Placed> e : islands.entrySet()) {
            Placed p = e.getValue();
            p.move().setX(AscentPath.berth(e.getKey(), aspect).getX());
            p.move().setY(p.y() + Math.sin(t * 0.9 + p.phase()) * 8);
            p.sway().setAngle(Math.sin(t * 0.35 + p.phase()) * 8);
            p.model().animate(t);
        }
        scene.setOpacity(f.world());
        scene.setVisible(f.world() > 0);
        mist.setOpacity(f.mist());
        mist.setVisible(f.mist() > 0);
        double bar = bars[0].getHeight() * (1 - f.bars());
        bars[0].setTranslateY(-bar);
        bars[1].setTranslateY(bar);
        hint.setTranslateY(bar);
        hint.setOpacity(Ease.clamp((t - 1.8) / 0.8) * f.bars());
        glow.setOpacity(f.glow());
        glow.setVisible(f.glow() > 0);
        drift(f, t);
        if (!musicPlayed && settling == 0 && music.isDone()) {
            musicPlayed = true;
            sound.play(music.join());
        }
        if (bird != null) {
            flyHawk(f, t);
        } else {
            paintHawk(f);
        }
        if (f.hawk() >= 0 && !windPlayed) {
            windPlayed = true;
            sound.play(SoundBank.Cue.WIND);
        }
        if (f.hawk() >= CRY_AT && !cried) {
            cried = true;
            sound.cry();
        }
        onFrame.accept(f);
    }

    /** A number from 0 to 1 that looks random, the same for the same {@code i} every time. */
    private static double part(int i, double step) {
        double v = Math.sin(i * 12.9898 + step * 78.233) * 43758.5453;
        return v - Math.floor(v);
    }

    /** Golden dust in the light. It sinks as the camera rises, the nearer grains faster. */
    private void drift(AscentPath.Frame f, double t) {
        double w = getWidth();
        double h = getHeight();
        double shown = (1 - f.mist()) * f.world();
        for (int i = 0; i < dust.size(); i++) {
            Circle c = dust.get(i);
            double near = 0.4 + 0.6 * part(i, 0.38);
            double y = part(i, 0.71) + near * ((1150 - f.y()) / 2600 + t * 0.012);
            double x = part(i, 0.13) + 0.02 * Math.sin(t * 0.5 + i) + t * 0.004 * near;
            c.setCenterX((x - Math.floor(x)) * (w + 40) - 20);
            c.setCenterY((y - Math.floor(y)) * (h + 40) - 20);
            c.setOpacity(shown * near * (0.55 + 0.45 * Math.sin(t * 1.3 + i * 2.1)));
        }
    }

    /** The hawk glides past the camera: a few strokes, then still wings, leaning into its curve. */
    private void flyHawk(AscentPath.Frame f, double t) {
        double k = f.hawk();
        birdHolder.setVisible(k >= 0);
        if (k < 0) {
            return;
        }
        Point3D p = AscentPath.hawk(k);
        Point3D way = AscentPath.hawk(Math.min(1, k + 0.01)).subtract(AscentPath.hawk(Math.max(0, k - 0.01)));
        birdAt.setX(p.getX());
        birdAt.setY(p.getY());
        birdAt.setZ(p.getZ());
        double up = Math.toDegrees(Math.atan2(-way.getY(), Math.hypot(way.getX(), way.getZ())));
        heading.setAngle(Math.toDegrees(Math.atan2(-way.getZ(), way.getX())));
        climb.setAngle(-up);
        bank.setAngle(26 * Math.sin(Math.PI * k));
        if (frames++ % 2 == 0) {
            double glide = Ease.clamp((k - 0.22) / 0.14) * (1 - Ease.clamp((k - 0.68) / 0.14));
            bird.pose(new HawkSculptor.Pose(t * 1.25 % 1, 0.9 - 0.8 * glide, 0, 0, 0, 0.35 + 0.3 * glide,
                    0.35 * Math.sin(Math.PI * k), 0, up));
        }
    }

    /** The hawk comes up from the lower right, sweeps across in front of the islands and leaves at the upper left. */
    private void paintHawk(AscentPath.Frame f) {
        double k = f.hawk();
        hawk.setVisible(k >= 0);
        if (k < 0) {
            return;
        }
        double w = getWidth();
        double h = getHeight();
        double[] at = crossing(k);
        double[] next = crossing(k + 0.01);
        double heading = Math.atan2((next[1] - at[1]) * h, (next[0] - at[0]) * w);
        double scale = Math.min(1.25, h / 768) * Ease.lerp(0.55, 1.05, k);
        double beat = k < 0.45 ? k * 2 * 2.1 % 1 : 0.25;
        var g = hawk.getGraphicsContext2D();
        g.clearRect(0, 0, HAWK_BOX, HAWK_BOX);
        art.paintHawkPose(g, new ArtKit.HawkPose(HAWK_BOX / 2, HAWK_BOX / 2, scale, heading, beat,
                -0.55 * Math.sin(Math.PI * k), 0, false, 0, 0, f.world()));
        hawk.relocate(at[0] * w - HAWK_BOX / 2, at[1] * h - HAWK_BOX / 2);
    }

    /** The hawk's place on its curve, as fractions of the window. */
    private static double[] crossing(double k) {
        double r = 1 - k;
        return new double[]{r * r * 1.2 + 2 * r * k * 0.62 + k * k * -0.25,
                r * r * 0.95 + 2 * r * k * 0.62 + k * k * 0.02};
    }
}
