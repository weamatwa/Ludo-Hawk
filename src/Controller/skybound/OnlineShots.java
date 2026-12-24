package Controller.skybound;

import Analysis.store.Tally;
import Analysis.flock.Bot;
import Analysis.flock.Personality;
import Controller.flow.Beat;
import Controller.flow.Prompt;
import Controller.flow.Stage;
import Controller.flow.TurnFlow;
import Controller.online.RoomCode;
import Controller.online.RoomGuest;
import Controller.online.RoomHost;
import Controller.record.Decision;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.SaveFile;
import Controller.record.TableSetup;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.PlayerColor;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * Plays the ways to win and an online room on the real screens, with a second "computer" without a window, and checks
 * that both have the same game: {@code --online-shots <folder>}.
 */
final class OnlineShots {

    private record Step(double seconds, Runnable run) { }

    /** A computer without a window: shows nothing and plays its seats at once. */
    private static final class Silent implements Stage {
        final TurnFlow flow;
        private final IntPredicate mine;
        private final Map<Integer, Decision> heard = new HashMap<>();
        private final Random mind = new Random(5);

        Silent(Recording game, IntPredicate mine, java.util.function.BiConsumer<Integer, Decision> tell) {
            this.mine = mine;
            flow = new TurnFlow(game.replay(), new Recording(game.table(), game.decisions()), this);
            flow.watchDecisions(d -> {
                if (!(d instanceof Decision.TakeSurprise)) {
                    tell.accept(flow.recording().size(), d);
                }
            });
            flow.watchPrompts(p -> go());
            flow.begin();
        }

        void hear(int index, Decision d) {
            heard.put(index, d);
            go();
        }

        private void go() {
            Prompt p = flow.prompt();
            if (p == null || p instanceof Prompt.Over) {
                return;
            }
            Decision d = heard.remove(flow.recording().size());
            if (d != null) {
                flow.play(d);
            } else if (mine.test(OnlinePlay.actingSeat(flow.game()))) {
                if (p instanceof Prompt.Roll) {
                    flow.roll();
                } else if (p instanceof Prompt.PickMove m) {
                    flow.move(m.moves().get(mind.nextInt(m.moves().size())));
                } else if (p instanceof Prompt.Answer) {
                    flow.answer(mind.nextInt(4));
                } else if (p instanceof Prompt.PickOpponent o) {
                    flow.pickOpponent(o.pieces().get(0));
                }
            }
        }

        @Override
        public void play(Beat beat, Runnable done) {
            done.run();
        }

        @Override
        public void await(Prompt prompt) {
        }
    }

    private final SkyboundApp app;
    private final Path dir;
    private final List<Step> steps = new ArrayList<>();
    private final Map<String, WritableImage> shots = new LinkedHashMap<>();
    private Silent other;
    private RoomGuest otherGuest;
    private RoomHost otherHost;

    OnlineShots(SkyboundApp app, Path dir) {
        this.app = app;
        this.dir = dir;
    }

    void run() {
        step(1.5, () -> app.setSettings(app.settings().withSpeed(3)));
        shot("menu");
        switch (System.getProperty("shots.part", "modes")) {
            case "host" -> hosting();
            case "join" -> joining();
            case "words" -> words();
            case "ranked" -> ranked();
            case "rankedonline" -> rankedOnline();
            case "window" -> window();
            case "store" -> store();
            case "accounts" -> accounts();
            case "storeall" -> storeAll();
            case "storesizes" -> storeSizes();
            case "storeknockout" -> storeKnockout();
            case "menufull" -> {
                step(0.3, () -> app.window().setFullScreen(true));
                for (int i = 0; i < 4; i++) {
                    step(2, () -> { });
                    shot("menu_full" + i);
                }
            }
            case "match" -> match(false);
            case "party" -> match(true);
            default -> modes();
        }
        next(0);
    }

    private void modes() {
        step(0.6, app::showSetup);
        shot("setup_classic");
        for (Mode m : new Mode[]{Mode.KNOCKOUT, Mode.TEAMS}) {
            step(0.6, () -> app.setup().choose(m.name()));
            shot("setup_" + m.name().toLowerCase());
        }
        List<String> birds = List.of("OWL", "HAWK", "SPARROW", "FALCON");
        for (Mode m : new Mode[]{Mode.KNOCKOUT, Mode.QUICK, Mode.TEAMS}) {
            step(1, () -> app.startGame(nearEnd(m), birds, 0));
            until(() -> app.director().flow().game().isOver() && app.gameScreen().hasOverlay(), 12);
            step(1.5, () -> { });
            shot("end_" + m.name().toLowerCase());
            check(m + " is over", () -> app.director().flow().game().isOver());
        }
        step(1, () -> app.startGame(nearEnd(Mode.KNOCKOUT), birds, 0));
        until(() -> app.director().flow().game().isOver() && app.gameScreen().hasOverlay(), 12);
        step(1.5, () -> press(app.gameScreen(), "Next Round"));
        shot("round_two");
        check("three are left", () -> app.director().flow().recording().table().seats().size() == 3
                && app.director().flow().recording().table().fallen().size() == 1);
        // a person who does nothing: the clock runs out and the Owl plays
        step(1, () -> {
            app.setSettings(app.settings().withTurnSeconds(3));
            app.startGame(new Recording(DemoScenarios.table(3, Difficulty.MEDIUM)),
                    List.of("PERSON", "PERSON", "PERSON", "PERSON"), 0);
        });
        shot("turn_clock");
        until(() -> app.director().flow().recording().size() >= 3, 25);
        check("the game goes on when nobody chooses", () -> app.director().flow().recording().size() >= 3);
    }

