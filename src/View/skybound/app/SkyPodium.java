package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.HawkSculptor;
import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import View.skybound.art.rider.RiderFigure;
import View.skybound.art.rider.RiderPortraits;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.LightBase;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The end of the game as a place: every player's island rises from the clouds with its rider, the last place first and
 * the winner last, in a warm light, while the hawk flies once around. Then the picture lives on quietly behind the
 * card until the player leaves. The lower part, {@link #free()}, belongs to the card.
 * <p>
 * Like a {@link CutScene} it is not laid out by its parent: give it the whole window with {@code resizeRelocate}, also
 * when the window changes. Add it to the {@link FrameLoop}, and call {@link #end()} when the screen is left. With reduced motion it shows the finished picture and nothing moves.
 */
public final class SkyPodium extends Region implements FrameLoop.Part {

    /** @param rank 1 is the best; partners share a rank */
    public record Place(int rank, PlayerColor color, String name) { }

    /** Islands are built this large and made smaller by a transform: the light shines on them as on the board. */
    private static final double MODEL = 512;
    /** How far the view looks down on every deck, in degrees. */
    private static final double TILT = 15;
    /** A narrow view: the islands at the sides look like the one in the middle. */
    private static final double VIEW_ANGLE = 16;
    private static final double VEIL = 0.5;
    /** Pictures before the clock starts: one for each island, one for the hawk, and one to spare. */
    private static final int LOADING = 6;
    /** Too little to be seen, but enough to be drawn. */
    private static final double UNSEEN = 0.004;
    /** How far below the edge of the card's part the 3D picture goes, as a share of that part. */
    private static final double DEEPER = 0.62;
    private static final double MOST_POINTS = 1_300_000;
    private static final double HAWK = 0.27;
    /** The more pieces an island has at home the richer its garden: here it tells the place. */
    private static final int[] GARDEN = {4, 2, 1, 0};

    /** An island with its rider. */
    private static final class Stand {
        final Translate at = new Translate();
        final Rotate tilt = new Rotate(TILT, Rotate.X_AXIS);
        final Rotate turn = new Rotate(0, Rotate.Y_AXIS);
        final Scale size = new Scale();
        final Group node = new Group();
        ArtKit.Island3D island;
        RiderFigure rider;
        /** Instead of the 3D models on a computer without 3D graphics. */
        final Group flat = new Group();
        Mood shown;
    }

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final SoundBank sound;
    private final List<Place> places;
    private final boolean pairs;
    private final boolean solid;

    private final List<Stand> stands = new ArrayList<>();
    private final List<Region> names = new ArrayList<>();
    private final Group world = new Group();
    private final Scale worldSize = new Scale();
    private final Group bird = new Group();
    private HawkSculptor hawk;
    private final Translate birdAt = new Translate();
    private final Rotate heading = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate pitch = new Rotate(0, Rotate.Z_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private final Translate nestAt = new Translate();
    private final Rotate nestTilt = new Rotate(TILT, Rotate.X_AXIS);
    private final Scale nestSize = new Scale();
    private Color warmth = Color.BLACK;
    private final DirectionalLight warm = new DirectionalLight(Color.BLACK);
    private SubScene scene;
    private PodiumSky sky;
    private PodiumPlan plan;
    /** Everything the pictures depend on; a change builds them again. */
    private String look = "";
    private String shape = "";
    /** How many of the models are built: the places one by one, then what flies and shines over them. */
    private int building;

    private double time;
    private double life;
    /** The first pictures load the models onto the graphics card, one more in each; the clock waits for them. */
    private int settling = LOADING;
    private int frame;
    private boolean cheered;
    private boolean ended;

    /**
     * @param places 2 to 4, the best first
     * @param pairs two against two: the ranks are 1, 1, 2, 2, and partners stand together
     */
    public SkyPodium(ArtKit art, Supplier<ViewSettings> settings, SoundBank sound, List<Place> places,
                     boolean pairs) {
        this(art, settings, sound, places, pairs, Platform.isSupported(ConditionalFeature.SCENE3D));
    }

    SkyPodium(ArtKit art, Supplier<ViewSettings> settings, SoundBank sound, List<Place> places, boolean pairs,
              boolean solid) {
        if (places.size() < 2 || places.size() > 4) {
            throw new IllegalArgumentException("2 to 4 places, not " + places.size());
        }
        this.art = art;
        this.settings = settings;
        this.sound = sound;
        this.places = List.copyOf(places);
        this.pairs = pairs && places.size() == 4;
        this.solid = solid;
        setManaged(false);
        setMouseTransparent(true);
        // the picture is the same in every language: only the names are written from the right
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        world.getTransforms().add(worldSize);
        bird.getTransforms().addAll(birdAt, heading, pitch, bank, new Scale(HAWK, HAWK, HAWK));
        warm.setDirection(new Point3D(0.15, 1, 0.45));
        setOpacity(0);
    }

    // ---- building ------------------------------------------------------------------------------------------------

    /** Starts again with the look the game has now. */
    private void dress() {
        look = lookNow();
        shape = "";
        building = 0;
        undress();
    }

    private String lookNow() {
        ViewSettings s = settings.get();
        return s.mode() + "" + s.quality() + s.colorBlind() + s.uiScale() + s.highContrast() + art.theme();
    }

    /** Builds the next model. One in a frame: all at once they would stop the picture for half a second. */
    private void build() {
        int i = building++;
        if (i < places.size()) {
            stands.add(solid ? stand(i) : new Stand());
        } else if (stands.stream().anyMatch(d -> d.island == null)) {
            stands.replaceAll(d -> new Stand());
            for (int j = 0; j < places.size(); j++) {
                flat(stands.get(j), places.get(j).color(), garden(j));
            }
        } else {
            light();
        }
    }

    private int garden(int i) {
        return GARDEN[Math.min(3, places.get(i).rank() - 1)];
    }

    private Stand stand(int i) {
        PlayerColor c = places.get(i).color();
        Stand d = new Stand();
        // a size nobody else asks for: the art keeps one model for each size, and the board needs its own
        d.island = art.island3D(c, MODEL + 1 + places.get(i).rank() * 0.5, garden(i), true);
        if (d.island == null) {
            return d;
        }
        d.rider = new RiderFigure(Rider.of(c), art.palette().player(c));
        Group standing = new Group(d.rider.node());
        double k = PodiumPlan.RIDER * MODEL / RiderFigure.HEIGHT;
        standing.getTransforms().addAll(new Translate(0, -1, -0.03 * MODEL), new Scale(k, k, k));
        d.node.getTransforms().addAll(d.at, d.tilt, d.turn, d.size);
        d.node.getChildren().addAll(d.island.node(), shadow(), standing);
        return d;
    }

    private void light() {
        hawk = new HawkSculptor();
        // by day the gold on the winner's island is bright already
        warmth = Color.web(settings.get().mode() == ArtKit.Mode.NIGHT ? "#6E5026" : "#33261A");
        bird.getChildren().setAll(hawk.node());
        Group nest = new Group(bird);
        nest.getTransforms().setAll(nestAt, nestTilt, nestSize);
        List<Node> ground = stands.stream().<Node>map(d -> d.island.node()).toList();
        List<Node> actors = new ArrayList<>(List.of(nest));
        stands.forEach(d -> actors.add(d.rider.node()));
        for (LightBase l : art.islandLights(getWidth(), getHeight())) {
            l.getScope().addAll(ground);
            world.getChildren().add(l);
        }
        AmbientLight near = new AmbientLight(Color.web("#676A70"));
        DirectionalLight sun = new DirectionalLight(Color.web("#A0967F"));
        sun.setDirection(new Point3D(0.55, 0.8, 0.75));
        near.getScope().addAll(actors);
        sun.getScope().addAll(actors);
        for (int i = 0; i < places.size(); i++) {
            if (places.get(i).rank() == 1) {
                warm.getScope().addAll(stands.get(i).island.node(), stands.get(i).rider.node());
            }
        }
        world.getChildren().addAll(near, sun, warm);
        stands.forEach(d -> world.getChildren().add(d.node));
        world.getChildren().add(nest);
    }

    /** A soft shadow on the deck, so the bird stands on it. */
    private static MeshView shadow() {
        float r = (float) (0.17 * MODEL);
        float z = (float) (-0.02 * MODEL);
        TriangleMesh m = new TriangleMesh();
        m.getPoints().addAll(-r, -2, z - r * 0.8f, r, -2, z - r * 0.8f, r, -2, z + r * 0.8f, -r, -2, z + r * 0.8f);
        m.getTexCoords().addAll(0, 0, 1, 0, 1, 1, 0, 1);
        m.getFaces().addAll(0, 0, 1, 1, 2, 2, 0, 0, 2, 2, 3, 3);
        PhongMaterial dark = new PhongMaterial(Color.WHITE);
        dark.setDiffuseMap(PodiumSky.glow(Color.web("#0B1424")));
        MeshView v = new MeshView(m);
        v.setMaterial(dark);
        v.setCullFace(javafx.scene.shape.CullFace.NONE);
        return v;
    }

    /** The place without 3D: the painted island, a little flattened, and the rider's picture on it. */
    private void flat(Stand d, PlayerColor c, int homes) {
        Image picture = art.island(c, MODEL, homes, true);
        if (picture != null) {
            ImageView island = new ImageView(picture);
            island.setFitWidth(1);
            island.setFitHeight(0.72);
            island.relocate(-0.5, -0.33);
            d.flat.getChildren().add(island);
        }
        ImageView rider = new ImageView();
        rider.setFitWidth(PodiumPlan.RIDER);
        rider.setFitHeight(PodiumPlan.RIDER);
        rider.relocate(-PodiumPlan.RIDER / 2, -PodiumPlan.RIDER * 0.92);
        d.flat.getChildren().add(rider);
        d.flat.getTransforms().addAll(d.at, d.size);
    }

    /** Gives back the models and pictures. */
    private void undress() {
        if (scene != null) {
            scene.setRoot(new Group());
            scene.setCamera(null);
            scene = null;
        }
        for (Stand d : stands) {
            d.node.getChildren().clear();
            d.flat.getChildren().clear();
        }
        stands.clear();
        warm.getScope().clear();
        world.getChildren().clear();
        bird.getChildren().clear();
        hawk = null;
        if (sky != null) {
            sky.release();
            sky = null;
        }
        names.clear();
        getChildren().clear();
    }

    /** Lays everything out for this size of the window. */
    private void arrange(double w, double h) {
        ViewSettings s = settings.get();
        boolean low = s.quality() == ArtKit.Quality.LOW;
        plan = new PodiumPlan(places.size(), pairs, w, h, s.uiScale());
        Rectangle2D free = plan.free();
        if (sky != null) {
            sky.release();
        }
        sky = new PodiumSky(art, plan, w, h, s.mode() == ArtKit.Mode.NIGHT, low);
        getChildren().setAll(sky.back());
        if (hawk != null) {
            double deep = Math.min(h, free.getMinY() + DEEPER * free.getHeight());
            double detail = Math.min(low ? 0.7 : 1, Math.sqrt(MOST_POINTS / (w * deep)));
            if (scene != null) {
                scene.setRoot(new Group());
            }
            scene = new SubScene(world, w * detail, deep * detail, true,
                    low ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
            scene.setFill(Color.TRANSPARENT);
            PerspectiveCamera camera = new PerspectiveCamera(false); // z = 0 shows one unit as one pixel
            camera.setFieldOfView(VIEW_ANGLE);
            scene.setCamera(camera);
            scene.getTransforms().add(new Scale(1 / detail, 1 / detail));
            worldSize.setX(detail);
            worldSize.setY(detail);
            worldSize.setZ(detail);
            getChildren().add(scene);
            double eye = deep / 2 / Math.tan(Math.toRadians(VIEW_ANGLE / 2));
            for (int i = 0; i < stands.size(); i++) {
                PodiumPlan.Spot spot = plan.spots().get(i);
                Stand d = stands.get(i);
                // the same view of every deck, wherever it is in the picture
                d.tilt.setAngle(TILT + Math.toDegrees(Math.atan((deep / 2 - spot.deck()) / eye)));
                d.turn.setAngle(Math.toDegrees(Math.atan((spot.x() - w / 2) / eye)));
                scale(d.size, spot.size() / MODEL);
            }
            PodiumPlan.Spot first = plan.spots().get(0);
            nestAt.setX(plan.middle());
            nestAt.setY(first.deck());
            nestTilt.setAngle(stands.get(0).tilt.getAngle());
            scale(nestSize, first.size());
        } else {
            for (int i = 0; i < stands.size(); i++) {
                scale(stands.get(i).size, plan.spots().get(i).size());
                stands.get(i).shown = null;
                getChildren().add(stands.get(i).flat);
            }
        }
        getChildren().add(sky.front());
        setClip(new Rectangle(w, h));
        getChildren().forEach(n -> n.setManaged(false));
        names.clear();
    }

    private void write() {
        ViewSettings s = settings.get();
        for (int i = 0; i < places.size(); i++) {
            Region name = name(places.get(i), plan.spots().get(i), s);
            name.setManaged(false);
            names.add(name);
            getChildren().add(name);
        }
    }

    private static void scale(Scale s, double k) {
        s.setX(k);
        s.setY(k);
        s.setZ(k);
    }

    /** The sign, the place and the name on a small plate. The letters get smaller until a long name fits. */
    private Region name(Place p, PodiumPlan.Spot spot, ViewSettings s) {
        double k = plan.letters();
        boolean first = p.rank() == 1;
        ArtKit.Palette colors = art.palette();
        double sign = 27 * k;
        double most = spot.name().getWidth() - sign - 30 * k;
        Label rank = Ui.label(Ui.ordinal(p.rank()));
        rank.setStyle("-fx-font-family: 'Georgia'; -fx-font-size: %.1fpx; -fx-text-fill: %s;".formatted(15 * k,
                Styles.rgb(colors.text())));
        double size = (first ? 18.5 : 16.5) * k;
        Text probe = new Text(p.name());
        probe.setFont(colors.uiStrong(size));
        double wide = probe.getLayoutBounds().getWidth();
        if (wide > most) {
            size *= most / wide * 0.98;
        }
        Label name = Ui.plain(p.name());
        name.setStyle("-fx-font-family: 'Segoe UI Semibold'; -fx-font-size: %.2fpx; -fx-text-fill: %s;".formatted(size,
                Styles.rgb(colors.text())));
        name.setMinWidth(Region.USE_PREF_SIZE);
        VBox words = new VBox(-2 * k, rank, name);
        words.setAlignment(Pos.CENTER_LEFT);
        HBox plate = new HBox(8 * k, Ui.emblem(art, p.color(), sign), words);
        plate.setAlignment(Pos.CENTER);
        plate.setNodeOrientation(Words.rightToLeft() ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        plate.setStyle(("-fx-background-color: %s; -fx-background-radius: %.1f; -fx-border-radius: %.1f; "
                + "-fx-border-color: %s; -fx-border-width: %.1f; -fx-padding: 0 %.1f;").formatted(
                Styles.rgba(colors.glass(), s.highContrast() ? 1 : 0.84), 14 * k, 14 * k,
                Styles.rgba(colors.gold(), first ? 1 : 0.35), first ? 1.6 : 1.0, 11 * k));
        return plate;
    }

    // ---- time ----------------------------------------------------------------------------------------------------

    @Override
    public void tick(double now, double dt) {
        ViewSettings s = settings.get();
        if (s.reducedMotion()) {
            skip();
            return;
        }
        if (ended || !ready(false)) {
            return;
        }
        if (settling > 0) {
            load(LOADING - settling--);
            return;
        }
        if (isSettled()) {
            life += dt;
        } else {
            double before = time;
            // it stops exactly at the finished picture, which is the one a skip shows
            time = Math.min(plan.settled(), time + Math.min(dt, 0.05) * s.speed());
            hear(before, time);
        }
        show(false);
    }

    /**
     * Whether everything is built for the window and the settings as they are now.
     *
     * @param atOnce builds all that is missing, and not only the next part
     */
    private boolean ready(boolean atOnce) {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return false;
        }
        if (!look.equals(lookNow())) {
            dress();
        }
        while (building <= places.size()) {
            build();
            if (!atOnce && time == 0) {
                return false;
            }
        }
        String size = w + "x" + h + Words.language();
        if (!size.equals(shape)) {
            shape = size;
            arrange(w, h);
            if (!atOnce && time == 0) {
                return false;
            }
        }
        if (names.isEmpty()) {
            write();
            show(true);
        }
        return true;
    }

    private void hear(double before, double t) {
        for (int i = 0; i < places.size(); i++) {
            double at = plan.stands(i);
            if (before < at && t >= at) {
                if (places.get(i).rank() == 1) {
                    cheer();
                } else if (!pairs || i % 2 == 0) { // partners arrive together
                    sound.play(SoundBank.Cue.CHIME, 0.4);
                }
            }
        }
    }

    private void cheer() {
        if (!cheered) {
            cheered = true;
            sound.play(SoundBank.Cue.VICTORY);
            sound.play(SoundBank.Cue.TRIUMPH);
        }
    }

    /** Shows the finished picture now. The winner is cheered all the same, once. */
    public void skip() {
        if (ended || !ready(true) || isSettled()) {
            return;
        }
        time = plan.settled();
        settling = 0;
        cheer();
        show(true);
    }

    /** Whether everyone stands in place. */
    public boolean isSettled() {
        return plan != null && time >= plan.settled();
    }

    /** Whether nothing behind it can be seen any more, so the board need not be drawn. */
    public boolean isCovering() {
        return !ended && plan != null && time >= VEIL;
    }

    /** The part of the window at the bottom that stays free for the card; empty while it has no size. */
    public Rectangle2D free() {
        double w = getWidth();
        double h = getHeight();
        return w <= 0 || h <= 0 ? Rectangle2D.EMPTY
                : new PodiumPlan(places.size(), pairs, w, h, settings.get().uiScale()).free();
    }

    /** Frees the models and pictures. More calls do nothing. */
    public void end() {
        if (!ended) {
            ended = true;
            undress();
            setClip(null);
        }
    }

    /** Shows this moment. {@code all} also bends what is otherwise bent only in every other picture. */
    private void show(boolean all) {
        frame++;
        setOpacity(Ease.clamp(time / VEIL));
        double t = time;
        sky.show(t, life);
        double drift = PodiumSky.drift(life, 1);
        for (int i = 0; i < stands.size(); i++) {
            PodiumPlan.Spot spot = plan.spots().get(i);
            Stand d = stands.get(i);
            double bob = Math.sin(life * 0.9 + i * 1.7) * spot.size() * 0.010;
            double below = plan.free().getMinY() + DEEPER * plan.free().getHeight() + PodiumPlan.ABOVE * spot.size() - spot.deck();
            double risen = plan.risen(i, t);
            d.at.setX(spot.x() + drift * (0.7 + 0.3 * spot.size() / plan.spots().get(0).size()));
            d.at.setY(spot.deck() + bob + (1 - risen) * below);
            Region name = names.get(i);
            name.setOpacity(plan.named(i, t));
            name.setVisible(name.getOpacity() > 0);
            boolean seen = risen > 0;
            d.node.setVisible(seen);
            d.flat.setVisible(seen);
            if (seen && (all || !isSettled() || (frame + i) % 2 == 0)) {
                pose(d, i, t);
            }
        }
        if (hawk != null) {
            warm.setColor(Color.BLACK.interpolate(warmth, plan.warm(t)));
            fly(plan.hawk(t + life), plan.hawkSeen(t), all);
        }
        if (all) {
            placeNames();
        }
    }

    /** Draws the models at their places, unseen, so that later none of them stops the picture when it comes up. */
    private void load(int step) {
        setOpacity(UNSEEN);
        for (int i = 0; i < stands.size(); i++) {
            PodiumPlan.Spot spot = plan.spots().get(i);
            Stand d = stands.get(i);
            d.at.setX(spot.x());
            d.at.setY(spot.deck());
            d.node.setVisible(i <= step);
            d.flat.setVisible(i <= step);
            names.get(i).setVisible(i <= step);
            names.get(i).setOpacity(1);
        }
        if (hawk != null && step >= stands.size()) {
            fly(plan.hawk(plan.settled()), 1, true);
        }
    }

    private void pose(Stand d, int i, double t) {
        boolean first = places.get(i).rank() == 1;
        double k = first ? plan.proud(t) : plan.sigh(i, t);
        if (d.island != null) {
            d.island.animate(t + life);
            d.rider.pose(Mood.CALM, first ? Mood.PROUD : Mood.SAD, k, t + life + i * 1.3);
            return;
        }
        Mood mood = k < 0.3 ? Mood.CALM : first ? Mood.PROUD : Mood.SAD;
        if (mood != d.shown) {
            d.shown = mood;
            PlayerColor c = places.get(i).color();
            int size = (int) Math.ceil(PodiumPlan.RIDER * plan.spots().get(i).size() * 1.5);
            ((ImageView) d.flat.getChildren().get(d.flat.getChildren().size() - 1)).setImage(
                    RiderPortraits.of(Rider.of(c), art.palette().player(c), mood, size));
        }
    }

    private void fly(PodiumPlan.Flight f, double share, boolean all) {
        bird.setVisible(share > 0);
        if (share <= 0) {
            return;
        }
        birdAt.setX(f.at().getX());
        birdAt.setY(f.at().getY());
        birdAt.setZ(f.at().getZ());
        heading.setAngle(-Math.toDegrees(f.heading()));
        pitch.setAngle(-f.climb());
        bank.setAngle(35 * f.bank());
        if (all || frame % 2 == 0) { // every feather is bent anew: every other picture is enough
            // gliding, the wings are held still and cost nothing
            hawk.pose(new HawkSculptor.Pose(f.effort() < 0.01 ? 0.25 : f.beat(), f.effort() < 0.01 ? 0 : f.effort(), 0,
                    0, 0, 0.45, 0, 0, 0));
        }
    }

    /** The plates stand still on whole pixels, so the letters stay sharp while the islands float. */
    private void placeNames() {
        for (int i = 0; i < names.size(); i++) {
            Rectangle2D room = plan.spots().get(i).name();
            Region name = names.get(i);
            name.applyCss();
            double w = Math.ceil(Math.min(room.getWidth(), name.prefWidth(-1)));
            name.resizeRelocate(Math.round(room.getMinX() + (room.getWidth() - w) / 2), Math.round(room.getMinY()), w,
                    Math.floor(room.getHeight()));
        }
    }
}
