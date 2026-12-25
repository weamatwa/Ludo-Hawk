package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

import java.util.function.Supplier;

/**
 * The moment before the hawk dives: a slanted band opens over the board, the attacker's rider strikes, the two colours
 * meet, and the other rider is startled. It is short on purpose, because captures are frequent; {@code brief} leaves
 * out the second rider. {@link StrikeTiming} says when, {@link StrikeLayout} says where.
 */
public final class StrikeCutIn extends CutScene {

    /** One of the two players: colour and the name on the screen. */
    public record Side(PlayerColor color, String name) { }

    private static final Color NAVY = Color.web("#0B1424");
    private static final Color GOLD = Color.web("#F0CF8C");
    private static final Color IVORY = Color.web("#FFF6E2");

    /** Degrees from top to bottom. Narrow, because the band is long and a wide view would stretch the figures. */
    private static final double ANGLE = 13;

    /** The large signs are painted once at this size and only scaled. */
    private static final double SIGN = 256;

    private final StrikeTiming timing;
    private final SoundBank sound;
    private final boolean plain;
    private StrikeLayout at = new StrikeLayout(0, 0, 1);
    private boolean struck;

    private final Rectangle veil = new Rectangle();
    private final Group band = new Group();
    private final Rectangle opening = new Rectangle();
    private final Translate middle = new Translate();
    private final Rectangle ground = new Rectangle();
    private final Rectangle glow = new Rectangle();
    private final StrikeWind wind = new StrikeWind();
    private final Group other = new Group();
    private final Polygon field = new Polygon();
    private final Polygon[] rays = {new Polygon(), new Polygon(), new Polygon()};
    private final Polygon halo = new Polygon();
    private final Polygon edge = new Polygon();
    private final Polygon spark = new Polygon();
    /** The players' signs, large and faint: the empty side of each colour still says whose it is. */
    private final Canvas mark = new Canvas(SIGN, SIGN);
    private final Canvas otherMark = new Canvas(SIGN, SIGN);
    private final Rectangle shade = new Rectangle();
    private final Rectangle flash = new Rectangle();
    private final Rectangle[] rims = {new Rectangle(), new Rectangle()};
    private final StrikeFeathers feathers;

    private final StrikeWords speech;
    private final StrikeWords answer;

    private final SubScene scene;
    /** What shows the riders: the 3D picture, or their flat pictures. */
    private final Node birds;
    private final StrikeBird attacker;
    private final StrikeBird victim;

    /**
     * @param line what the attacker says, see {@link StrikeLines}
     * @param brief only the attacker and the hit, for captures after the first few
     * @param done called once at the end, or when it is skipped
     */
    public StrikeCutIn(ArtKit art, Supplier<ViewSettings> settings, SoundBank sound, Side by, Side taken, String line,
                       boolean brief, Runnable done) {
        super(art, settings, StrikeTiming.of(brief).seconds(), done);
        this.timing = StrikeTiming.of(brief);
        this.sound = sound;
        this.plain = settings.get().highContrast();
        // the attacker comes from the left in every language; only the words turn
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);

        Color own = art.palette().player(by.color());
        Color theirs = art.palette().player(taken.color());
        paint(own, theirs);
        feathers = new StrikeFeathers(theirs, settings.get().quality() == ArtKit.Quality.LOW ? 12 : 22,
                by.color().ordinal() * 7L + taken.color().ordinal() + 3);

        boolean solid = Platform.isSupported(ConditionalFeature.SCENE3D);
        attacker = new StrikeBird(Rider.of(by.color()), own, solid, Mood.CALM, Mood.STRIKE);
        victim = brief ? null : new StrikeBird(Rider.of(taken.color()), theirs, solid, Mood.CALM, Mood.SHOCK,
                Mood.SAD);
        Group both = victim == null ? new Group(attacker) : new Group(victim, attacker);
        scene = solid ? stage(both, settings.get()) : null;
        birds = solid ? scene : both;