    /** Coins earned by games, spent in the store, and worn in a game. */
    private void store() {
        step(1, app::openStore);
        shot("store_nobody");
        step(1, () -> {
            for (int i = 0; i < 9; i++) {
                app.wallet().pay("Noa", 9_000_000_000L + i, Tally.NONE, true, false, false);
            }
            app.showMenu();
        });
        shot("store_menu");
        step(2.5, app::openStore);
        shot("store_open");
        for (String id : new String[]{"royal-pawns", "royal-dice", "royal-trail"}) {
            step(0.8, () -> app.buy(id));
            check("it asks before it sells " + id, () -> app.shell().hasSheet() && !app.wallet().owned("noa").contains(id));
            step(1.2, () -> press(app.shell().topSheet(), "Buy"));
            check(id + " is bought and worn", () -> app.wallet().owned("noa").contains(id)
                    && app.wallet().loadout("Noa").toWord().contains(id));
        }
        check("5400 coins, less the set's 4400", () -> app.wallet().coins("Noa") == 1000);
        step(0.8, () -> app.buy("skyborn-pawns"));
        step(0.8, () -> {
            if (app.shell().hasSheet()) {
                press(app.shell().topSheet(), "Buy");
            }
        });
        check("too few coins buy nothing", () -> app.wallet().coins("Noa") == 1000
                && !app.wallet().owned("Noa").contains("skyborn-pawns"));
        step(1.5, () -> app.shell().closeAllSheets());
        shot("store_bought");
        List<String> who = List.of("PERSON", "OWL", "SPARROW", "FALCON");
        step(1, () -> app.startGame(noa(nearEnd(Mode.QUICK)), who, 0));
        step(1.5, () -> { });
        shot("store_game");
        step(0.5, () -> app.director().setHelped(java.util.Set.of()));
        until(() -> {
            play();
            return app.director().flow().game().isOver() && app.gameScreen().hasOverlay();
        }, 40);
        step(1.5, () -> { });
        shot("store_end");
        check("the game paid Noa", () -> app.wallet().coins("Noa") >= 1100);
    }

    /** Every category in many window sizes: once it is open, the shelf keeps its size, or its pictures never come. */
    private void storeSizes() {
        List<int[]> sizes = new ArrayList<>(List.of(new int[]{0, 0}));
        for (int[] s : new int[][]{{1024, 640}, {1180, 700}, {1280, 720}, {1366, 768}, {1440, 860}, {1536, 864},
                {1600, 900}, {1706, 960}, {1920, 1080}}) {
            sizes.add(s);
        }
        int[] moves = {0};
        step(1, app::openStore);
        step(1, () -> {
            var pane = (javafx.scene.control.ScrollPane) app.shell().current().lookupAll(".scroll-pane").stream()
                    .filter(n -> n instanceof javafx.scene.control.ScrollPane p && !(p.getContent()
                            .lookup(".tile-name") == null)).findFirst().orElseThrow();
            pane.widthProperty().addListener((o, was, is) -> moves[0]++);
            pane.heightProperty().addListener((o, was, is) -> moves[0]++);
        });
        double k = Double.parseDouble(System.getProperty("shots.scale", "1"));
        if (Boolean.getBoolean("shots.admin")) {
            String boss = java.util.UUID.randomUUID().toString();
            step(0.3, () -> {
                testAdmin(boss);
                app.reception().showSignIn();
            });
            fill("Boss", boss);
            step(0.1, () -> press(app.shell().current(), "Sign In"));
            until(app.reception()::isAdmin, 10);
            step(0.8, app::openStore);
            for (boolean solid : new boolean[]{true, false}) {
                step(0.1, () -> app.setSettings(app.settings().withSolid(solid)));
                sizes(k, sizes.get(0), moves);
                step(0.1, () -> press(app.shell().current(), "Sets"));
                step(2.5, () -> { });
                shot("full_sets_" + solid);
                for (int i = 0; i < 18; i++) {
                    int at = i;
                    step(0.05, () -> tile(at).fireEvent(click()));
                    step(0.2, () -> moves[0] = 0);
                    step(0.2, () -> {
                        if (moves[0] > 0) {
                            System.out.println("WRONG  item " + at + " moves " + moves[0] + " times");
                        }
                    });
                }
                step(2, () -> { });
                shot("full_sets_end_" + solid);
            }
            return;
        }
        for (int[] s : sizes) {
            sizes(k, s, moves);
        }
        String word = java.util.UUID.randomUUID().toString();
        step(0.3, () -> app.reception().showSignUp());
        fill("Noa", word, word);
        step(0.1, () -> press(app.shell().current(), "Sign Up"));
        until(app.reception()::isPlayer, 10);
        step(0.8, app::openStore);
        for (boolean solid : new boolean[]{true, false}) {
            step(0.1, () -> app.setSettings(app.settings().withSolid(solid)));
            sizes(k, sizes.get(0), moves);
        }
        step(0.1, () -> System.out.println("sizes done"));
    }

