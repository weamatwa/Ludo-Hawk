package studio;

import View.skybound.art.rider.Mood;
import View.skybound.art.rider.Rider;
import View.skybound.art.rider.RiderFigure;
import View.skybound.art.rider.RiderPortraits;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.Scene;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SnapshotParameters;
import javafx.scene.SubScene;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;
import javafx.stage.Stage;

/**
 * Pictures of the riders for a look by eye, as raw BGRA files. Arguments: a folder, then what to draw: moods, turned, night,
 * views, close, blend, faces, flat, time.
 */
public final class RidersStudio extends Application {

    private static final Color[] OWN = {Color.web("#08765E"), Color.web("#B6690D"), Color.web("#2558A5"),
        Color.web("#A43249")};

    public static void main(String[] a) {
        launch(a);
    }

    @Override
    public void start(Stage stage) throws Exception {
        List<String> a = getParameters().getRaw();
        File out = new File(a.get(0));
        for (Rider r : Rider.values()) {
            Color own = OWN[r.ordinal()];
            long t = System.nanoTime();
            RiderFigure f = new RiderFigure(r, own);
            System.out.printf("%s built in %.1f ms%n", r, (System.nanoTime() - t) / 1e6);
            for (String what : a.subList(1, a.size())) {
                draw(what, r, own, f, out);
            }
        }
        Platform.exit();
    }

    private static void draw(String what, Rider r, Color own, RiderFigure f, File out) throws Exception {
        String id = what + "_" + r.ordinal() + "_";
        switch (what) {
            case "moods", "turned" -> {
                for (Mood m : Mood.values()) {
                    f.pose(m, m, 1, 0);
                    save(shoot(f, what.equals("moods") ? 0 : 40, 330, 2.9, 1.08, false), out, id + m.ordinal());
                }
            }
            case "night" -> {
                // other colours of the player, by night: the palette may change them
                Color[] others = {own.brighter(), own.darker(), Color.web("#0072B2"), Color.web("#E69F00")};
                for (int i = 0; i < others.length; i++) {
                    f = new RiderFigure(r, others[i]);
                    save(shoot(f, 25, 330, 2.5, 1.05, false, true), out, id + i);
                }
            }
            case "views" -> {
                f.pose(Mood.CALM, Mood.CALM, 1, 0);
                double[] yaw = {35, 90, 180, 35, 90};
                for (int i = 0; i < 5; i++) {
                    save(shoot(f, yaw[i], 330, 2.9, 1.05, i > 2), out, id + i);
                }
            }
            case "close" -> {
                f.pose(Mood.CALM, Mood.CALM, 1, 0);
                save(shoot(f, 25, 700, 2.3, 1.02, false), out, id + 0);
            }
            case "blend" -> {
                Mood[][] m = {{Mood.CALM, Mood.STRIKE}, {Mood.CALM, Mood.PROUD}, {Mood.STRIKE, Mood.SAD}};
                for (int j = 0; j < m.length; j++) {
                    for (int i = 0; i < 6; i++) {
                        f.pose(m[j][0], m[j][1], i / 5.0, 0);
                        save(shoot(f, 15, 220, 2.9, 1.08, false), out, id + j + "_" + i);
                    }
                }
            }
            case "faces" -> {
                for (int s : new int[]{48, 96, 256}) {
                    for (Mood m : Mood.values()) {
                        long n = System.nanoTime();
                        Image i = RiderPortraits.of(r, own, m, s);
                        System.out.printf("  portrait %d %s: %.1f ms%n", s, m, (System.nanoTime() - n) / 1e6);
                        save(i, out, "faces" + s + "_" + r.ordinal() + "_" + m.ordinal());
                    }
                }
            }
            case "flat" -> {
                var paint = Class.forName("View.skybound.art.rider.FlatRider")
                        .getDeclaredMethod("paint", Rider.class, Color.class, Mood.class, int.class);
                paint.setAccessible(true);
                for (Mood m : Mood.values()) {
                    save((Image) paint.invoke(null, r, own, m, 200), out, id + m.ordinal());
                }
            }
            case "time" -> {
                long sum = 0;
                for (int i = 0; i < 1200; i++) {
                    long n = System.nanoTime();
                    f.pose(Mood.CALM, i % 200 < 100 ? Mood.PROUD : Mood.STRIKE, i % 100 / 99.0, i / 60.0);
                    sum += i < 400 ? 0 : System.nanoTime() - n;
                }
                System.out.printf("  pose %.3f ms%n", sum / 800 / 1e6);
            }
            default -> System.out.println("? " + what);
        }
    }

    private static Image shoot(RiderFigure f, double yaw, int px, double tall, double middle, boolean black) {
        return shoot(f, yaw, px, tall, middle, black, false);
    }

    private static Image shoot(RiderFigure f, double yaw, int px, double tall, double middle, boolean black,
                               boolean night) {
        Group turned = new Group(f.node());
        turned.getTransforms().add(new Rotate(-yaw, Rotate.Y_AXIS));
        Group world = new Group(turned);
        if (black) {
            world.getChildren().add(new AmbientLight(Color.BLACK));
        } else {
            world.getChildren().addAll(RiderFigure.lights(night));
        }
        PerspectiveCamera cam = new PerspectiveCamera(true);
        cam.setFieldOfView(24);
        cam.setNearClip(.1);
        cam.setFarClip(50);
        cam.getTransforms().addAll(new Translate(0, -middle, 0), new Rotate(-8, Rotate.X_AXIS),
                new Translate(0, 0, -tall / 2 / Math.tan(Math.toRadians(12))));
        SubScene s = new SubScene(world, px, px, true, SceneAntialiasing.BALANCED);
        s.setCamera(cam);
        s.setFill(black ? Color.WHITE : Color.web(night ? "#14203A" : "#C9D8E6"));
        new Scene(new Group(s));
        Image i = s.snapshot(new SnapshotParameters(), null);
        turned.getChildren().clear();
        return i;
    }

    private static void save(Image i, File dir, String name) throws Exception {
        int w = (int) i.getWidth();
        int h = (int) i.getHeight();
        byte[] pixels = new byte[w * h * 4];
        i.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getByteBgraInstance(), pixels, 0, w * 4);
        Files.write(new File(dir, name + "_" + w + "x" + h + ".bgra").toPath(), pixels);
    }
}
