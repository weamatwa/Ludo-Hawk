package View.skybound.app;

import Model.Board;
import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.BoardLayout;
import View.skybound.art.SkyboundArt;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pictures of chosen moments of {@link SkyDraw}: {@code SkyDrawStudio folder [case...]}. Not part of the game. */
public final class SkyDrawStudio extends Application {

    private static final double[] TIMES = {0.3, 0.7, 1.15, 1.45, 1.7, 2.0, 2.45, 2.75, 3.0, 3.35, 3.75, 4.0};
    private static final PlayerColor[] COLORS = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE,
        PlayerColor.RED};

    /** One contact sheet: who plays, and the window. */
    private record Case(String id, int players, int starter, boolean night, int w, int h, double scale, String language,
                        List<String> names, boolean solid) { }

    private static final List<String> SHORT = List.of("Lina", "Omar", "Noa", "Computer 3");
    private static final List<String> LONG = List.of("Alexandria Moon", "WWWWWWWWWWWWWWW", "Bartholomew the", "Computer Player");
    private static final List<Case> CASES = List.of(
            new Case("4day", 4, 2, false, 1920, 1080, 1, "en", SHORT, true),
            new Case("4small", 4, 0, true, 1024, 640, 1.4, "en", LONG, true),
            new Case("3night", 3, 1, true, 1920, 1080, 1, "en", SHORT, true),
            new Case("2day", 2, 1, false, 1024, 640, 1.4, "en", LONG, true),
            new Case("3hebrew", 3, 0, false, 1280, 800, 1.2, "he", List.of("מוחמד", "דנה", "Computer 3"), true),
            new Case("4flat", 4, 1, false, 1280, 800, 1, "ar", List.of("ليلى", "Omar", "سامي", "Computer 3"), false));

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) throws Exception {
        File dir = new File(getParameters().getRaw().get(0));
        dir.mkdirs();
        List<String> wanted = getParameters().getRaw().subList(1, getParameters().getRaw().size());
        // the texts are not in the word list yet
        var add = Words.class.getDeclaredMethod("add", String.class, String.class, String.class);
        add.setAccessible(true);
        add.invoke(null, "he", "Who starts?", "מי מתחיל?");
        add.invoke(null, "he", "{} starts", "{1} מתחיל");
        add.invoke(null, "ar", "Who starts?", "من يبدأ؟");
        add.invoke(null, "ar", "{} starts", "{1} يبدأ");
        for (Case c : CASES) {
            if (wanted.isEmpty() || wanted.contains(c.id)) {
                shoot(stage, dir, c);
            }
        }
        Platform.exit();
    }

    private void shoot(Stage stage, File dir, Case c) throws Exception {
        ViewSettings s = ViewSettings.defaults().withSound(false).withUiScale(c.scale)
                .withMode(c.night ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY);
        Words.use(c.language);
        SkyboundArt art = new SkyboundArt();
        art.setMode(s.mode());
        Canvas back = new Canvas(c.w, c.h);
        var g = back.getGraphicsContext2D();
        art.paintSky(g, c.w, c.h, new ArtKit.SkyState(3, 0, 0, 1, 0, -1));
        double side = c.h * 0.86;
        art.paintBoard(g, new BoardLayout(new Model.EasyBoardCreator().newBoard(new java.util.Random(1)), (c.w - side) / 2, (c.h - side) / 2, side), Set.of(COLORS), Map.of());
        SoundBank sound = new SoundBank();
        sound.setEnabled(false);
        long before = System.nanoTime();
        SkyDraw draw = new SkyDraw(art, () -> s, sound, seats(c), c.starter, 42 + c.players, () -> { }, c.solid);
        double made = (System.nanoTime() - before) / 1e6;
        Pane root = new Pane(back, draw);
        root.getStyleClass().add("root");
        Scene scene = new Scene(root, c.w, c.h);
        scene.getStylesheets().add(Styles.dataUri(Styles.css(art.palette(), s)));
        draw.resize(c.w, c.h);
        root.applyCss();
        draw.show(0);
        for (double t : TIMES) {
            draw.show(t);
            Png.write(scene.snapshot(null), new File(dir, c.id + "_" + String.format("%.2f", t) + ".png"));
        }
        long from = System.nanoTime();
        for (int i = 0; i < 240; i++) {
            draw.show(i / 240.0 * SkyDraw.SECONDS);
        }
        System.out.printf("%s made in %.0f ms, one moment %.2f ms%n", c.id, made, (System.nanoTime() - from) / 240e6);
        // the real clock, to the end: the board has to be back exactly as it was
        draw.show(SkyDraw.SECONDS);
        var last = pixels(scene.snapshot(null));
        for (int i = 0; i < 2000 && !draw.isOver(); i++) {
            draw.tick(i / 60.0, 1 / 60.0);
        }
        root.getChildren().remove(draw);
        System.out.println(c.id + " over: " + draw.isOver() + ", last picture is the clear board: "
                + java.util.Arrays.equals(last, pixels(scene.snapshot(null))));
    }

    private static int[] pixels(javafx.scene.image.Image image) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        int[] px = new int[w * h];
        image.getPixelReader().getPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), px, 0, w);
        return px;
    }

    private static List<SkyDraw.Seat> seats(Case c) {
        List<SkyDraw.Seat> out = new java.util.ArrayList<>();
        for (int i = 0; i < c.players; i++) {
            out.add(new SkyDraw.Seat(COLORS[i], c.names.get(i)));
        }
        return out;
    }

    /** Writes a picture through AWT; JavaFX has no writer of its own. */
    private static final class Png {
        static void write(javafx.scene.image.Image image, File to) throws Exception {
            int w = (int) image.getWidth();
            int h = (int) image.getHeight();
            int[] px = pixels(image);
            var b = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
            b.setRGB(0, 0, w, h, px, 0, w);
            javax.imageio.ImageIO.write(b, "png", to);
        }
    }
}