    /** An administrator for this run only, with a password nobody knows. */
    private void testAdmin(String boss) {
        byte[] salt = new byte[16];
        new java.security.SecureRandom().nextBytes(salt);
        try {
            byte[] hash = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(
                    new javax.crypto.spec.PBEKeySpec(boss.toCharArray(), salt, 1000, 256)).getEncoded();
            var b64 = java.util.Base64.getEncoder();
            app.reception().testAdmin("Boss:pbkdf2-sha256:1000:" + b64.encodeToString(salt) + ":" + b64.encodeToString(hash));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private javafx.scene.Node tile(int i) {
        return app.shell().current().lookupAll(".store-tile").stream().toList().get(i);
    }

    private static javafx.scene.input.MouseEvent click() {
        return new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5,
                javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, false, false, false, true,
                false, true, null);
    }

    private void sizes(double k, int[] s, int[] moves) {
        String size = (s[0] == 0 ? "full screen" : s[0] + "x" + s[1]) + " " + k;
        step(0.1, () -> {
            app.setSettings(app.settings().withUiScale(k));
            app.window().setFullScreen(s[0] == 0);
            if (s[0] > 0) {
                app.window().setWidth(s[0]);
                app.window().setHeight(s[1]);
            }
        });
        step(0.5, () -> { });
        step(0, () -> System.out.println(size + ": window " + app.scene().getWidth() + "x" + app.scene().getHeight()));
        for (String c : List.of("Sets", "Pawns", "Victories")) {
            step(0.02, () -> press(app.shell().current(), c));
            step(0.2, () -> moves[0] = 0);
            step(0.2, () -> {
                if (moves[0] > 0) {
                    System.out.println("WRONG  " + c + " moves " + moves[0] + " times, " + size);
                }
            });
        }
    }

    /** Every category with its real pictures; then one item of each kind is worn in a game, up to the celebration. */
    private void storeAll() {
        List<String> wear = List.of("celestial-pawns", "celestial-dice", "celestial-trail", "symbol-crown",
                "capture-lightning", "victory-phoenix", "frame-gold", "title-captain", "board-stars");
        String word = java.util.UUID.randomUUID().toString();
        step(0.5, () -> app.reception().showSignUp());
        fill("Noa", word, word);
        step(0.1, () -> press(app.shell().current(), "Sign Up"));
        until(app.reception()::isPlayer, 10);
        step(0.5, () -> {
            for (int i = 0; i < 60; i++) {
                app.wallet().pay("Noa", 8_000_000_000L + i, Tally.NONE, true, false, false);
            }
        });
        step(2.5, app::openStore);
        for (String c : List.of("Sets", "Pawns", "Symbols", "Dice", "Trails", "Captures", "Victories", "Frames",
                "Titles", "Boards")) {
            step(1.6, () -> press(app.shell().current(), c));
            shot("all_" + c);
        }
        for (String id : wear) {
            step(0.2, () -> app.buy(id));
            step(0.2, () -> press(app.shell().topSheet(), "Buy"));
        }
        int[] paid = {0};
        check("one thing of every kind is worn", () -> app.wallet().loadout("Noa").items().size() == wear.size());
        Recording end = nearEnd(Mode.QUICK);
        var last = end.replay();
        int won = last.getPlayers().indexOf(last.getActingPlayer());
        List<String> who = new ArrayList<>(List.of("OWL", "SPARROW", "FALCON"));
        who.add(won, "PERSON");
        for (String board : List.of("sunset", "frost", "stars")) {
            step(0.5, () -> {
                app.setSettings(app.settings().withSolid(true).withMode(board.equals("stars")
                        ? View.skybound.art.ArtKit.Mode.NIGHT : View.skybound.art.ArtKit.Mode.DAY));
                app.wallet().buy("Noa", "board-" + board);
                app.wallet().equip("Noa", "board-" + board);
                app.startGame(named("Noa", won, named("Dana", end)), who, 0);
            });
            step(3, () -> { });
            shot("all_board_" + board);
            step(0.3, app::showMenu);
        }
        for (boolean solid : new boolean[]{true, false}) {
            String view = solid ? "3d" : "flat";
            step(2.5, () -> {
                app.setSettings(app.settings().withSolid(solid));
                app.startGame(named("Noa", won, named("Dana", end)), who, 0);
            });
            step(0.1, () -> paid[0] = app.wallet().coins("Noa"));
            shot("all_game_" + view);
            until(() -> {
                play();
                return app.director().flow().game().isOver() && app.gameScreen().hasOverlay();
            }, 40);
            check("Noa was paid for the win once, " + view, () -> {
                int coins = app.wallet().coins("Noa");
                boolean good = solid ? coins >= paid[0] + 600 : coins == paid[0];
                paid[0] = coins;
                return good;
            });
            step(1.6, () -> { });
            shot("all_end_" + view);
        }
        step(1, app::showMenu);
        shot("all_menu");
    }

    /** Welcome, sign up, sign out, sign in, guest, a seat and the administrator, with accounts made for this run. */
    private void accounts() {
        String word = java.util.UUID.randomUUID().toString();
        String boss = java.util.UUID.randomUUID().toString();
        Reception at = app.reception();
        step(0.5, () -> {
            testAdmin(boss);
            at.show(false);
        });
        step(1, () -> { });
        shot("acc_welcome");
        step(0.6, () -> press(app.shell().current(), "Play as Guest"));
        check("a guest is in the menu", () -> at.isGuest() && app.shell().current() == app.menu());
        shot("acc_guest");
        step(1, app::openStore);
        shot("acc_guest_store");
        step(0.8, app::showPlay);
        step(0.8, () -> app.startGame(noa(nearEnd(Mode.QUICK)), List.of("PERSON", "OWL", "SPARROW", "FALCON"), 0));
        end();
        check("a guest earns nothing", () -> app.wallet().coins("Noa") == 0);
        step(0.8, () -> {
            app.showMenu();
            at.showSignUp();
        });
        fill("Noa", word, word);
        step(0.1, () -> press(app.shell().current(), "Sign Up"));
        until(at::isPlayer, 10);
        check("Noa signed up and is in", () -> at.isPlayer() && at.name().equals("Noa") && app.keeps("noa"));
        step(0.8, () -> { });
        shot("acc_player");
        step(0.8, at::openAccount);
        shot("acc_sheet");
        step(0.5, () -> press(app.shell().topSheet(), "Close"));
        step(0.8, () -> app.startGame(noa(nearEnd(Mode.QUICK)), List.of("PERSON", "OWL", "SPARROW", "FALCON"), 0));
        end();
        check("Noa earns coins", () -> app.wallet().coins("Noa") >= 100);
        step(0.8, app::showMenu);
        step(0.8, app::showSetup);
        step(0.8, () -> app.setup().choose(View.skybound.app.SetupScreen.RANKED));
        shot("acc_setup");
        step(0.5, app::showMenu);
        step(0.5, at::openAccount);
        step(0.8, () -> press(app.shell().topSheet(), "Sign Out"));
        check("signed out", () -> at.isNobody() && app.shell().current() == at.welcome());
        step(0.5, at::showSignIn);
        fill("Noa", word + "x");
        step(0.1, () -> press(app.shell().current(), "Sign In"));
        step(2, () -> { });
        shot("acc_wrong");
        check("a wrong password lets nobody in", () -> !at.isPlayer());
        fill("noa", word);
        step(0.1, () -> press(app.shell().current(), "Sign In"));
        until(at::isPlayer, 10);
        check("the right one does, with the name as it was written", () -> at.name().equals("Noa"));
        step(0.5, at::openAccount);
        step(0.5, () -> press(app.shell().topSheet(), "Sign Out"));
        step(0.5, at::showSignIn);
        fill("Boss", boss);
        step(0.1, () -> press(app.shell().current(), "Sign In"));
        until(at::isAdmin, 10);
        check("the administrator is in", at::isAdmin);
        step(0.8, () -> { });
        shot("acc_admin");
        step(0.8, at::openAccount);
        shot("acc_admin_sheet");
        step(0.3, () -> press(app.shell().topSheet(), "Close"));
        step(2, app::openStore);
        shot("acc_admin_store");
        step(0.3, () -> press(app.shell().current(), "Equip"));
        check("the administrator wears it without paying", () -> !at.look().isNone());
        step(0.5, () -> {
            app.showMenu();
        });
        step(1, () -> app.startGame(named("Boss", nearEnd(Mode.QUICK)), List.of("PERSON", "OWL", "SPARROW", "FALCON"), 0));
        shot("acc_admin_game");
        end();
        check("the administrator earns nothing", () -> app.wallet().coins("Boss") == 0
                && app.careers().experience("Boss") == 0 && !app.logbook().names().contains("Boss"));
        check("the password is in no text on the screen", () -> app.scene().getRoot().lookupAll(".label").stream()
                .noneMatch(n -> ((javafx.scene.control.Label) n).getText().contains(boss)));
        step(0.5, app::showMenu);
        step(0.5, at::openAccount);
        step(0.5, () -> press(app.shell().topSheet(), "Sign Out"));
        check("nothing of the administrator is left", () -> at.isNobody() && at.look().isNone());
    }

    private void end() {
        until(() -> {
            play();
            return app.director().flow().game().isOver() && app.gameScreen().hasOverlay();
        }, 40);
        step(1, () -> { });
    }

    /** Writes the fields of the form that shows, in their order. */
    private void fill(String... texts) {
        step(0.4, () -> {
            List<TextField> f = fields(app.shell().current()).stream()
                    .filter(t -> t.isVisible() && t.getParent() != null && t.getScene() != null).toList();
            for (int i = 0; i < texts.length; i++) {
                f.get(i).setText(texts[i]);
            }
        });
    }

    /** A knockout pays once, at its end, also when it was left and continued in between. */
    private void storeKnockout() {
        List<String> who = List.of("PERSON", "OWL", "SPARROW", "FALCON");
        int[] had = new int[1];
        step(0.5, () -> had[0] = app.wallet().coins("Noa"));
        step(1, () -> app.startGame(noa(nearEnd(Mode.KNOCKOUT)), who, 0));
        for (int i = 0; i < 3; i++) {
            until(() -> {
                play();
                return app.director().flow().game().isOver() && app.gameScreen().hasOverlay();
            }, 120);
            step(1.5, () -> { });
            shot("store_knockout" + i);
            if (i < 2) {
                check("nothing is paid after round " + (i + 1), () -> app.wallet().coins("Noa") == had[0]);
                if (i == 0) {
                    step(1, app::showMenu);
                    step(2, () -> press(app.shell(), "Continue"));
                    check("the match goes on after a break", () -> app.playedByFallen().size() == 1);
                    continue;
                }
                step(1.5, () -> press(app.gameScreen(), i(app) == 3 ? "Next Round" : "Final Round"));
            }
        }
        check("the knockout paid once", () -> app.wallet().coins("Noa") >= had[0] + 50
                && app.wallet().coins("Noa") <= had[0] + 2000);
        step(1, app::showMenu);
        shot("store_menu_after");
    }

    /** How many are left for the next round. */
    private static int i(SkyboundApp app) {
        return app.director().flow().recording().table().seats().size() - 1;
    }

    /** Plays for the person whose turn it is: whatever comes first. */
    private void play() {
        TurnFlow flow = app.director().flow();
        if (flow.game().isOver() || app.gameScreen().board().isAnimating()) {
            return;
        }
        Prompt p = flow.prompt();
        if (!app.playedBy(flow.game().getActingPlayer().getColor()).equals("PERSON")) {
            return;
        }
        if (p instanceof Prompt.Roll) {
            flow.roll();
        } else if (p instanceof Prompt.PickMove m) {
            flow.move(m.moves().get(0));
        } else if (p instanceof Prompt.Answer) {
            flow.answer(0);
        } else if (p instanceof Prompt.PickOpponent o) {
            flow.pickOpponent(o.pieces().get(0));
        }
    }

    /** The same game with a player called Noa in the first seat. */
    private static Recording noa(Recording r) {
        return named("Noa", 0, r);
    }

    private static Recording named(String first, Recording r) {
        return named(first, 0, r);
    }

    private static Recording named(String name, int seat, Recording r) {
        TableSetup t = r.table();
        List<TableSetup.Seat> seats = new ArrayList<>(t.seats());
        seats.set(seat, new TableSetup.Seat(name, seats.get(seat).color()));
        return new Recording(new TableSetup(t.seed(), t.difficulty(), seats, t.questions(), t.mode()), r.decisions());
    }

    private void cursor(double fromRight, double y) {
        javafx.scene.Scene s = app.scene();
        double x = s.getWidth() - fromRight;
        app.shell().fireEvent(new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_MOVED, x, y, x, y,
                javafx.scene.input.MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false,
                false, null));
    }

