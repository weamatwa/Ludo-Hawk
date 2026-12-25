package Controller.skybound;

import Analysis.HuntReport;
import View.skybound.art.ArtKit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Takes pictures of Hawk Vision, the Hunt Report and the other player screens, to check them by eye (started with
 * {@code --feature-shots <folder>}).
 */
final class FeatureShots {

    private record Step(double seconds, Runnable run) { }

    private final SkyboundApp app;
    private final Path dir;
    private final List<Step> steps = new ArrayList<>();
    private final Map<String, WritableImage> shots = new LinkedHashMap<>();

    FeatureShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    private void step(double wait, Runnable run) {
        steps.add(new Step(wait, run));
    }

    private void shot(String name) {
        step(0.05, () -> shots.put(name, app.scene().snapshot(null)));
    }

    /** The progress sheet, practice on a topic, and a bird that plays for a person who stepped away. */
    private void progress() {
        java.util.Random r = new java.util.Random(4);
        step(2.0, () -> {
            int i = 0;
            for (Model.Question q : Model.BuiltInQuestions.all()) {
                boolean testing = Analysis.progress.CourseTopic.of(q) == Analysis.progress.CourseTopic.TESTING;
                app.logbook().answered("Noa", q, r.nextDouble() < (testing ? 0.3 : 0.8));
                if (i++ < 9) {
                    app.logbook().answered("Omer", q, r.nextBoolean());
                }
            }
            app.logbook().award("Noa", List.of(Analysis.progress.Trophy.FIRST_FLIGHT,
                    Analysis.progress.Trophy.SKY_CROWN, Analysis.progress.Trophy.THREE_TALONS), java.util.Set.of());
        });
        shot("progress_menu");
        step(1.0, () -> app.openProgress("Noa"));
        shot("progress_sheet");
        step(0.6, () -> press("Practise Testing"));
        step(0.8, () -> { });
        shot("progress_practice");
        step(1.0, () -> {
            app.showMenu();
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT));
            app.openProgress("Omer");
        });
        shot("progress_night");
        Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7, Model.Difficulty.MEDIUM), 3);
        step(2.0, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.DAY));
            app.showMenu();
            app.startGame(rec.prefix(60), List.of("PERSON", "OWL", "FALCON", "SPARROW"), 0);
        });
        step(0.8, app::showPause);
        shot("away_pause");
        step(0.8, () -> press("Step Away"));
        shot("away_sheet");
        step(14.0, () -> press("Step away"));
        shot("away_playing");
        step(0.8, app::showPause);
        step(0.8, () -> press("Step Away"));
        step(0.8, () -> press("I'm back"));
        shot("away_story");
        step(1.0, () -> press("Play on"));
        shot("away_back");
        step(0.1, () -> System.out.println("helped " + app.director().helped()));
    }

    private void press(String text) {
        if (!press(app.shell().topSheet(), text)) {
            System.out.println("NO BUTTON " + text);
        }
    }

    private static boolean press(javafx.scene.Node n, String text) {
        if (n instanceof javafx.scene.control.Button b && b.getText().equals(text)) {
            b.fire();
            return true;
        }
        return n instanceof javafx.scene.Parent p && List.copyOf(p.getChildrenUnmodifiable()).stream()
                .anyMatch(c -> press(c, text));
    }

    /** The draw at the start of a game, as it really plays: to its end, held by a pause, skipped, and left. */
    private void scenes() {
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        Controller.record.TableSetup table = DemoScenarios.table(7, Model.Difficulty.MEDIUM);
        Runnable fresh = () -> app.startGame(new Controller.record.Recording(table), people, 0);
        step(3.0, () -> { });
        step(1.6, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.DAY));
            long before = System.nanoTime();
            fresh.run();
            System.out.printf("start took %d ms%n", (System.nanoTime() - before) / 1_000_000);
        });
        shot("draw_stands");
        step(1.6, () -> check("no prompt during the draw", app.director().flow().prompt() == null));
        shot("draw_values");
        step(4.0, () -> { });
        step(0.1, () -> check("the first turn waits after the draw",
                !app.gameScreen().hasScene() && app.director().flow().prompt() != null));
        shot("draw_after");
        step(1.0, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT));
            fresh.run();
        });
        step(0.5, app::showPause);
        shot("draw_paused");
        step(5.0, () -> { });
        step(0.1, () -> check("a pause holds the draw", app.gameScreen().hasScene()));
        step(0.5, () -> press("Resume"));
        step(0.5, () -> press(javafx.scene.input.KeyCode.SPACE));
        step(0.5, () -> check("Space skips the draw and does not roll",
                !app.gameScreen().hasScene() && app.director().flow().prompt() != null
                        && app.director().flow().recording().size() == 0));
        shot("draw_skipped");
        step(1.0, fresh);
        step(1.0, app::showMenu);
        step(0.1, () -> check("leaving ends the draw", !app.gameScreen().hasScene()));
        shot("draw_left");
        step(1.0, () -> app.startGame(DemoScenarios.play(table, 3).prefix(40), people, 0));
        step(0.1, () -> check("a saved game has no draw", !app.gameScreen().hasScene()));
        shot("draw_saved");
        DemoScenarios.Scenario capture = named(DemoDirector.scenarios(), "The Hawk Dive");
        step(0.1, () -> DemoDirector.launch(app, capture));
        for (int i = 0; i < 9; i++) {
            step(0.65, () -> { });
            shot("strike_" + i);
        }
    }

    /** Many games one after another, day and night: the graphics memory must level off and the islands must stay. */
    private void soak() {
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        DemoScenarios.Scenario capture = named(DemoDirector.scenarios(), "The Hawk Dive");
        step(2.0, () -> { });
        for (int i = 0; i < Integer.getInteger("shots.rounds", 8); i++) {
            int round = i;
            step(1.0, () -> {
                System.out.println("ROUND " + round);
                app.setSettings(app.settings().withMode(round % 2 == 0 ? ArtKit.Mode.DAY : ArtKit.Mode.NIGHT));
                app.startGame(new Controller.record.Recording(DemoScenarios.table(7 + round, Model.Difficulty.MEDIUM)),
                        people, 0);
            });
            step(0.8, () -> app.gameScreen().skipScene());
            step(0.4, () -> islands("a new game"));
            step(1.2, () -> DemoDirector.launch(app, capture));
            step(0.1, () -> islands("a demo"));
            shot("soak_" + round);
            step(0.8, app::showMenu);
        }
    }

    /** The podium at the end of real games: day and night, a small window, coins and points on the card, and leaving. */
    private void podium() {
        DemoScenarios.Scenario win = named(DemoDirector.scenarios(), "Victory");
        Model.GameResult result = win.full().replay().getResult();
        Runnable over = () -> app.startScripted(win.full(), win.full().size(), win.full().size(),
                DemoDirector.people(win), false);
        step(3.0, () -> { });
        step(2.6, over);
        step(0.1, () -> Victory.play(app, app.director().flow(), result, DemoDirector.people(win), Map.of()));
        shot("podium_coming");
        step(6.0, () -> { });
        shot("podium_day");
        step(0.1, () -> check("the card came", app.gameScreen().hasOverlay() && !app.gameScreen().hasScene()));
        step(0.8, () -> press(app.gameScreen(), "Hunt Report"));
        shot("podium_report");
        step(1.0, app::showMenu);
        step(0.1, () -> check("the menu frees the podium", app.gameScreen().podium() == null));
        step(1.0, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT));
            app.window().setWidth(1024);
            app.window().setHeight(680);
            over.run();
        });
        step(1.0, () -> {
            Map<Model.PlayerColor, LeagueRow.Gain> gains = new java.util.EnumMap<>(Model.PlayerColor.class);
            result.standings().forEach(p -> gains.put(p.getColor(), new LeagueRow.Gain(300, 40 - 25 * gains.size())));
            Victory.play(app, app.director().flow(), result, DemoDirector.people(win), gains, Map.of(), List.of(
                    new Victory.Paid(result.winner().getName(), new Analysis.store.Receipt(100, 500, 3, 60, 4, 40,
                            false, 700))));
        });
        step(1.2, () -> press(javafx.scene.input.KeyCode.SPACE));
        step(3.2, () -> check("Space lets everyone stand", !app.gameScreen().hasScene()));
        shot("podium_small_ranked");
        step(1.0, () -> app.startGame(win.full().prefix(40), List.of("PERSON", "PERSON", "PERSON", "PERSON"), 0));
        step(0.1, () -> check("another game frees the podium and shows the board",
                app.gameScreen().podium() == null && app.gameScreen().board().isVisible()));
    }

    /** The hawk in the middle: at rest, on the watch, each reaction, and a piece that comes home. */
    private void hawk() {
        Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7, Model.Difficulty.MEDIUM), 3);
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        int prey = -1;
        int home = -1;
        Model.Game game = rec.table().newGame(Controller.record.Recording.FIXED_CLOCK);
        for (int i = 0; i < rec.size(); i++) {
            var d = rec.decisions().get(i);
            if (d instanceof Controller.record.Decision.MovePiece) {
                int seen = i;
                var by = game.getCurrentPlayer().getColor();
                if (prey < 0 && i > 60 && game.getLegalMoves().stream().anyMatch(m -> {
                    var to = m.leavesCastle() ? null : game.getBoard().squareAt(by, m.to());
                    return to != null && !to.getType().isSafe() && game.piecesOn(to).stream()
                            .filter(p -> p.getColor() != by).count() == 1;
                })) {
                    prey = seen;
                }
                if (home < 0 && game.getLegalMoves().stream().anyMatch(game::reachesFinish)) {
                    home = seen;
                }
            }
            d.applyTo(game);
        }
        int atPrey = prey;
        int atHome = home;
        System.out.println("prey at " + atPrey + ", home at " + atHome);
        step(3.0, () -> { });
        step(2.5, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.DAY).withSolid(true));
            app.startGame(rec.prefix(atPrey - 1), people, 0);
        });
        shot("hawk_calm");
        step(2.0, () -> app.startGame(rec.prefix(atPrey), people, 0));
        shot("hawk_watch");
        step(1.0, () -> app.startGame(rec.prefix(atPrey - 1), people, 0));
        for (View.skybound.app.HawkActor.Reaction r : View.skybound.app.HawkActor.Reaction.values()) {
            step(0.35, () -> app.gameScreen().board().react(r));
            shot("hawk_" + r.name().toLowerCase());
            step(1.2, () -> { });
        }
        step(1.0, () -> app.startGame(rec.prefix(atHome), people, 0));
        shot("home_before");
        step(2.6, () -> {
            var now = app.director().flow().game();
            now.getLegalMoves().stream().filter(now::reachesFinish).findFirst()
                    .ifPresent(m -> app.director().flow().movePiece(m.piece()));
        });
        shot("home_arrives");
        step(3.0, () -> { });
        shot("home_after");
        step(0.1, () -> islands("a game with a piece home"));
        step(2.0, () -> app.startGame(rec.prefix(rec.size() - 4), people, 0));
        shot("home_many");
        step(2.0, () -> app.setSettings(app.settings().withSolid(false).withMode(ArtKit.Mode.NIGHT)));
        shot("hawk_flat_night");
    }

    /** Real clicks on pawns in a running game, on the 3D and the flat board, with one press and with two. */
    private void pressing() {
        Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7, Model.Difficulty.MEDIUM), 3);
        int at = whenMoves(rec, whenAt(rec, 0.35));
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        step(3.0, () -> { });
        for (boolean solid : new boolean[]{true, false}) {
            for (boolean one : new boolean[]{true, false}) {
                String where = (solid ? "3D, " : "flat, ") + (one ? "one press: " : "two presses: ");
                step(3.0, () -> {
                    app.setSettings(app.settings().withSolid(solid).withOnePress(one));
                    app.startGame(rec.prefix(at), people, 0);
                });
                step(0.3, () -> check(where + "a move is waiting",
                        app.director().flow().prompt() instanceof Controller.flow.Prompt.PickMove));
                Model.Piece[] picked = new Model.Piece[1];
                int[] steps = new int[1];
                step(0.4, () -> {
                    var moves = app.director().flow().game().getLegalMoves();
                    picked[0] = moves.get(moves.size() - 1).piece();
                    steps[0] = picked[0].getSteps();
                    check(where + "the pawn is under the mouse", click(picked[0], 1));
                    check(where + (one ? "it moves at once" : "it only shows the way"),
                            app.director().flow().recording().size() == at + (one ? 1 : 0));
                });
                step(0.1, () -> {
                    click(picked[0], one ? 2 : 1);
                    check(where + "one move was made, by that pawn",
                            app.director().flow().recording().size() == at + 1 && picked[0].getSteps() != steps[0]);
                });
                shot("press_" + (solid ? "solid_" : "flat_") + (one ? "one" : "two"));
            }
        }
    }

    /** Moves the mouse over the board until it points at this pawn, and clicks there; false when it never does. */
    private boolean click(Model.Piece p, int clicks) {
        View.skybound.app.BoardCanvas board = app.gameScreen().board();
        Model.Piece[] under = new Model.Piece[1];
        board.setOnPieceHovered(x -> under[0] = x);
        try {
            for (double y = 4; y < board.getHeight(); y += 7) {
                for (double x = 4; x < board.getWidth(); x += 7) {
                    board.fireEvent(mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED, x, y, 0));
                    if (under[0] == p) {
                        board.fireEvent(mouse(javafx.scene.input.MouseEvent.MOUSE_CLICKED, x, y, clicks));
                        return true;
                    }
                }
            }
            return false;
        } finally {
            board.setOnPieceHovered(x -> { });
        }
    }

    private static javafx.scene.input.MouseEvent mouse(javafx.event.EventType<javafx.scene.input.MouseEvent> type,
                                                       double x, double y, int clicks) {
        return new javafx.scene.input.MouseEvent(type, x, y, x, y, clicks == 0 ? javafx.scene.input.MouseButton.NONE
                : javafx.scene.input.MouseButton.PRIMARY, clicks, false, false, false, false, false, false, false,
                false, false, true, null);
    }

    private void islands(String where) {
        long n = app.gameScreen().board().islandsShown();
        check("all islands in " + where + " (" + n + ")", n == 4);
    }

    private static void check(String what, boolean right) {
        System.out.println((right ? "OK   " : "WRONG ") + what);
    }

    /** The 3D board: the menu, a game, a chosen piece, a turned view, a capture, and the night. */
    private void world() {
        DemoScenarios.Scenario capture = DemoDirector.scenarios().get(0);
        Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7, Model.Difficulty.MEDIUM), 3);
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        step(4.0, () -> { });
        shot("world_menu");
        step(6.0, () -> { });
        shot("world_menu_later");
        int at = whenAt(rec, 0.35);
        int pick = whenMoves(rec, at);
        step(3.0, () -> app.startGame(rec.prefix(at), people, 0));
        shot("world_game");
        step(3.0, () -> app.startGame(rec.prefix(pick), people, 0));
        shot("world_rolled");
        step(1.0, () -> app.gameScreen().board().focusNext(1));
        shot("world_chosen");
        step(1.0, () -> app.director().toggleVision());
        shot("world_vision");
        step(4.0, () -> DemoDirector.launch(app, capture));
        for (int i = 0; i < 5; i++) {
            step(0.7, () -> { });
            shot("world_capture_" + i);
        }
        step(1.2, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT).withColorBlind(true));
            app.startGame(rec.prefix(at), people, 0);
        });
        step(2.0, () -> app.gameScreen().board().turnView(150, 60));
        shot("world_night_turned");
        step(1.5, () -> app.changeView());
        shot("world_flat");
        step(1.5, () -> app.changeView());
        shot("world_again");
    }

    /** The menu, stopping a game, and the same pieces on the flat board, the 3D board and in the Hawk Cam. */
    private void match() {
        DemoScenarios.Scenario flight = named(DemoDirector.scenarios(), "The Hawk Cam");
        Controller.record.Recording rec = DemoScenarios.play(DemoScenarios.table(7, Model.Difficulty.MEDIUM), 3);
        step(3.0, () -> { });
        shot("match_menu");
        step(1.5, () -> app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT)));
        shot("match_menu_night");
        DemoScenarios.Scenario won = named(DemoDirector.scenarios(), "Victory");
        step(0.5, () -> {
            app.setSettings(app.settings().withMode(ArtKit.Mode.DAY));
            shots.put("match_card", app.huntReport().shareCard(Analysis.HuntReport.of(won.full()),
                    won.full().replay().getResult()));
            app.window().setWidth(1024);
            app.window().setHeight(680);
        });
        shot("match_menu_small");
        step(0.5, () -> {
            app.window().setWidth(1382);
            app.window().setHeight(807);
        });
        step(1.0, () -> InfoSheets.howTo(app.shell()));
        shot("match_help");
        for (boolean solid : new boolean[]{false, true}) {
            String on = solid ? "solid_" : "flat_";
            step(3.0, () -> {
                app.setSettings(app.settings().withSolid(solid));
                app.showMenu();
                app.startGame(rec.prefix(60), List.of("PERSON", "PERSON", "PERSON", "PERSON"), 0);
            });
            shot("match_" + on + "game");
            step(0.8, app::showPause);
            shot("match_" + on + "pause");
            step(0.8, () -> press("Exit Game"));
            shot("match_" + on + "exit");
            step(0.8, () -> press("Keep playing"));
            step(4.0, () -> DemoDirector.launch(app, flight));
            for (int i = 0; i < 12; i++) {
                step(0.35, () -> { });
                shot("match_" + on + "cam_" + i);
            }
        }
    }

    void run() {
        if (Boolean.getBoolean("shots.match")) {
            match();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.soak")) {
            soak();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.podium")) {
            podium();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.hawk")) {
            hawk();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.press")) {
            pressing();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.scenes")) {
            scenes();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.world")) {
            world();
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.progress")) {
            progress();
            next(0);
            return;
        }
        List<DemoScenarios.Scenario> all = DemoDirector.scenarios();
        DemoScenarios.Scenario vision = named(all, "Hawk Vision");
        DemoScenarios.Scenario win = named(all, "Victory");
        step(1.5, () -> { });
        step(2.5, () -> DemoDirector.launch(app, vision));
        shot("vision_before_roll");
        step(0.6, () -> app.gameScreen().toggleVisionNumbers());
        shot("vision_numbers");
        step(4.0, () -> {
            app.gameScreen().toggleVisionNumbers();
            app.director().rollPressed();
        });
        shot("vision_after_roll");
        step(1.2, () -> {
            app.startScripted(win.full(), win.full().size(), win.full().size(), DemoDirector.people(win), false);
            app.huntReport().show(win.full(), app.director().flow().game().getResult(), () -> { });
        });
        shot("hunt_report");
        step(0.4, () -> app.scene().getRoot().lookupAll(".glyph").stream().map(javafx.scene.Node::getParent)
                .filter(n -> "Show the numbers".equals(n.getAccessibleText()))
                .findFirst().ifPresentOrElse(n -> ((javafx.scene.control.Button) n).fire(),
                        () -> System.out.println("WRONG the numbers button is missing")));
        shot("hunt_report_numbers");
        step(0, () -> System.out.println("medals: " + HuntReport.of(win.full()).awards()));
        if (Boolean.getBoolean("shots.speed")) {
            steps.clear(); // only the keys
            step(2, () -> { });
            keysInFlight(named(all, "The Hawk Cam"));
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.leagues")) {
            steps.clear();
            leagues(named(all, "A question"), vision, win);
            next(0);
            return;
        }
        if (Boolean.getBoolean("shots.sky")) {
            steps.clear(); // only the sky
            step(1.5, () -> { });
        }
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            for (double way : new double[]{0.62, 0.97}) {
                int from = whenAt(win.full(), way);
                step(6.5, () -> {
                    app.setSettings(app.settings().withMode(mode));
                    app.startScripted(win.full(), from, from, DemoDirector.people(win), false);
                });
                shot("sky_" + mode.name().toLowerCase() + "_" + Math.round(way * 100));
            }
        }
        next(0);
    }

    /** The real keys during the flight behind the hawk: F twice makes it faster, Space ends it. */
    private void keysInFlight(DemoScenarios.Scenario flight) {
        for (javafx.scene.input.KeyCode key : List.of(javafx.scene.input.KeyCode.F, javafx.scene.input.KeyCode.SPACE)) {
            step(4.2, () -> {
                app.setSettings(app.settings().withSpeed(1));
                DemoDirector.launch(app, flight);
            });
            shot("speed_" + key + "_1_before");
            step(0.6, () -> press(key));
            shot("speed_" + key + "_2_after");
            step(2.2, () -> {
                if (key == javafx.scene.input.KeyCode.F) {
                    press(key);
                }
            });
            shot("speed_" + key + "_3_later");
            step(0.1, () -> System.out.println(key + ": speed x" + app.settings().times()));
        }
    }

    private void press(javafx.scene.input.KeyCode key) {
        javafx.event.Event.fireEvent(app.scene().getRoot(), new javafx.scene.input.KeyEvent(
                javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
    }

    /** Setup with ranks, the pieces of the leagues, both abilities, and the climb after a game. */
    private void leagues(DemoScenarios.Scenario question, DemoScenarios.Scenario vision, DemoScenarios.Scenario win) {
        List<String> people = List.of("PERSON", "PERSON", "PERSON", "PERSON");
        for (int round = 0; round < 2; round++) {
            int[] points = round == 0 ? new int[]{400, 1100, 2000, 2900} : new int[]{5700, 4300, 5700, 2900};
            String r = round == 0 ? "a" : "b";
            step(1.2, () -> {
                app.careers().clear();
                for (int i = 0; i < 4; i++) {
                    app.careers().earn(List.of("Noa", "Omer", "Lior", "Yael").get(i), points[i]);
                }
                app.showSetup();
            });
            shot("league_setup_" + r);
            step(2.0, () -> app.startGame(question.full().prefix(question.until()), people, 0));
            shot("league_question_" + r);
            step(0.6, () -> app.gameScreen().help());
            shot("league_hint_" + r);
            step(1.5, () -> app.startGame(vision.full().prefix(vision.startAt()), people, 0));
            step(2.5, () -> app.director().rollPressed());
            step(3.5, () -> app.gameScreen().help());
            shot("league_advice_" + r);
        }
        step(1.2, () -> {
            app.careers().setFair(true);
            app.setSettings(app.settings().withMode(ArtKit.Mode.NIGHT));
            app.showSetup();
        });
        shot("league_setup_fair");
        step(2.0, () -> app.startGame(vision.full().prefix(vision.startAt()), people, 0));
        shot("league_fair_night");
        step(3.5, () -> {
            app.careers().setFair(false);
            app.startScripted(win.full(), win.full().size(), win.full().size(), DemoDirector.people(win), false);
            Map<Model.PlayerColor, LeagueRow.Gain> gains = new java.util.EnumMap<>(Model.PlayerColor.class);
            int[] before = {860, 400, 5500, 60};
            for (Model.PlayerColor c : Model.PlayerColor.values()) {
                gains.put(c, new LeagueRow.Gain(before[c.ordinal()], 205));
            }
            Victory.play(app, app.director().flow(), app.director().flow().game().getResult(), List.of(), gains);
        });
        shot("league_climb");
        step(1.5, () -> { });
        shot("league_climbed");
    }

    /** The first decision from {@code from} on that chooses between moves. */
    private static int whenMoves(Controller.record.Recording rec, int from) {
        Model.Game game = rec.prefix(from).replay();
        int i = from;
        while (game.getLegalMoves().size() < 3 || game.getPhase() != Model.TurnPhase.MOVE) {
            rec.decisions().get(i++).applyTo(game);
        }
        return i;
    }

    /** The first decision after which someone has done {@code way} of the way home. */
    private static int whenAt(Controller.record.Recording rec, double way) {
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

    private static DemoScenarios.Scenario named(List<DemoScenarios.Scenario> all, String name) {
        return all.stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow();
    }

    private void next(int i) {
        if (i == steps.size()) {
            write();
            Platform.exit();
            System.exit(0);
        }
        steps.get(i).run().run();
        PauseTransition p = new PauseTransition(Duration.seconds(Math.max(0.01, steps.get(i).seconds())));
        p.setOnFinished(e -> next(i + 1));
        p.play();
    }

    private void write() {
        try {
            Files.createDirectories(dir);
            for (Map.Entry<String, WritableImage> e : shots.entrySet()) {
                HuntReportView.writePng(e.getValue(), dir.resolve(e.getKey() + ".png"));
            }
        } catch (Exception e) {
            System.err.println("shots failed: " + e);
        }
    }
}
