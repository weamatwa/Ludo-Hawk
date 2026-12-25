package Controller.skybound;

import Model.Difficulty;
import View.skybound.art.ArtKit;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Pictures of the board in every light, to compare them side by side: {@code LightStudio <folder> [pattern]}.
 * The game's own class cannot be reached from outside once it is launched, so this one starts it. Needs
 * {@code --add-exports javafx.graphics/com.sun.javafx.application=ALL-UNNAMED}.
 */
public final class LightStudio extends Application {
    private static final List<String> PEOPLE = List.of("PERSON", "PERSON", "PERSON", "PERSON");
    private record Step(double seconds, Runnable run) { }
    private final List<Step> steps = new ArrayList<>();
    private SkyboundApp app;
    private Path dir;
    private String only;

    public static void main(String[] args) {
        launch(LightStudio.class, args);
    }

    @Override
    public void start(Stage stage) throws Exception {
        List<String> args = getParameters().getRaw();
        dir = Path.of(args.get(0));
        only = args.size() > 1 ? args.get(1) : "";
        Files.createDirectories(dir);
        app = new SkyboundApp();
        Class.forName("com.sun.javafx.application.ParametersImpl")
                .getMethod("registerParameters", Application.class, Parameters.class)
                .invoke(null, app, new Parameters() {
                    @Override
                    public List<String> getRaw() {
                        return List.of("--proof-shots"); // a measuring run: it never touches the player's files
                    }

                    @Override
                    public List<String> getUnnamed() {
                        return List.of();
                    }

                    @Override
                    public java.util.Map<String, String> getNamed() {
                        return java.util.Map.of();
                    }
                });
        app.start(stage);
        stage.setX(-6000); // out of the way of whoever uses the computer meanwhile
        size(1366, 768);
        for (Difficulty d : Difficulty.values()) {
            look("day_" + d.name().toLowerCase(), d, false, true, "", 0.35);
        }
        for (boolean night : new boolean[]{false, true}) {
            String n = night ? "night_" : "day_";
            if (night) {
                look("night_medium", Difficulty.MEDIUM, true, true, "", 0.35);
            }
            look(n + "flat", Difficulty.MEDIUM, night, false, "", 0.35);
            for (double way : new double[]{0.56, 0.75, 0.97}) {
                look(n + "way" + Math.round(way * 100), Difficulty.EASY, night, true, "", way);
            }
            for (String theme : List.of("sunset", "frost", "stars")) {
                look(n + theme, Difficulty.MEDIUM, night, true, theme, 0.35);
            }
        }
        extra("day_blind", s -> s.withColorBlind(true));
        extra("day_contrast", s -> s.withHighContrast(true));
        extra("day_low", s -> s.withQuality(ArtKit.Quality.LOW));
        size(1024, 640);
        extra("small_day", s -> s);
        extra("small_big", s -> s.withUiScale(1.4));
        extra("small_flat", s -> s.withSolid(false).withUiScale(1.4));
        extra("small_night", s -> s.withMode(ArtKit.Mode.NIGHT).withUiScale(1.4));
        size(1920, 1080);
        extra("large_day", s -> s);
        steps.add(new Step(0, () -> {
            javafx.application.Platform.exit();
            System.exit(0);
        }));
        next(0);
    }

    private void size(double w, double h) {
        steps.add(new Step(1.5, () -> {
            app.window().setWidth(w + app.window().getWidth() - app.scene().getWidth());
            app.window().setHeight(h + app.window().getHeight() - app.scene().getHeight());
        }));
    }

    private void look(String name, Difficulty level, boolean night, boolean solid, String theme, double way) {
        shot(name, level, theme, way, s -> s.withMode(night ? ArtKit.Mode.NIGHT : ArtKit.Mode.DAY).withSolid(solid));
    }

    private void extra(String name, java.util.function.UnaryOperator<View.skybound.app.ViewSettings> change) {
        shot(name, Difficulty.MEDIUM, "", 0.35, change);
    }

    private void shot(String name, Difficulty level, String theme, double way,
                      java.util.function.UnaryOperator<View.skybound.app.ViewSettings> change) {
        if (!name.matches(".*(" + only + ").*")) {
            return;
        }
        steps.add(new Step(way > 0.4 ? 7.5 : 4.5, () -> {
            app.setSettings(change.apply(View.skybound.app.ViewSettings.defaults().withSound(false)));
            Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7 + level.ordinal(), level), 3);
            app.startGame(rec.prefix(at(rec, way)), PEOPLE, 0);
            app.gameScreen().setTheme(theme);
        }));
        steps.add(new Step(0.05, () -> {
            try {
                HuntReportView.writePng(app.scene().snapshot(null), dir.resolve(name + ".png"));
            } catch (Exception e) {
                throw new IllegalStateException(name, e);
            }
            contrast(name);
        }));
    }

    /** Hides every text for one more picture and says how well each could be read on what is behind it. */
    private void contrast(String name) {
        java.util.Map<javafx.scene.control.Labeled, Double> seen = new java.util.LinkedHashMap<>();
        for (javafx.scene.Node n : app.scene().getRoot().lookupAll(".text")) {
            if (n.getParent() instanceof javafx.scene.control.Labeled l && isSeen(l) && !l.getText().isBlank()
                    && l.getTextFill() instanceof javafx.scene.paint.Color) {
                seen.put(l, n.getOpacity());
                n.setOpacity(0);
            }
        }
        javafx.scene.image.PixelReader behind = app.scene().snapshot(null).getPixelReader();
        seen.forEach((l, was) -> {
            javafx.scene.Node words = l.lookup(".text");
            javafx.geometry.Bounds b = words.localToScene(words.getBoundsInLocal());
            words.setOpacity(was);
            double ink = light((javafx.scene.paint.Color) l.getTextFill());
            List<Double> all = new ArrayList<>();
            for (int y = (int) Math.max(0, b.getMinY()); y < Math.min(app.scene().getHeight(), b.getMaxY()); y++) {
                for (int x = (int) Math.max(0, b.getMinX()); x < Math.min(app.scene().getWidth(), b.getMaxX()); x++) {
                    double sky = light(behind.getColor(x, y));
                    all.add((Math.max(ink, sky) + 0.05) / (Math.min(ink, sky) + 0.05));
                }
            }
            if (!all.isEmpty()) {
                all.sort(null);
                System.out.printf("%s|%s|%.0f,%.0f|%s|worst %.2f|middle %.2f%n", name, l.getText().replace('\n', ' '),
                        b.getMinX(), b.getMinY(), l.getTextFill(), all.get(all.size() / 50), all.get(all.size() / 2));
            }
        });
    }

    private static boolean isSeen(javafx.scene.Node n) {
        for (javafx.scene.Node p = n; p != null; p = p.getParent()) {
            if (!p.isVisible() || p.getOpacity() < 0.9) {
                return false;
            }
        }
        return true;
    }

    private static double light(javafx.scene.paint.Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /** The first roll after which someone has done {@code way} of the way home. */
    private static int at(Controller.record.Recording rec, double way) {
        Model.Game game = rec.table().newGame(Controller.record.Recording.FIXED_CLOCK);
        for (int i = 0; i < rec.size(); i++) {
            if (rec.decisions().get(i) instanceof Controller.record.Decision.Roll && game.getPlayers().stream()
                    .anyMatch(p -> Analysis.Leader.wayHome(game.getBoard(), p) >= way)) {
                return i;
            }
            rec.decisions().get(i).applyTo(game);
        }
        return rec.size() - 1;
    }

    private void next(int i) {
        steps.get(i).run().run();
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.01, steps.get(i).seconds())));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }
}