    /** The buttons in the corner of the full screen. */
    private void window() {
        step(1, () -> cursor(40, 0));
        check("in a window they don't come: Windows has its own", () -> !app.windowButtons().isOut());
        step(1.5, () -> app.window().setFullScreen(true));
        step(0.5, () -> cursor(40, 30));
        check("they don't come from below the edge", () -> !app.windowButtons().isOut());
        step(0.5, () -> cursor(400, 0));
        check("nor from the middle of the edge", () -> {
            var real = new javafx.scene.robot.Robot().getMousePosition(); // it may come in between
            System.out.println("       the real cursor is at " + real + " of " + app.scene().getWidth());
            return !app.windowButtons().isOut();
        });
        step(0.6, () -> cursor(40, 0));
        check("they come in the corner", () -> app.windowButtons().isOut() && app.windowButtons().getTranslateY() == 0);
        shot("window_menu");
        step(0.8, () -> cursor(40, 30));
        check("they stay while the cursor is on them", () -> app.windowButtons().isOut());
        step(1.2, () -> cursor(40, 300));
        check("they go with it", () -> !app.windowButtons().isOut() && !app.windowButtons().isVisible());
        step(0.6, () -> cursor(40, 0));
        step(1, () -> app.windowButtons().buttons().get(0).fire());
        check("minimized", () -> app.window().isIconified());
        step(1.2, () -> app.window().setIconified(false));
        check("back in the full screen", () -> !app.window().isIconified() && app.window().isFullScreen());
        step(1.5, () -> app.startGame(new Recording(DemoScenarios.table(3, Difficulty.MEDIUM)),
                List.of("PERSON", "OWL", "HAWK", "SPARROW"), 0));
        step(0.6, () -> cursor(40, 0));
        shot("window_game");
        step(0.6, () -> app.windowButtons().buttons().get(2).fire());
        step(0.6, () -> app.windowButtons().buttons().get(2).fire());
        check("closing a game asks first, once", () -> app.shell().hasSheet() && app.shell().isLastSheet());
        shot("window_close");
        step(0.6, () -> press(app.shell().topSheet(), "Keep playing"));
        check("and the game goes on", () -> !app.shell().hasSheet() && !app.director().flow().game().isOver());
        boolean[] was = new boolean[1];
        step(0.4, () -> {
            was[0] = app.settings().fullScreen();
            app.windowButtons().buttons().get(1).fire();
        });
        check("the middle one changes to the window", () -> app.settings().fullScreen() != was[0]);
        step(1, () -> app.window().setFullScreen(false));
    }

