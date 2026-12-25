package studio;

import Model.PlayerColor;
import View.skybound.app.SoundBank;
import View.skybound.app.StrikeCutIn;
import View.skybound.app.StrikeLines;
import View.skybound.app.Styles;
import View.skybound.app.ViewSettings;
import View.skybound.app.Words;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import View.skybound.art.SkyboundArt;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Pictures of chosen moments of the strike cut-in: StrikeStudio &lt;folder&gt; [row names]. Also prints how long it takes. */
public final class StrikeStudio extends Application {

    private record Row(String name, int width, int height, double scale, boolean night, String language, boolean brief,
                       boolean contrast, PlayerColor by, PlayerColor taken, String one, String two, String line) { }

    private static final double[] FULL = {0.08, 0.2, 0.45, 0.66, 0.76, 0.86, 1.05, 1.3, 1.5, 1.6};
    private static final double[] BRIEF = {0.06, 0.12, 0.2, 0.3, 0.38, 0.42, 0.5, 0.62, 0.74, 0.8};

    private static final List<Row> ROWS = List.of(
            new Row("1green", 1280, 800, 1, false, "en", false, false, PlayerColor.GREEN, PlayerColor.RED,
                    "Maya", "Daniel", StrikeLines.of(PlayerColor.GREEN, 0, 1)),
            new Row("2yellow", 1024, 640, 1.4, true, "en", false, false, PlayerColor.YELLOW, PlayerColor.BLUE,
                    "Alexandria Wood", "Maximilian Roth", StrikeLines.of(PlayerColor.YELLOW, 1, 1)),
            new Row("3blue", 1920, 1080, 1, false, "en", false, false, PlayerColor.BLUE, PlayerColor.YELLOW,
                    "Noor", "Alexandria Wood", StrikeLines.of(PlayerColor.BLUE, 5, 1)),
            new Row("4red", 1280, 800, 1.2, true, "en", false, false, PlayerColor.RED, PlayerColor.GREEN,
                    "Omar", "Maya", StrikeLines.of(PlayerColor.RED, 2, 1)),
            new Row("5hebrew", 1280, 800, 1.2, false, "he", false, false, PlayerColor.BLUE, PlayerColor.RED,
                    "מוחמד", "דניאל", "הכול הלך בדיוק לפי התוכנית."),
            new Row("6brief", 1280, 800, 1, true, "en", true, false, PlayerColor.GREEN, PlayerColor.YELLOW,
                    "Maya", "Noor", StrikeLines.of(PlayerColor.GREEN, 3, 1)),
            new Row("7contrast", 1024, 640, 1.4, false, "ar", false, true, PlayerColor.RED, PlayerColor.BLUE,
                    "محمد", "نور", "أطير مباشرة عبر النار."));

    @Override
    public void start(Stage stage) throws Exception {
        List<String> args = getParameters().getRaw();
        StrikeCutIn.warm();
        for (Row r : ROWS) {
            if (args.size() == 1 || args.contains(r.name())) {
                shoot(stage, r, new File(args.get(0)));
            }
        }
        stage.close();
        Platform.exit();
    }

    private static void shoot(Stage stage, Row r, File folder) throws Exception {
        Words.use(r.language());
        SkyboundArt art = new SkyboundArt();
        ArtKit.Mode mode = r.night() ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY;
        art.setMode(mode);
        ViewSettings s = new ViewSettings(mode, ArtKit.Quality.HIGH, false, false, r.contrast(), 1, r.scale(), false,
                false, true, false);
        SoundBank quiet = new SoundBank();
        quiet.setEnabled(false);
        Pane root = new Pane(board(art, r));
        root.getStyleClass().add("root");
        Scene scene = new Scene(root, r.width(), r.height());
        scene.getStylesheets().add(Styles.dataUri(Styles.css(art.palette(), s)));
        stage.setScene(scene);
        stage.show();
        int[] over = {0};
        long begin = System.nanoTime();
        StrikeCutIn cut = new StrikeCutIn(art, () -> s, quiet, new StrikeCutIn.Side(r.by(), r.one()),
                new StrikeCutIn.Side(r.taken(), r.two()), r.line(), r.brief(), () -> over[0]++);
        double built = (System.nanoTime() - begin) / 1e6;
        root.getChildren().add(cut);
        cut.resize(r.width(), r.height());
        double at = 0;
        cut.tick(0, 0);
        cut.tick(0, 0);
        int number = 0;
        double worst = 0;
        double sum = 0;
        int frames = 0;
        for (double moment : r.brief() ? BRIEF : FULL) {
            while (at < moment - 1e-9) {
                double dt = Math.min(0.01, moment - at);
                long a = System.nanoTime();
                cut.tick(0, dt);
                double ms = (System.nanoTime() - a) / 1e6;
                worst = Math.max(worst, ms);
                sum += ms;
                frames++;
                at += dt;
            }
            save(scene.snapshot(null), new File(folder, r.name() + "_" + number++ + ".png"));
        }
        while (!cut.isOver()) {
            cut.tick(0, 0.01);
        }
        System.out.printf("%s: built in %.0f ms, a frame %.2f ms (worst %.2f), ended %d time(s)%n", r.name(), built,
                sum / frames, worst, over[0]);
    }

    /** The game's own sky and board, so the band is judged over what it will really cover. */
    private static Canvas board(SkyboundArt art, Row r) {
        Canvas c = new Canvas(r.width(), r.height());
        art.paintSky(c.getGraphicsContext2D(), r.width(), r.height(), new ArtKit.SkyState(0, 0, 0, 0, 0, -1));
        double size = r.height() * 0.94;
        art.paintBoard(c.getGraphicsContext2D(), new BoardLayout(Model.BoardFactory.create(Model.Difficulty.EASY, new java.util.Random(1)), (r.width() - size) / 2, r.height() * 0.03, size),
                EnumSet.allOf(PlayerColor.class), Map.of());
        return c;
    }

    private static void save(WritableImage w, File to) throws Exception {
        int wide = (int) w.getWidth();
        int high = (int) w.getHeight();
        int[] p = new int[wide * high];
        w.getPixelReader().getPixels(0, 0, wide, high, PixelFormat.getIntArgbInstance(), p, 0, wide);
        BufferedImage b = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        b.setRGB(0, 0, wide, high, p, 0, wide);
        ImageIO.write(b, "png", to);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
