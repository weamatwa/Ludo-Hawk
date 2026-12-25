package View.skybound.art.rider;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.Scene;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SnapshotParameters;
import javafx.scene.SubScene;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/**
 * Pictures of the riders' heads and shoulders with a see-through background, made once and kept. Only on the
 * JavaFX thread. A new picture costs a frame or two, so announce the ones a screen will need with {@link #request}
 * and call {@link #warm} while nothing moves, until it says false. Without 3D the birds are drawn flat.
 */
public final class RiderPortraits {

    /** How many pictures and figures are kept; the ones not used for the longest time go first. */
    static final int KEPT = 96;
    private static final int FIGURES = 4;
    private static final int WAITING = 64;
    private static final int LARGEST = 1024;

    private record Key(Rider rider, int rgb, Mood mood, int size) { }

    private static final Map<Key, Image> MADE = kept(KEPT);
    private static final Map<String, RiderFigure> BIRDS = kept(FIGURES);
    private static final Set<Key> WANTED = new LinkedHashSet<>();

    private RiderPortraits() {
    }

    private static <K, T> Map<K, T> kept(int most) {
        return new LinkedHashMap<>(16, .75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, T> eldest) {
                return size() > most;
            }
        };
    }

    /** A square picture, {@code size} pixels wide; the bird looks a little to its left (the viewer's right). */
    public static Image of(Rider rider, Color own, Mood mood, int size) {
        Key key = key(rider, own, mood, size);
        Image made = MADE.get(key);
        if (made == null) {
            made = make(key);
            WANTED.remove(key);
        }
        // nothing could be drawn: not kept, so that the next call can try again
        return made == null ? new WritableImage(key.size, key.size) : made;
    }

    /** Says that this picture will be needed soon, so that {@link #warm} makes it. Costs nothing by itself. */
    public static void request(Rider rider, Color own, Mood mood, int size) {
        Key key = key(rider, own, mood, size);
        if (!MADE.containsKey(key) && WANTED.size() < WAITING) {
            WANTED.add(key);
        }
    }

    /** Makes one picture that will be needed and is missing; false when nothing is left. */
    public static boolean warm() {
        Iterator<Key> next = WANTED.iterator();
        if (!next.hasNext()) {
            return false;
        }
        Key key = next.next();
        next.remove();
        if (!MADE.containsKey(key)) {
            make(key);
        }
        return true;
    }

    static int kept() {
        return MADE.size();
    }

    private static Key key(Rider rider, Color own, Mood mood, int size) {
        return new Key(rider == null ? Rider.PEACOCK : rider, Plumage.pack(own == null ? Color.GRAY : own),
                mood == null ? Mood.CALM : mood, Math.max(1, Math.min(LARGEST, size)));
    }

    /** Makes and keeps a picture; null if even the drawn bird fails. */
    private static Image make(Key key) {
        Image made;
        try {
            made = Platform.isSupported(ConditionalFeature.SCENE3D) ? shoot(key) : flat(key);
        } catch (RuntimeException e) {
            // a picture is only decoration: a drawn bird, or none, is better than a broken game
            made = flat(key);
        }
        if (made != null) {
            MADE.put(key, made);
        }
        return made;
    }

    private static Image flat(Key key) {
        try {
            return FlatRider.paint(key.rider, Plumage.color(key.rgb), key.mood, key.size);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---- taking the picture --------------------------------------------------------------------------------------

    /** What the picture shows round the middle of the head: right, up and how tall it is, in the figure's units. */
    private static double[] frame(Rider rider) {
        return switch (rider) {
            case PEACOCK -> new double[]{.04, -.07, 1.22};
            case HOOPOE -> new double[]{.13, .13, 1.34};
            case KINGFISHER -> new double[]{.25, .04, 1.36};
            case CARDINAL -> new double[]{.03, .15, 1.28};
        };
    }

    private static Image shoot(Key key) {
        RiderFigure bird = BIRDS.computeIfAbsent(key.rider + " " + key.rgb,
                k -> new RiderFigure(key.rider, Plumage.color(key.rgb)));
        bird.pose(key.mood, key.mood, 1, 0);
        double[] frame = frame(key.rider);
        Rotate turn = new Rotate(-25, Rotate.Y_AXIS);
        Point3D head = turn.transform(bird.head());
        Group turned = new Group(bird.node());
        turned.getTransforms().add(turn);
        Group world = new Group(turned);
        world.getChildren().addAll(RiderFigure.lights(false));
        PerspectiveCamera camera = new PerspectiveCamera(true);
        double angle = 18;
        camera.setFieldOfView(angle);
        camera.setNearClip(.1);
        camera.setFarClip(30);
        // the head moves with the mood; the picture follows most of the way, so that a sad head still hangs low
        double rest = -(key.rider == Rider.PEACOCK ? 1.60 : key.rider == Rider.KINGFISHER ? 1.38 : 1.33);
        camera.getTransforms().addAll(new Translate(.75 * head.getX() + frame[0],
                V.mix(rest, head.getY(), .7) - frame[1], head.getZ() * .5), new Rotate(-5, Rotate.X_AXIS),
                new Translate(0, 0, -frame[2] / 2 / Math.tan(Math.toRadians(angle / 2))));
        // small pictures are taken much larger, or their fine feathers would flicker into dots
        int times = Math.max(2, (int) Math.ceil(192.0 / key.size));
        int px = key.size * times;
        SubScene scene = new SubScene(world, px, px, true, SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        scene.setCamera(camera);
        new Scene(new Group(scene), Color.TRANSPARENT);
        SnapshotParameters see = new SnapshotParameters();
        see.setFill(Color.TRANSPARENT);
        try {
            return smaller(scene.snapshot(see, null), key.size, times);
        } finally {
            turned.getChildren().clear();
        }
    }

    /** Every point is the average of the points it covers. */
    private static Image smaller(Image big, int size, int times) {
        int w = size * times;
        int[] from = new int[w * w];
        big.getPixelReader().getPixels(0, 0, w, w, PixelFormat.getIntArgbPreInstance(), from, 0, w);
        int[] to = new int[size * size];
        int n = times * times;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int a = 0;
                int r = 0;
                int g = 0;
                int b = 0;
                for (int j = 0; j < times; j++) {
                    for (int i = 0; i < times; i++) {
                        int p = from[(y * times + j) * w + x * times + i];
                        a += p >>> 24;
                        r += p >> 16 & 255;
                        g += p >> 8 & 255;
                        b += p & 255;
                    }
                }
                to[y * size + x] = (a + n / 2) / n << 24 | (r + n / 2) / n << 16 | (g + n / 2) / n << 8 | (b + n / 2) / n;
            }
        }
        WritableImage out = new WritableImage(size, size);
        out.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbPreInstance(), to, 0, size);
        return out;
    }
}