    /** Ranked: the card, a won and a lost game, leaving, and a duo with a friend over the network. */
    private void ranked() {
        app.careers().earn("Noa", Analysis.league.Rank.startOf(7) + 3);
        app.careers().earn("Omer", Analysis.league.Rank.startOf(2) + 3);
        int[] was = new int[2];
        step(1, app::showSetup);
        step(0.6, () -> {
            app.setup().choose(View.skybound.app.SetupScreen.RANKED_SOLO);
            fields(app.shell().current()).get(0).setText("Noa");
        });
        shot("ranked_solo");
        step(0.6, () -> {
            app.setup().choose(View.skybound.app.SetupScreen.RANKED_DUO);
            fields(app.shell().current()).get(2).setText("Omer");
        });
        shot("ranked_duo");
        step(2, () -> press(app.shell().current(), "Start"));
        check("a duo of Gold II and Bronze III is in a Gold II lobby", () -> {
            TableSetup t = app.director().flow().recording().table();
            return t.isRanked() && t.mode() == Mode.TEAMS && t.lobby() == 7 && t.difficulty() == Difficulty.MEDIUM
                    && t.seats().get(0).name().equals("Noa") && t.seats().get(2).name().equals("Omer");
        });
        shot("ranked_game");
        step(0.8, app::showPause);
        shot("ranked_pause");
        step(0.5, () -> app.shell().closeAllSheets());
        step(0.2, () -> was[0] = app.careers().experience("Noa"));
        step(0.5, () -> app.quitRanked());
        check("leaving costs points, once", () -> {
            int now = app.careers().experience("Noa");
            app.quitRanked();
            return now < was[0] && app.careers().experience("Noa") == now;
        });
        for (boolean duo : new boolean[]{false, true}) {
            for (int first = 0; first < 2; first++) {
                int me = first;
                step(1, () -> {
                    Recording end = nearEnd(duo ? Mode.TEAMS : Mode.CLASSIC);
                    TableSetup t = end.table();
                    List<TableSetup.Seat> seats = new ArrayList<>();
                    t.seats().forEach(s -> seats.add(new TableSetup.Seat("Bird " + (seats.size() + 1), s.color())));
                    List<String> who = new ArrayList<>(List.of("OWL", "HAWK", "OWL", "FALCON"));
                    seats.set(me, new TableSetup.Seat("Noa", seats.get(me).color()));
                    who.set(me, "PERSON");
                    if (duo) {
                        seats.set(me + 2, new TableSetup.Seat("Omer", seats.get(me + 2).color()));
                        who.set(me + 2, "PERSON");
                    }
                    app.careers().begin("Noa", t.seed(), 20); // the game is almost over: it began long ago
                    if (duo) {
                        app.careers().begin("Omer", t.seed(), 20);
                    }
                    was[0] = app.careers().experience("Noa");
                    was[1] = app.careers().experience("Omer");
                    app.startGame(new Recording(TableSetup.ranked(t.seed(), t.difficulty(), seats, t.questions(), duo, 7),
                            end.decisions()), who, 0);
                });
                until(() -> {
                    Model.Game g = app.director().flow().game();
                    if (g.getPhase() == Model.TurnPhase.MOVE && !g.isOver() && g.getActingPlayer().getColor()
                            == app.director().flow().recording().table().seats().get(me).color()) {
                        app.director().flow().play(Decision.MovePiece.of(g.getLegalMoves().get(0)));
                    } else if (!g.isOver()) {
                        app.director().rollPressed();
                    }
                    return app.director().flow().game().isOver() && app.gameScreen().hasOverlay();
                }, 70);
                step(2.5, () -> { });
                shot("ranked_over_" + (duo ? "duo" : "solo") + me);
                check((duo ? "duo " : "solo ") + me + ": points follow the result", () -> {
                    List<String> order = (duo ? Mode.TEAMS : Mode.CLASSIC)
                            .result(app.director().flow().game()).standings().stream().map(Model.Player::getName).toList();
                    int noa = app.careers().experience("Noa") - was[0];
                    int omer = app.careers().experience("Omer") - was[1];
                    System.out.println("       " + order + " Noa " + noa + ", Omer " + omer);
                    boolean won = order.indexOf("Noa") < 2;
                    return won == noa > 0 && noa != 0 && (duo ? won == omer > 0 : omer == 0);
                });
            }
        }
    }

