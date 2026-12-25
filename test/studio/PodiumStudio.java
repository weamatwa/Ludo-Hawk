package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.SkyboundArt;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Pictures of the {@link SkyPodium} for looking at them: {@code PodiumStudio <folder> <job>...}, where a job is
 * {@code name:places:pairs:width:height:scale:night:language:flat:time,time,...}; a time after the entrance shows the
 * quiet life. The job {@code live} opens a window instead and measures the frames.
 */
public final class PodiumStudio extends Application {

    private static final PlayerColor[] ORDER = {PlayerColor.YELLOW, PlayerColor.GREEN, PlayerColor.RED,
            PlayerColor.BLUE};
    private static final String[] EN = {"Mohammed", "Alexandria Nour", "Sky Alexander W", "Christopher Wal"};
    private static final String[] HE = {"מוחמד", "אלכסנדרה נור", "נועה", "כריסטופר"};

    public static void main(String[] args) {
        launch(args);
    }

    private static ViewSettings settings(double scale, boolean night, String language) {
        return ViewSettings.defaults().withMode(night ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY).withUiScale(scale)
                .withSound(false).withReducedMotion(false).withSpeed(1).withLanguage(language);
    }

    private static List<SkyPodium.Place> places(int n, boolean pairs, boolean hebrew) {
        List<SkyPodium.Place> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(new SkyPodium.Place(pairs ? 1 + i / 2 : i + 1, ORDER[i], (hebrew ? HE : EN)[i]));
        }
        return out;
    }

    @Override
    public void start(Stage stage) throws Exception {
        List<String> jobs = getParameters().getRaw();
        ArtKit art = new SkyboundArt();
        SoundBank sound = new SoundBank();
        sound.setEnabled(false);
        if (jobs.get(1).startsWith("live")) {
            live(stage, art, sound, jobs.get(1).endsWith("night"));
            return;
        }
        List<Runnable> steps = new ArrayList<>();
        for (String job : jobs.subList(1, jobs.size())) {
            film(job.split(":"), jobs.get(0), art, sound, steps);
        }
        // one picture in each frame: a 3D scene shows what changed only after the frame
        new AnimationTimer() {
            private int i;

            @Override
            public void handle(long now) {
                if (i < steps.size()) {
                    steps.get(i++).run();
                } else {
                    stop();
                    Platform.exit();
                }
            }
        }.start();
    }

    private static void film(String[] j, String folder, ArtKit art, SoundBank sound, List<Runnable> steps) {
        double w = Double.parseDouble(j[3]);
        double h = Double.parseDouble(j[4]);
        ViewSettings s = settings(Double.parseDouble(j[5]), j[6].equals("night"), j[7]);
        boolean pairs = j[2].equals("pairs");
        SkyPodium[] p = new SkyPodium[1];
        Scene[] scene = new Scene[1];
        double[] t = {0};
        double[] cost = new double[4];
        steps.add(() -> {
            Words.use(j[7]);
            art.setMode(s.mode());
            art.setQuality(ArtKit.Quality.HIGH);
            long a = System.nanoTime();
            p[0] = new SkyPodium(art, () -> s, sound, places(Integer.parseInt(j[1]), pairs, j[7].equals("he")), pairs,
                    !j[8].equals("flat"));
            cost[0] = System.nanoTime() - a;
            scene[0] = new Scene(new Pane(p[0]), w, h);
            scene[0].getStylesheets().setAll(Styles.dataUri(Styles.css(art.palette(), s)));
            p[0].resizeRelocate(0, 0, w, h);
            art.skyLayers((int) w, (int) h); // the game has painted these long before
            art.eveningSky((int) w, (int) h, true);
            a = System.nanoTime();
            for (int i = 0; i < 13; i++) { // building, and the pictures its clock waits for
                p[0].tick(0, 0);
            }
            cost[1] = System.nanoTime() - a;
        });
        for (String at : j[9].split(",")) {
            steps.add(() -> {
                while (t[0] < Double.parseDouble(at) - 1e-6) {
                    long from = System.nanoTime();
                    p[0].tick(t[0], 0.025);
                    cost[2] += System.nanoTime() - from;
                    cost[3]++;
                    t[0] += 0.025;
                }
            });
            steps.add(() -> save(scene[0].snapshot(null), new File(folder, j[0] + "_" + at + ".png")));
        }
        steps.add(() -> {
            System.out.printf("%s: made %.0f ms, first picture %.0f ms, tick %.2f ms%n", j[0], cost[0] / 1e6,
                    cost[1] / 1e6, cost[2] / 1e6 / Math.max(1, cost[3]));
            p[0].end();
            p[0].end();
        });
    }

    private static void live(Stage stage, ArtKit art, SoundBank sound, boolean night) {
        ViewSettings s = settings(1, night, "en");
        art.setMode(s.mode());
        // what a game has made long before its end: the board's islands and the sky of this window
        for (PlayerColor c : ORDER) {
            for (int home = 0; home <= 4; home++) {
                art.island3D(c, 300, home, true);
            }
        }
        art.skyLayers(1900, 980);
        art.eveningSky(1900, 980, true);
        art.cloudPictures();
        for (String font : new String[]{"Segoe UI Semibold", "Georgia"}) {
            javafx.scene.control.Label l = Ui.label("Warm");
            l.setStyle("-fx-font-family: '" + font + "'; -fx-font-size: 15px;");
            new Scene(new Pane(l), 50, 50).snapshot(null);
        }
        long made = System.nanoTime();
        SkyPodium p = new SkyPodium(art, () -> s, sound, places(4, false, false), false);
        System.out.printf("made in %.0f ms%n", (System.nanoTime() - made) / 1e6);
        Pane root = new Pane(p);
        Scene scene = new Scene(root, 1900, 980);
        scene.getStylesheets().setAll(Styles.dataUri(Styles.css(art.palette(), s)));
        stage.setScene(scene);
        stage.show();
        p.resizeRelocate(0, 0, scene.getWidth(), scene.getHeight());
        for (int i = 0; i < 7; i++) {
            made = System.nanoTime();
            p.tick(0, 0);
            System.out.printf("building %d: %.0f ms%n", i, (System.nanoTime() - made) / 1e6);
        }
        long[] at = {0, 0, 0, 0, 0};
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (at[0] == 0) {
                    at[0] = now;
                    at[1] = now;
                }
                if (at[1] != now && now - at[1] > 40_000_000L) {
                    System.out.printf("  a frame of %.0f ms after %.1f s%n", (now - at[1]) / 1e6, (now - at[0]) / 1e9);
                }
                long from = System.nanoTime();
                p.tick((now - at[0]) / 1e9, (now - at[1]) / 1e9);
                at[1] = now;
                at[2] += System.nanoTime() - from;
                at[3]++;
                if (now - at[0] > 4e9) {
                    System.out.printf("%s: %.0f x %.0f, %.1f frames a second, tick %.2f ms%n", at[4] == 0 ? "entrance"
                                    : "after", scene.getWidth(), scene.getHeight(), at[3] / ((now - at[0]) / 1e9),
                            at[2] / 1e6 / at[3]);
                    at[0] = now;
                    at[2] = 0;
                    at[3] = 0;
                    if (++at[4] == 3) {
                        stop();
                        p.end();
                        Platform.exit();
                    }
                }
            }
        }.start();
    }

    private static void save(WritableImage image, File to) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        int[] pixels = new int[w * h];
        image.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        out.setRGB(0, 0, w, h, pixels, 0, w);
        try {
            javax.imageio.ImageIO.write(out, "png", to);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
