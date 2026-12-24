package Controller.skybound;

import Controller.record.Recording;
import Model.Difficulty;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Takes the review screenshots from the running game (started with {@code --shots <folder>}): every screen and every
 * signature moment, at 1366 x 768 and 1920 x 1080, plus a frame-time report. Uses the demo scenarios, so the shots are
 * the same on every run.
 */
final class ShotScript {

    private final SkyboundApp app;
    private final Path dir;
    private final List<Object[]> steps = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();

    ShotScript(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    private void step(double wait, Runnable r) {
        steps.add(new Object[]{wait, r});
    }

    private void shot(String name) {
        step(0.05, () -> {
            WritableImage img = app.scene().snapshot(null);
            try {
                HuntReportView.writePng(img, dir.resolve(name + ".png"));
            } catch (Exception e) {
                System.err.println("shot " + name + " failed: " + e);
            }
        });
    }

    private void frames(String label) {
        step(0.01, () -> report.append(String.format("%-28s %5.1f fps  avg %5.2f ms  p95 %5.2f ms  worst %6.2f ms%n",
                label, app.loop().fps(), app.loop().averageFrameMs(), app.loop().p95FrameMs(),
                app.loop().worstFrameMs())));
    }

    private void size(double w, double h) {
        step(0.6, () -> {
            // the window size includes its frame; the scene gets exactly w x h
            double fw = app.window().getWidth() - app.scene().getWidth();
            double fh = app.window().getHeight() - app.scene().getHeight();
            app.window().setWidth(w + fw);
            app.window().setHeight(h + fh);
        });
    }

    void run() {
        try {
            Files.createDirectories(dir);
        } catch (Exception e) {
            System.err.println(e);
            return;
        }
        List<DemoScenarios.Scenario> sc = DemoDirector.scenarios();
        size(1366, 768);
        step(2.0, () -> { });
        shot("01_menu_1366");
        step(0.8, app::showSetup);
        shot("02_setup");
        for (Difficulty level : Difficulty.values()) {
            Recording rec = DemoScenarios.play(DemoScenarios.table(77 + level.ordinal(), level), 5);
            int at = rec.size() / 3;
            while (!(rec.decisions().get(at) instanceof Controller.record.Decision.Roll)) {
                at++;
            }
            int start = at;
            step(1.6, () -> app.startScripted(rec, start, start, DemoDirector.people(sc.get(0)), false));
            shot("03_board_" + level.name().toLowerCase());
            frames("idle board " + level.name());
        }
        for (DemoScenarios.Scenario s : sc) {
            String key = s.name().toLowerCase().replaceAll("[^a-z]+", "_");
            if (s.name().startsWith("The Hawk Dive")) {
                step(0.1, () -> DemoDirector.launch(app, s));
                step(0.95, () -> { });
                shot("04_dice_rolling");
                for (int i = 0; i < 8; i++) {
                    step(0.28, () -> { });
                    shot("05_dive_" + i);
                }
                frames("hawk dive");
                step(2.5, () -> { });
            } else if (s.vision()) {
                step(2.4, () -> DemoDirector.launch(app, s));
                shot("06_hawk_vision");
                step(0.4, () -> app.gameScreen().board().focusNext(1));
                shot("06_hawk_vision_hover");
                frames("hawk vision");
                step(0.2, () -> app.director().toggleVision());
            } else if (s.name().startsWith("A question")) {
                step(4.2, () -> DemoDirector.launch(app, s));
                shot("07_question_hebrew");
            } else if (s.name().startsWith("Surprise")) {
                step(2.7, () -> DemoDirector.launch(app, s));
                shot("08_" + key + "_a");
                step(1.3, () -> { });
                shot("08_" + key + "_b");
                step(1.3, () -> { });
                shot("08_" + key + "_c");
                step(2.0, () -> { });
            } else if (s.name().startsWith("Victory")) {
                step(9.0, () -> DemoDirector.launch(app, s));
                shot("09_victory");
                frames("victory");
                step(1.2, () -> app.huntReport().show(s.full(), app.director().flow().game().getResult(),
                        () -> { }));
                shot("10_hunt_report");
                step(0.6, () -> app.shell().closeAllSheets());
                step(3.0, () -> ReplayTheatre.open(app, s.full(), DemoDirector.people(s)));
                shot("11_replay");
            }
        }
        // the hawk on its perch
        DemoScenarios.Scenario home = sc.get(0);
        step(2.5, () -> app.startScripted(home.full(), home.startAt(), home.startAt(), DemoDirector.people(home),
                false));
        shot("22_hawk_perched");
        // selection: a person's move with the route preview
        DemoScenarios.Scenario first = sc.get(0);
        step(3.2, () -> app.startScripted(first.full(), first.startAt(), first.startAt() + 1,
                DemoDirector.people(first), false));
        step(0.3, () -> app.gameScreen().board().focusNext(1));
        shot("12_piece_selected");
        step(0.6, () -> app.director().toggleVision());
        shot("12b_vision_after_roll");
        step(0.6, () -> app.showPause());
        shot("13_pause");
        step(0.5, () -> app.shell().closeAllSheets());
        step(0.6, () -> app.director().setPaused(false));
        // themes and accessibility
        step(0.8, () -> app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT)));
        shot("14_night");
        step(0.8, () -> app.setSettings(app.settings().withColorBlind(true)));
        shot("15_night_colorblind");
        step(0.8, () -> app.setSettings(app.settings().withMode(ArtKit.Mode.DAY).withColorBlind(false)
                .withQuality(ArtKit.Quality.LOW)));
        shot("16_day_low_quality");
        step(0.5, () -> app.setSettings(app.settings().withQuality(ArtKit.Quality.HIGH)));
        size(1920, 1080);
        step(1.5, () -> { });
        shot("17_board_1920");
        frames("board 1920x1080");
        step(1.0, app::showMenu);
        shot("18_menu_1920");
        size(1024, 640);
        step(1.0, () -> app.startScripted(first.full(), first.startAt(), first.startAt(), DemoDirector.people(
                first), false));
        shot("19_board_min_1024");
        step(0.6, () -> app.setSettings(app.settings().withUiScale(1.4)));
        shot("20_uiscale_140");
        step(0.3, () -> app.setSettings(app.settings().withUiScale(1.0)));
        // right-to-left check: a Hebrew sample question in the real question card (display only, not a game rule)
        step(1.0, () -> {
            Model.Question q = new Model.Question(999, "איזו מטרת שמישות מתארת עד כמה קל לזכור איך להשתמש במוצר?",
                    Difficulty.MEDIUM, List.of("למידוּת", "תועלת", "יעילות", "זכירוּת"), 3);
            app.gameScreen().setRollEnabled(false);
            app.gameScreen().setHint("Answer the question");
            app.gameScreen().askQuestion(app.director().flow().game().getActingPlayer(), q, "Medium", false,
                    i -> { });
        });
        shot("21_rtl_check");
        step(0.5, () -> {
            try {
                Files.writeString(dir.resolve("frames.txt"), report.toString());
            } catch (Exception e) {
                System.err.println(e);
            }
            Platform.exit();
            System.exit(0);
        });
        next(0);
    }

    private void next(int i) {
        if (i >= steps.size()) {
            return;
        }
        Object[] s = steps.get(i);
        try {
            ((Runnable) s[1]).run();
        } catch (RuntimeException ex) {
            System.err.println("step " + i + " failed: " + ex);
            ex.printStackTrace();
        }
        PauseTransition p = new PauseTransition(Duration.seconds((double) s[0]));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }
}