    /**
     * Two windows find each other on the game server; start this twice, with {@code -Dshots.me=Noa} and another name.
     * With {@code party} each has a friend without a window, and the two duos meet. Compare what both print.
     */
    private void match(boolean party) {
        String me = System.getProperty("shots.me", "Noa");
        String set = System.getProperty("shots.look", ""); // two windows, each with another set
        if (!set.isEmpty()) {
            step(0.5, () -> {
                for (int i = 0; i < 40; i++) {
                    app.wallet().pay(me, 9_000_000_000L + i, Tally.NONE, true, false, false);
                }
                for (String kind : List.of("pawns", "dice", "trail")) {
                    app.wallet().buy(me, set + "-" + kind);
                    app.wallet().equip(me, set + "-" + kind);
                }
                for (String id : System.getProperty("shots.wear", "").split(",")) {
                    if (app.wallet().buy(me, id)) {
                        app.wallet().equip(me, id);
                    }
                }
            });
        }
        step(1, () -> {
            if (party) {
                app.online().friends(Mode.CLASSIC.name());
            } else {
                app.online().match(System.getProperty("shots.mode", View.skybound.app.SetupScreen.RANKED_SOLO));
            }
        });
        shot(me + "_door");
        step(0.8, () -> {
            fields(app.shell().topSheet()).get(0).setText(me);
            press(app.shell().topSheet(), party ? "Open a Room" : "Find a match");
        });
        if (party) {
            long[] asked = {0};
            step(0.01, () -> asked[0] = System.nanoTime());
            until(() -> app.online().isOn(), 20);
            step(0.01, () -> System.out.println("the room took " + (System.nanoTime() - asked[0]) / 1_000_000
                    + " ms, code " + app.online().leavingCode()));
            step(2, () -> joinAs(me + "Friend"));
            if (System.getProperty("shots.mode", "").equals(Mode.TEAMS.name())) {
                step(1.2, () -> press(app.shell().topSheet(), "2v2"));
            } else {
                step(1.2, () -> press(app.shell().topSheet(), "Ranked"));
                step(0.6, () -> press(app.shell().topSheet(), "Duo"));
            }
            shot(me + "_room");
            step(0.6, () -> press(app.shell().topSheet(), "Find Opponents"));
        }
        step(1.2, () -> { });
        shot(me + "_search");
        until(() -> app.director().flow() != null && app.online().isOn()
                && !app.shell().hasSheet(), 40);
        step(1, this::away);
        until(() -> app.director().flow().recording().size() >= 16, 45);
        shot(me + "_game");
        step(0.1, () -> {
            Recording r = app.director().flow().recording();
            System.out.println("table " + r.table().title() + " " + r.table().seed() + " "
                    + r.table().seats().stream().map(TableSetup.Seat::name).toList());
            System.out.println("first " + r.decisions().subList(0, Math.min(16, r.size())));
        });
        if (!set.isEmpty()) {
            check(me + " sees both sets", () -> {
                List<String> worn = new ArrayList<>();
                for (TableSetup.Seat s : app.director().flow().recording().table().seats()) {
                    var l = app.online().extras().looks().get(s.color());
                    worn.add(s.name() + "=" + (l == null ? "-" : l.toWord()));
                }
                System.out.println("looks " + worn);
                return worn.stream().filter(w -> w.contains("-pawns,")).count() == 2;
            });
        }
        if (party) {
            same("the friend has the same game");
        }
        step(8, app::showMenu);
        check("the room is left", () -> !app.online().isOn());
    }

    /** A ranked duo with a friend over the network. */
    private void rankedOnline() {
        app.careers().earn("Noa", Analysis.league.Rank.startOf(7) + 3);
        int[] was = new int[1];
        step(1, () -> {
            app.showMenu();
            app.online().friends(Mode.CLASSIC.name());
        });
        step(0.8, () -> {
            fields(app.shell().topSheet()).get(0).setText("Noa");
            press(app.shell().topSheet(), "Open a Room");
        });
        step(1.2, () -> joinAs("Omer"));
        step(0.6, () -> press(app.shell().topSheet(), "Ranked"));
        shot("online_solo");
        step(0.6, () -> press(app.shell().topSheet(), "Duo"));
        shot("online_duo");
        step(6, () -> {
            press(app.shell().topSheet(), "Start");
            away();
        });
        check("online duo: partners in opposite corners, the lobby of the higher one", () -> {
            TableSetup t = app.director().flow().recording().table();
            return t.isRanked() && t.mode() == Mode.TEAMS && t.seats().get(0).name().equals("Noa")
                    && t.seats().get(2).name().equals("Omer") && t.lobby() == app.careers().rank("Noa").index();
        });
        shot("online_ranked_game");
        step(4, () -> { });
        same("the friend has the same ranked game");
        step(0.2, () -> was[0] = app.careers().experience("Noa"));
        step(0.5, () -> app.quitRanked());
        check("leaving online costs points too", () -> app.careers().experience("Noa") < was[0]);
        step(1, app::showMenu);
        check("the room is closed", () -> !app.online().isOn());
    }

    /** The interface in Hebrew and Arabic; what stayed English is printed. */
    private void words() {
        for (String l : List.of("he", "ar")) {
            step(1, () -> {
                app.showMenu();
                app.setSettings(app.settings().withLanguage(l));
            });
            left(l + "_menu");
            step(0.8, () -> {
                app.showSetup();
                app.setup().choose(Mode.TEAMS.name());
            });
            left(l + "_setup");
            step(0.8, () -> app.setup().choose(View.skybound.app.SetupScreen.RANKED_DUO));
            left(l + "_ranked");
            step(0.8, app::showPlay);
            left(l + "_play");
            step(0.8, () -> SettingsSheet.show(app.shell(), app.settings(), app::setSettings));
            left(l + "_settings");
            step(0.8, () -> {
                app.shell().closeAllSheets();
                InfoSheets.howTo(app.shell());
            });
            left(l + "_help");
            step(0.8, () -> {
                app.shell().closeAllSheets();
                app.openStore();
            });
            for (String c : List.of("Sets", "Pawns", "Symbols", "Dice", "Trails", "Captures", "Victories", "Frames",
                    "Titles", "Boards")) {
                step(0.8, () -> press(app.shell().current(), View.skybound.app.Words.t(c)));
                left(l + "_store_" + c);
            }
            step(0.8, () -> {
                app.shell().closeAllSheets();
                app.online().friends(Mode.CLASSIC.name());
                fields(app.shell().topSheet()).get(0).setText("נועה");
                press(app.shell().topSheet(), View.skybound.app.Words.t("Open a Room"));
            });
            step(0.6, () -> { });
            left(l + "_lobby");
            step(0.8, () -> {
                app.showMenu();
                app.startGame(new Recording(DemoScenarios.table(3, Difficulty.MEDIUM)),
                        List.of("PERSON", "OWL", "HAWK", "SPARROW"), 0);
            });
            left(l + "_game");
            step(0.8, app::showPause);
            left(l + "_pause");
            step(0.8, () -> {
                app.shell().closeAllSheets();
                DemoDirector.launch(app, DemoDirector.scenarios().stream()
                        .filter(s -> s.name().equals("A question")).findFirst().orElseThrow());
            });
            step(5, () -> { });
            left(l + "_question");
            step(1, () -> app.startGame(nearEnd(Mode.TEAMS), List.of("OWL", "HAWK", "SPARROW", "FALCON"), 0));
            until(() -> app.director().flow().game().isOver() && app.gameScreen().hasOverlay(), 15);
            step(1, () -> { });
            left(l + "_victory");
        }
    }