        speech = new StrikeWords(art, by, line);
        answer = new StrikeWords(art, taken, null);
        art.paintEmblem(mark.getGraphicsContext2D(), by.color(), SIGN / 2, SIGN / 2, SIGN / 2 - 2);
        art.paintEmblem(otherMark.getGraphicsContext2D(), taken.color(), SIGN / 2, SIGN / 2, SIGN / 2 - 2);
        otherMark.setVisible(brief);
        other.getChildren().add(field);
        other.getChildren().addAll(rays);
        other.getChildren().addAll(otherMark, halo, edge);
        Group inside = new Group(ground, mark, glow, wind, other, birds, shade, flash);
        inside.setClip(opening);
        band.getChildren().addAll(inside, rims[0], rims[1], spark, feathers, speech, answer);
        band.getTransforms().addAll(middle, new Rotate(StrikeLayout.TILT));
        getChildren().addAll(veil, band);
        getChildren().forEach(n -> n.setManaged(false));
    }

    /**
     * Prepares what all these scenes share. The first scene of a game would otherwise open a moment late; call it on
     * the JavaFX thread when nothing moves, for example while a game is being set up.
     */
    public static void warm() {
        new StrikeWind();
        new StrikeFeathers(IVORY, 1, 0);
    }

    /** Colours that stay the same during the whole scene. */
    private void paint(Color own, Color theirs) {
        double deep = plain ? 0.62 : 0.0;
        Color mine = own.interpolate(NAVY, deep);
        Color his = theirs.interpolate(NAVY, deep);
        veil.setFill(NAVY);
        ground.setFill(across(new Stop(0, mine.interpolate(NAVY, 0.92)), new Stop(0.30, mine.interpolate(NAVY, 0.66)),
                new Stop(0.62, mine.interpolate(NAVY, 0.22)), new Stop(1, mine.interpolate(NAVY, 0.45))));
        glow.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, fade(own.interpolate(IVORY, 0.55), plain ? 0.15 : 0.55)),
                new Stop(0.45, fade(own.interpolate(IVORY, 0.35), plain ? 0.08 : 0.25)),
                new Stop(1, fade(own, 0))));
        field.setFill(across(new Stop(0, his.interpolate(IVORY, 0.10)), new Stop(0.35, his.interpolate(NAVY, 0.45)),
                new Stop(1, his.interpolate(NAVY, 0.88))));
        for (int i = 0; i < rays.length; i++) {
            rays[i].setFill(Color.color(1, 0.97, 0.88, plain ? 0.03 : 0.07));
        }
        halo.setFill(across(new Stop(0, fade(GOLD, 0)), new Stop(0.5, fade(GOLD, 0.35)), new Stop(1, fade(GOLD, 0))));
        spark.setFill(IVORY);
        mark.setOpacity(plain ? 0.10 : 0.20);
        otherMark.setOpacity(plain ? 0.15 : 0.30);
        edge.setFill(IVORY.interpolate(GOLD, 0.45));
        shade.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, fade(NAVY, 0.30)),
                new Stop(0.16, fade(NAVY, 0)), new Stop(0.40, fade(NAVY, 0)),
                new Stop(0.66, fade(NAVY, plain ? 0.82 : 0.70)), new Stop(1, fade(NAVY, 0.88))));
        flash.setFill(across(new Stop(0, fade(GOLD, 0)), new Stop(0.36, fade(GOLD, 0.45)), new Stop(0.5, IVORY),
                new Stop(0.64, fade(GOLD, 0.45)), new Stop(1, fade(GOLD, 0))));
        for (Rectangle r : rims) {
            r.setFill(across(new Stop(0, fade(GOLD, 0)), new Stop(0.12, GOLD), new Stop(0.5, IVORY),
                    new Stop(0.88, GOLD), new Stop(1, fade(GOLD, 0))));
        }
    }

    private static LinearGradient across(Stop... stops) {
        return new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE, stops);
    }

    private static Color fade(Color c, double alpha) {
        return Color.color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    /** The figures in one 3D picture, with a warm light from where the colours meet and a cool one from behind. */
    private static SubScene stage(Group birds, ViewSettings s) {
        DirectionalLight key = new DirectionalLight(Color.web("#EFE0C2"));
        key.setDirection(new Point3D(-0.25, 0.45, 1));
        DirectionalLight rim = new DirectionalLight(Color.web("#7F93B5"));
        rim.setDirection(new Point3D(0.5, 0.55, -0.7));
        Group world = new Group(birds, new AmbientLight(Color.web("#74747E")), key, rim);
        SubScene out = new SubScene(world, 1, 1, true,
                s.quality() == ArtKit.Quality.HIGH ? SceneAntialiasing.BALANCED : SceneAntialiasing.DISABLED);
        out.setFill(Color.TRANSPARENT);
        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setVerticalFieldOfView(true);
        camera.setFieldOfView(ANGLE);
        double far = StrikeBird.VIEW / 2 / Math.tan(Math.toRadians(ANGLE / 2));
        camera.setNearClip(far * 0.3);
        camera.setFarClip(far * 3);
        camera.setTranslateZ(-far);
        out.setCamera(camera);
        return out;
    }

    /** Puts everything in its place for the size the scene has now. */
    private void arrange() {
        double k = settings.get().uiScale();
        if (at.width() == getWidth() && at.height() == getHeight() && at.scale() == k) {
            return;
        }
        at = new StrikeLayout(getWidth(), getHeight(), k);
        double w = at.width();
        double tall = at.tall();
        double length = at.length();
        veil.setWidth(w);
        veil.setHeight(at.height());
        for (Rectangle r : new Rectangle[]{ground, shade, opening}) {
            place(r, -length / 2, -tall / 2, length, tall);
        }
        place(glow, at.attacker() - tall * 1.5, -tall * 1.15, tall * 3, tall * 2.1);
        place(flash, at.cut(0) - w * 0.42, -tall / 2, w * 0.84, tall);
        slanted(field, 0, length / 2 + tall - at.cut(0));
        slanted(rays[0], tall * 0.55, tall * 0.34);
        slanted(rays[1], tall * 1.05, tall * 0.10);
        slanted(rays[2], tall * 1.35, tall * 0.62);
        slanted(halo, -tall * 0.05, tall * 0.10);
        double thin = Math.max(2, tall * 0.011);
        slanted(edge, -thin / 2, thin);
        double reach = tall * 0.86;
        double thick = Math.max(3, tall * 0.02);
        spark.getPoints().setAll(at.cut(-reach), -reach, at.cut(0) + thick, 0.0, at.cut(reach), reach,
                at.cut(0) - thick, 0.0);
        large(mark, w * 0.27, tall * 1.25);
        large(otherMark, w * 0.33, tall * 0.80);
        for (Rectangle r : rims) {
            r.setHeight(Math.max(2, at.height() * 0.0032));
        }
        if (scene != null) {
            scene.setWidth(length);
            scene.setHeight(tall);
            scene.setLayoutX(-length / 2);
            scene.setLayoutY(-tall / 2);
        }
        speech.arrange(at.speech(), tall, k);
        answer.arrange(at.answer(), tall, k);
    }

    private static void large(Canvas sign, double x, double size) {
        sign.setScaleX(size / SIGN);
        sign.setScaleY(size / SIGN);
        sign.setLayoutX(x - SIGN / 2);
        sign.setLayoutY(-SIGN / 2);
    }

    private static void place(Rectangle r, double x, double y, double w, double h) {
        r.setX(x);
        r.setY(y);
        r.setWidth(w);
        r.setHeight(h);
    }

    /** A stripe parallel to the cut, {@code from} to its right. */
    private void slanted(Polygon p, double from, double wide) {
        double top = -at.tall() / 2 - 2;
        double bottom = at.tall() / 2 + 2;
        p.getPoints().setAll(at.cut(top) + from, top, at.cut(top) + from + wide, top,
                at.cut(bottom) + from + wide, bottom, at.cut(bottom) + from, bottom);
    }

    @Override
    protected void show(double t) {
        arrange();
        double w = at.width();
        double tall = at.tall();
        double open = timing.band(t);
        double line = timing.line(t);
        double shake = timing.shake(t) * tall * 0.022;
        middle.setX(w / 2 + shake * 0.5);
        middle.setY(at.height() / 2 + shake);
        veil.setOpacity((plain ? 0.5 : 0.30) * open);

        double high = tall * open;
        // the faces are the last thing to be seen when it closes
        birds.setTranslateY((1 - open) * tall * 0.10);
        opening.setY(-high / 2);
        opening.setHeight(high);
        double length = at.length();
        // drawn from the left, and gone to the right
        double from = t < timing.hit() ? 0 : 1 - line;
        for (int i = 0; i < rims.length; i++) {
            rims[i].setX(-length / 2 + from * length);
            rims[i].setWidth(length * line);
            rims[i].setY((i == 0 ? -high / 2 : high / 2) - rims[i].getHeight() / 2);
        }

        wind.show(-length / 2, -tall / 2, length, tall, 0.15 + t * 1.25);
        double meet = timing.meet(t);
        other.setVisible(meet > 0);
        other.setTranslateX((1 - meet) * (length / 2 + tall * 0.6 - at.cut(0)));

        double since = timing.since(t);
        double lunge = timing.lunge(t);
        double drift = Math.max(0, since) * 0.05;
        double enter = 1 - timing.enter(t);
        attacker.show(at.attacker() - enter * w * 0.35 + (lunge * 0.22 + drift) * tall, tall,
                1 + 0.07 * lunge + drift * 0.6, -34 + 8 * lunge, 7 * lunge);
        attacker.feel(timing.strike(t), t);
        if (victim != null) {
            double shock = timing.shock(t);
            double sad = timing.sad(t);
            victim.setVisible(meet > 0);
            victim.show(at.victim() + other.getTranslateX() + (shock * 0.14 - sad * 0.05) * tall, tall,
                    0.93 - 0.03 * sad, 30 - 10 * shock + 12 * sad, 7 * shock * (1 - sad));
            if (meet > 0) {
                victim.feel(shock + sad, t);
            }
        }
        double burst = timing.spark(t);
        spark.setOpacity(plain ? 0 : 0.75 * burst);
        halo.setOpacity(0.5 + 0.5 * burst);
        halo.setScaleX(1 + 3 * burst);
        mark.setTranslateX(-t * tall * 0.12);
        glow.setOpacity(0.65 + 0.35 * Math.max(0, lunge));
        flash.setOpacity(timing.flash(t, plain));
        speech.setOpacity(timing.words(t));
        answer.setOpacity(Math.min(timing.words(t), Ease.clamp(since / 0.1)));
        feathers.show(at, since, 1 - Ease.clamp((t - timing.close()) / 0.18));
    }

    @Override
    protected void hear(double before, double t) {
        if (before == 0 && t > 0) {
            sound.play(SoundBank.Cue.WIND, 0.45);
        }
        if (!struck && timing.sounds(t, SoundBank.LATENCY * settings.get().speed())) {
            struck = true;
            sound.play(SoundBank.Cue.IMPACT);
        }
    }

    @Override
    protected void release() {
        getChildren().clear();
        if (scene != null) {
            scene.setRoot(new Group());
        }
    }
}