    private void left(String name) {
        shot(name);
        step(0.01, () -> System.out.println(name + " left in English: " + View.skybound.app.Words.untranslated(
                app.shell())));
    }

    /** Waits until {@code done}, or {@code most} seconds. */
    private void until(java.util.function.BooleanSupplier done, double most) {
        for (int i = 0; i < most * 2; i++) {
            steps.add(new Step(-1, () -> { }));
        }
        int last = steps.size();
        waits.put(last - (int) (most * 2), new Wait(done, last));
    }

    private record Wait(java.util.function.BooleanSupplier done, int next) { }

    private final Map<Integer, Wait> waits = new HashMap<>();
    private Wait waiting;

    /** This window opens a room; the silent one joins, goes and comes back. */
    private void hosting() {
        step(0.8, () -> {
            app.showMenu();
            app.online().friends(Mode.CLASSIC.name());
        });
        shot("door");
        step(0.8, () -> {
            fields(app.shell().topSheet()).get(0).setText("Noa");
            press(app.shell().topSheet(), "Open a Room");
        });
        until(() -> app.online().isOn(), 20);
        step(0.3, () -> joinAs("Omer"));
        step(2, () -> { });
        step(0.3, () -> otherGuest.say("שלום! מוכנים?"));
        step(0.9, () -> {
            app.online().write();
            typed("Ready, one second");
        });
        step(0.2, () -> joinQuietly());
        shot("lobby_host");
        check("a player who comes in doesn't take the cursor", () -> app.online().isWriting());
        step(0.8, () -> quiet.close());
        check("both sides have the chat", () -> chat.equals(List.of("Omer: שלום! מוכנים?", "Noa: Ready, one second")));
        step(0.5, () -> press(app.shell().topSheet(), "2v2"));
        shot("lobby_teams");
        step(12, () -> {
            press(app.shell().topSheet(), "Start");
            away();
        });
        shot("online_game");
        step(0.4, () -> key(javafx.scene.input.KeyCode.T));
        check("T goes to the chat's line", () -> app.online().isWriting());
        step(0.8, () -> otherGuest.say("Nice move! I didn't see that one coming, now I have to think again."));
        step(0.8, () -> otherGuest.say("بالتوفيق"));
        step(3, () -> typed("חכה, עוד לא סיימתי"));
        shot("chat_game");
        check("the game goes on and the cursor stays", () -> app.online().isWriting());
        step(0.2, () -> key(javafx.scene.input.KeyCode.ESCAPE));
        check("Esc leaves the line and nothing else", () -> !app.online().isWriting() && !app.shell().hasSheet());
        step(0.4, () -> press(app.gameScreen(), "Hide"));
        step(0.6, () -> otherGuest.say("Are you there?"));
        shot("chat_folded");
        step(0.8, () -> key(javafx.scene.input.KeyCode.T));
        step(0.4, () -> System.out.println("chat " + chat));
        check("the chat has every message", () -> chat.size() == 6);
        same("the guest has the same game");
        step(6, () -> otherGuest.close());
        shot("guest_left");
        step(4, () -> joinAs("Omer"));
        step(6, () -> { });
        same("the guest is back in the same game");
        check("the friend's seat is their own again", () -> app.director().people().size() == 1);
        step(1, app::showMenu);
        check("the room is closed with the menu", () -> !app.online().isOn());
    }

    /** The silent one opens a room and this window joins. */
    private void joining() {
        step(0.5, () -> {
            try {
                otherHost = new RoomHost("Lior", Platform::runLater, new RoomHost.Listener() {
                    @Override
                    public void lobby(List<String> names) {
                    }

                    @Override
                    public void decided(int seat, int index, Decision decision) {
                        other.hear(index, decision);
                    }

                    @Override
                    public void left(int seat, String name) {
                        System.out.println("left " + name);
                    }

                    @Override
                    public void back(int seat, String name) {
                    }
                });
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
        step(1.2, () -> {
            app.online().join(otherHost.code().toString().toLowerCase());
            fields(app.shell().topSheet()).get(0).setText("Noa");
            press(app.shell().topSheet(), "Join");
        });
        shot("lobby_guest");
        step(12, () -> {
            Recording r = new Recording(new TableSetup(8, Difficulty.MEDIUM, List.of(
                    new TableSetup.Seat("Lior", PlayerColor.GREEN), new TableSetup.Seat("Noa", PlayerColor.BLUE)),
                    BuiltInQuestions.all()));
            otherHost.start(r, List.of("PERSON", "PERSON"));
            other = new Silent(r, s -> s == 0, otherHost::send);
            Platform.runLater(() -> new PauseTransition(Duration.seconds(1)).play());
            step0(1, this::away);
        });
        shot("guest_game");
        same("the host has the same game");
        step(2, () -> otherHost.close());
        shot("host_gone");
        step(4, () -> press(app.shell().topSheet(), "Finish It Here"));
        shot("finish_here");
        check("the game goes on alone", () -> !app.online().isOn() && !app.director().flow().game().isOver());
    }

    private static void step0(double seconds, Runnable r) {
        PauseTransition p = new PauseTransition(Duration.seconds(seconds));
        p.setOnFinished(e -> r.run());
        p.play();
    }

    /** The Owl plays this window's own seat, so the game moves. */
    private void away() {
        app.director().people().forEach(p -> app.director().stepAway(p.getColor(), Bot.of(Personality.OWL, 3)));
    }

    private final List<String> chat = new ArrayList<>();
    private RoomGuest quiet;

    /** A third player who only comes in. */
    private void joinQuietly() {
        quiet = new RoomGuest(Platform::runLater, new RoomGuest.Listener() {
            @Override
            public void lobby(List<String> names) {
            }

            @Override
            public void game(SaveFile.Saved game, int seat) {
            }

            @Override
            public void decided(int index, Decision decision) {
            }

            @Override
            public void refused(String why) {
                System.out.println("WRONG refused " + why);
            }

            @Override
            public void ended() {
            }
        });
        RoomCode code = RoomCode.parse(app.online().leavingCode());
        new Thread(() -> {
            try {
                quiet.join(code, "Gal");
            } catch (java.io.IOException e) {
                System.out.println("WRONG can't join: " + e);
            }
        }).start();
    }

    /** Writes into the line that has the cursor and presses Enter. */
    private void typed(String text) {
        TextField f = (TextField) app.scene().getFocusOwner();
        f.setText(text);
        f.fireEvent(new javafx.event.ActionEvent());
    }

    private void key(javafx.scene.input.KeyCode k) {
        Node to = app.scene().getFocusOwner() == null ? app.scene().getRoot() : app.scene().getFocusOwner();
        to.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", k, false, false,
                false, false));
    }

    private void joinAs(String name) {
        RoomGuest.Listener ears = new RoomGuest.Listener() {
            @Override
            public void lobby(List<String> names) {
            }

            @Override
            public void game(SaveFile.Saved game, int seat) {
                other = new Silent(game.recording(), s -> s == seat, (i, d) -> otherGuest.send(i, d));
            }

            @Override
            public void decided(int index, Decision decision) {
                other.hear(index, decision);
            }

            @Override
            public void said(String name, String text) {
                chat.add(name + ": " + text);
            }

            @Override
            public void refused(String why) {
                System.out.println("WRONG refused " + why);
            }

            @Override
            public void ended() {
            }

            @Override
            public void move(String code) {
                otherGuest = new RoomGuest(Platform::runLater, this); // one object is for one room
                enter(code, name);
            }
        };
        otherGuest = new RoomGuest(Platform::runLater, ears);
        enter(app.online().leavingCode(), name);
    }

    private void enter(String shown, String name) {
        RoomCode near = RoomCode.parse(shown);
        String far = Controller.online.WebCode.parse(shown);
        RoomGuest guest = otherGuest;
        new Thread(() -> {
            try {
                if (near != null) {
                    guest.join(near, name);
                } else {
                    guest.join(far, name, 0, 8000);
                }
            } catch (java.io.IOException e) {
                System.out.println("WRONG can't join: " + e);
            }
        }).start();
    }

    private void same(String what) {
        check(what, () -> {
            List<Decision> a = app.director().flow().recording().decisions();
            List<Decision> b = other.flow.recording().decisions();
            int n = Math.min(a.size(), b.size());
            System.out.println("decisions here " + a.size() + ", there " + b.size());
            return n > 8 && Math.abs(a.size() - b.size()) < 12 && a.subList(0, n).equals(b.subList(0, n));
        });
    }

    /** A game with only its last roll and a last move nobody can choose otherwise to go. */
    private static Recording nearEnd(Mode mode) {
        for (int seed = 1; ; seed++) {
            TableSetup t = DemoScenarios.table(seed, Difficulty.EASY);
            Recording start = new Recording(new TableSetup(t.seed(), t.difficulty(), t.seats(), t.questions(), mode));
            Recording full = new Silent(start, s -> true, (i, d) -> { }).flow.recording();
            if (full.prefix(full.size() - 1).replay().getLegalMoves().size() == 1
                    && full.decisions().get(full.size() - 2) instanceof Decision.Roll) {
                return full.prefix(full.size() - 2);
            }
        }
    }

    private void check(String what, java.util.function.BooleanSupplier ok) {
        step(0.05, () -> {
            boolean good;
            try {
                good = ok.getAsBoolean();
            } catch (RuntimeException e) {
                e.printStackTrace();
                good = false;
            }
            System.out.println((good ? "ok     " : "WRONG  ") + what);
        });
    }

    private void step(double wait, Runnable run) {
        steps.add(new Step(wait, run));
    }

    private void shot(String name) {
        step(0.05, () -> shots.put(name, app.scene().snapshot(null)));
    }

    private void press(Node in, String text) {
        if (!find(in, text)) {
            System.out.println("WRONG no button " + text);
        }
    }

    private static boolean find(Node n, String text) {
        if (n instanceof Button b && b.getText().equals(text) && !b.isDisabled()) {
            b.fire();
            return true;
        }
        return n instanceof Parent p && List.copyOf(p.getChildrenUnmodifiable()).stream().anyMatch(c -> find(c, text));
    }

    private static List<TextField> fields(Node in) {
        return in.lookupAll(".text-field").stream().map(n -> (TextField) n).toList();
    }

    private void next(int i) {
        if (i == steps.size()) {
            try {
                Files.createDirectories(dir);
                for (Map.Entry<String, WritableImage> e : shots.entrySet()) {
                    HuntReportView.writePng(e.getValue(), dir.resolve(e.getKey() + ".png"));
                }
            } catch (Exception e) {
                System.err.println("shots failed: " + e);
            }
            System.exit(0);
        }
        waiting = waits.getOrDefault(i, waiting);
        if (waiting != null && i < waiting.next()) {
            boolean done = waiting.done().getAsBoolean();
            int go = done ? waiting.next() : i + 1;
            step0(done ? 0.01 : 0.5, () -> next(go));
            return;
        }
        try {
            steps.get(i).run().run();
        } catch (RuntimeException e) {
            e.printStackTrace();
        }
        step0(Math.max(0.01, steps.get(i).seconds()), () -> next(i + 1));
    }
}
