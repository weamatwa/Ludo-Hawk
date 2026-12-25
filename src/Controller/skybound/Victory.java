package Controller.skybound;

import Analysis.HuntReport;
import Analysis.store.Receipt;
import Controller.flow.TurnFlow;
import Controller.record.Mode;
import Controller.record.Recording;
import Controller.record.TableSetup;
import Model.GameResult;
import Model.Player;
import Model.PlayerColor;
import View.skybound.app.NamePlate;
import View.skybound.app.FitScroll;
import View.skybound.app.SkyPodium;
import View.skybound.app.SoundBank;
import View.skybound.app.Ui;
import View.skybound.app.VictoryShow;
import View.skybound.app.ViewSettings;
import View.skybound.app.Words;
import View.skybound.art.ArtKit;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Map;

/**
 * The end of a game: the scene goes still, the winner's sanctuary takes the light, the clouds part, the hawk glides
 * in over the winner's name; then the places, and the way to the Hunt Report and the replay.
 */
final class Victory {

    private Victory() {
    }

    static void play(SkyboundApp app, TurnFlow flow, GameResult result, List<String> playedBy,
                     Map<PlayerColor, LeagueRow.Gain> gains) {
        play(app, flow, result, playedBy, gains, Map.of(), List.of());
    }

    /**
     * @param gains what a ranked game did to the people's points
     * @param trophies the trophies people won, in a game that is not ranked
     * @param paid the coins the people of this computer got
     */
    static void play(SkyboundApp app, TurnFlow flow, GameResult result, List<String> playedBy,
                     Map<PlayerColor, LeagueRow.Gain> gains, Map<PlayerColor, List<String>> trophies,
                     List<Paid> paid) {
        ViewSettings s = app.settings();
        Player winner = result.winner();
        app.gameScreen().board().celebrate(winner.getColor());
        app.shell().setClearing(1);
        app.shell().setDay(1);
        Recording recording = new Recording(flow.recording().table(), flow.recording().decisions());
        if (!app.isScripted() && app.recordsGames() && recording.table().mode() == Mode.CLASSIC) {
            app.huntReport().record(HuntReport.of(recording), result);
        }

        if (app.playsScenes() && s.showsScenes()) {
            podium(app, recording, result, playedBy, gains, trophies, paid);
            return;
        }
        PauseTransition still = new PauseTransition(Duration.seconds(s.reducedMotion() ? 0.2 : 0.8));
        still.setOnFinished(e -> {
            if (app.shell().current() != app.gameScreen()) {
                return; // left meanwhile
            }
            celebrate(app, recording.table().mode(), result);
            sound(app).play(SoundBank.Cue.VICTORY);
            sound(app).play(SoundBank.Cue.TRIUMPH);
            app.gameScreen().showOverlay(card(app, recording, result, playedBy, gains, trophies, paid));
        });
        still.play();
    }

    /** Everyone stands on an island as high as their place; the card comes when the winner has been cheered. */
    private static void podium(SkyboundApp app, Recording recording, GameResult result, List<String> playedBy,
                               Map<PlayerColor, LeagueRow.Gain> gains, Map<PlayerColor, List<String>> trophies,
                               List<Paid> paid) {
        boolean pairs = recording.table().mode() == Mode.TEAMS;
        SkyPodium podium = new SkyPodium(app.art(), app::settings, app.sound(), places(recording.table(), result),
                pairs);
        app.gameScreen().showPodium(podium, () -> {
            celebrate(app, recording.table().mode(), result);
            Region card = lowCard(app, recording, result, playedBy, gains, trophies, paid, podium);
            app.gameScreen().showOverlay(card);
            StackPane.setAlignment(card, Pos.BOTTOM_CENTER);
            StackPane.setMargin(card, new Insets(0, 14, 12, 14));
        });
    }

    /** Everyone of the match, best first; whoever a knockout sent home early comes after those of the last round. */
    static List<SkyPodium.Place> places(TableSetup table, GameResult result) {
        List<SkyPodium.Place> out = new java.util.ArrayList<>();
        List<Player> order = result.standings();
        for (int i = 0; i < order.size(); i++) {
            out.add(new SkyPodium.Place(table.mode() == Mode.TEAMS ? i / 2 + 1 : i + 1, order.get(i).getColor(),
                    order.get(i).getName()));
        }
        for (int i = table.fallen().size() - 1; i >= 0; i--) {
            out.add(new SkyPodium.Place(out.size() + 1, table.fallen().get(i).color(), table.fallen().get(i).name()));
        }
        return out;
    }

    /** The celebration the winner bought; of a winning pair, the first who has one. Nothing with reduced motion. */
    private static void celebrate(SkyboundApp app, Mode mode, GameResult result) {
        List<Player> won = mode == Mode.TEAMS ? result.standings().subList(0, 2) : List.of(result.winner());
        if (app.settings().reducedMotion()) {
            return;
        }
        won.stream().map(Player::getColor).filter(c -> !artOf(app).look(c).victory().isEmpty()).findFirst()
                .ifPresent(c -> app.gameScreen().showVictory(new VictoryShow(artOf(app).look(c).victory(),
                        artOf(app).palette().player(c), app::settings,
                        () -> app.shell().current() == app.gameScreen(), () -> app.gameScreen().showVictory(null))));
    }

    private static SoundBank sound(SkyboundApp app) {
        return app.sound();
    }

    private static Region card(SkyboundApp app, Recording recording, GameResult result, List<String> playedBy,
                               Map<PlayerColor, LeagueRow.Gain> gains,
                               Map<PlayerColor, List<String>> trophies, List<Paid> paid) {
        ViewSettings s = app.settings();
        double k = s.uiScale();
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(28, 40, 30, 40));
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(720 * k);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        Canvas hawk = new Canvas(360 * k, 150 * k);
        double[] start = {-1};
        AnimationTimer t = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (start[0] < 0) {
                    start[0] = now / 1e9;
                }
                double el = now / 1e9 - start[0];
                var g = hawk.getGraphicsContext2D();
                g.clearRect(0, 0, hawk.getWidth(), hawk.getHeight());
                double glide = Math.min(1, el / 1.6);
                double e = 1 - Math.pow(1 - glide, 3);
                double x = hawk.getWidth() * (0.5 + (1 - e) * 0.6);
                double y = hawk.getHeight() * (0.55 - (1 - e) * 0.3);
                double phase = s.reducedMotion() ? 0.3 : (el * 0.45) % 1;
                if (artOf(app) != null) {
                    artOf(app).paintHawk(g, x, y, 0.42 * k, -Math.PI / 2, phase, Math.min(1, el * 1.5), false);
                }
                if (hawk.getScene() == null) {
                    stop();
                }
            }
        };
        t.start();

        Player winner = result.winner();
        Label caps = Ui.label("THE SKY BELONGS TO", "caps");
        Mode mode = recording.table().mode();
        List<Player> order = result.standings();
        Label name = Ui.label(mode == Mode.TEAMS ? winner.getName() + " & " + order.get(1).getName()
                : winner.getName(), "h1");
        name.setStyle("-fx-text-fill: " + toHex(
                app.gameScreen().readable(artOf(app).palette().player(winner.getColor()))) + ";");
        VBox places = new VBox(4);
        places.setAlignment(Pos.CENTER);
        if (mode == Mode.TEAMS) {
            places.getChildren().add(Ui.label("against " + order.get(2).getName() + " & " + order.get(3).getName(),
                    "muted"));
        }
        for (Player p : mode == Mode.TEAMS ? order.stream().filter(q -> gains.containsKey(q.getColor())).toList()
                : order) {
            LeagueRow.Gain gain = gains.get(p.getColor());
            if (gain != null) {
                places.getChildren().add(new LeagueRow(Ui.ordinal(mode == Mode.TEAMS ? order.indexOf(p) / 2 + 1
                        : order.indexOf(p) + 1), p.getName(), gain,
                        app.art().look(p.getColor()), s, sound(app)));
            } else if (p != winner) { // the winner's name stands large above
                places.getChildren().add(NamePlate.place(Ui.label(Ui.ordinal(order.indexOf(p) + 1) + "   "
                        + p.getName(), "muted"), app.art().look(p.getColor())));
            }
            List<String> won = trophies.getOrDefault(p.getColor(), List.of());
            if (!won.isEmpty()) {
                places.getChildren().add(LeagueRow.trophies(won));
            }
        }
        List<TableSetup.Seat> fallen = recording.table().fallen();
        for (int i = fallen.size() - 1; i >= 0; i--) { // who was out last comes first
            places.getChildren().add(Ui.label(Ui.ordinal(order.size() + fallen.size() - i) + "   "
                    + fallen.get(i).name(), "muted"));
        }
        Label time = Ui.label(time(recording, result), "caps");

        Region[] self = new Region[1];
        HBox actions = actions(app, recording, result, playedBy, self, places);
        card.getChildren().addAll(hawk, caps, mode == Mode.TEAMS || !gains.isEmpty() ? name
                : NamePlate.winner(name, app.art().look(winner.getColor()), app.shell().getHeight() > 640 * k), places);
        if (!paid.isEmpty()) {
            card.getChildren().add(coins(paid));
        }
        card.getChildren().addAll(time, actions);
        self[0] = card;
        return card;
    }

    /**
     * The card under the podium. The podium says who won and who came next, so here are only the winner's own plate,
     * what everyone got for the game, and the ways on.
     */
    private static Region lowCard(SkyboundApp app, Recording recording, GameResult result, List<String> playedBy,
                                  Map<PlayerColor, LeagueRow.Gain> gains, Map<PlayerColor, List<String>> trophies,
                                  List<Paid> paid, SkyPodium podium) {
        ViewSettings s = app.settings();
        double k = s.uiScale();
        Mode mode = recording.table().mode();
        List<Player> order = result.standings();
        Player winner = result.winner();
        Label name = Ui.label(mode == Mode.TEAMS ? winner.getName() + " & " + order.get(1).getName()
                : winner.getName(), "h2");
        name.setStyle("-fx-text-fill: " + toHex(
                app.gameScreen().readable(artOf(app).palette().player(winner.getColor()))) + ";");
        FlowPane got = new FlowPane(30 * k, 8 * k);
        got.setAlignment(Pos.CENTER);
        for (Player p : order) {
            LeagueRow.Gain gain = gains.get(p.getColor());
            if (gain != null) {
                got.getChildren().add(new LeagueRow(Ui.ordinal(mode == Mode.TEAMS ? order.indexOf(p) / 2 + 1
                        : order.indexOf(p) + 1), p.getName(), gain, app.art().look(p.getColor()), s, sound(app)));
            }
            List<String> won = trophies.getOrDefault(p.getColor(), List.of());
            if (!won.isEmpty()) {
                got.getChildren().add(LeagueRow.trophies(won));
            }
        }
        VBox more = new VBox(6, got);
        more.setAlignment(Pos.CENTER);
        if (!paid.isEmpty()) {
            more.getChildren().add(coins(paid));
        }
        Region[] self = new Region[1];
        HBox actions = actions(app, recording, result, playedBy, self, more);
        FitScroll scroll = new FitScroll(more, () -> podium.free().getHeight());
        VBox card = new VBox(8 * k, new HBox(16 * k, Ui.label("THE SKY BELONGS TO", "caps"),
                mode == Mode.TEAMS || !gains.isEmpty() ? name
                        : NamePlate.winner(name, app.art().look(winner.getColor()), false),
                Ui.label(time(recording, result), "caps")));
        ((HBox) card.getChildren().get(0)).setAlignment(Pos.CENTER);
        if (!got.getChildren().isEmpty() || more.getChildren().size() > 1) {
            card.getChildren().add(scroll);
        }
        card.getChildren().add(actions);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(12 * k, 28 * k, 14 * k, 28 * k));
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(980 * k);
        card.maxHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.min(card.prefHeight(card.getWidth() > 0 ? card.getWidth() : -1),
                        Math.max(100, podium.free().getHeight() - 16)),
                podium.heightProperty(), podium.widthProperty(), card.widthProperty(), more.heightProperty()));
        self[0] = card;
        return card;
    }

    private static String time(Recording recording, GameResult result) {
        return result.difficulty().getCsvName() + "  ·  "
                + (recording.table().isRanked() || recording.table().mode() != Mode.CLASSIC
                ? recording.table().title() + "  ·  " : "") + format(result.duration());
    }

    /** The ways on from a finished game. A guest reads in {@code notes} that the host can start another one. */
    private static HBox actions(SkyboundApp app, Recording recording, GameResult result, List<String> playedBy,
                                Region[] self, VBox notes) {
        var report = Ui.button("Hunt Report", "quiet", () -> {
            // the report replaces the victory card while it is open
            self[0].setVisible(false);
            app.huntReport().show(recording, result, () -> self[0].setVisible(true));
        });
        var replay = Ui.button("Replay", "quiet", () -> ReplayTheatre.again(app, recording, playedBy));
        var again = Ui.button("New Game", "quiet", app::showSetup);
        var menu = Ui.button("Main Menu", "primary", app::showMenu);
        for (var b : List.of(report, replay, again, menu)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox actions = new HBox(8, replay, again, menu);
        if (recording.table().mode() == Mode.CLASSIC) {
            actions.getChildren().add(0, report);
        }
        if (app.online().isOn() && !app.isScripted()) {
            actions.getChildren().remove(again);
            if (app.online().isHost()) {
                var more = Ui.button("Play Again", "quiet", app.online()::again);
                more.setMinWidth(Region.USE_PREF_SIZE);
                actions.getChildren().add(actions.getChildren().size() - 1, more);
            } else {
                notes.getChildren().add(Ui.label(app.online().hostName() + " can start another game", "muted"));
            }
        }
        actions.setAlignment(Pos.CENTER);
        return actions;
    }

    /** What the match paid one player of this computer. */
    record Paid(String name, Receipt receipt) { }

    /** One line for each player: the coins, and what they were for. */
    private static VBox coins(List<Paid> paid) {
        VBox box = new VBox(2);
        box.setAlignment(Pos.CENTER);
        box.setNodeOrientation(Words.rightToLeft() ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        for (Paid p : paid) {
            Receipt r = p.receipt();
            Label sum = Ui.label((paid.size() == 1 ? "" : p.name() + "  ·  ") + "+" + r.total() + " coins", "h3");
            List<String> parts = new java.util.ArrayList<>(List.of("Finished " + r.finish()));
            if (r.win() > 0) {
                parts.add("Won " + r.win());
            }
            if (r.answers() > 0) {
                parts.add((r.answers() == 1 ? "1 new answer " : r.answers() + " new answers ") + r.answerCoins());
            }
            if (r.captureCoins() > 0) {
                parts.add((r.captures() == 1 ? "1 capture " : r.captures() + " captures ") + r.captureCoins());
            }
            if (r.half()) {
                parts.add("Half coins: no strong opponent");
            }
            Label why = Ui.label(String.join("  ·  ", parts), "muted");
            why.setWrapText(true);
            why.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
            box.getChildren().addAll(sum, why);
        }
        return box;
    }

    /** Between two rounds of a knockout. {@code next} is null for a guest, who waits for the host. */
    static void round(SkyboundApp app, Player out, List<TableSetup.Seat> still, Runnable next) {
        app.sound().play(SoundBank.Cue.CHIME);
        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(28, 40, 30, 40));
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(520 * app.settings().uiScale());
        card.setMaxHeight(Region.USE_PREF_SIZE);
        Label name = Ui.label(out.getName() + " is out", "h2");
        HBox left = new HBox(16);
        left.setAlignment(Pos.CENTER);
        for (TableSetup.Seat s : still) {
            HBox one = SkyboundApp.row(Ui.emblem(app.art(), s.color(), 20), Ui.label(s.name()));
            left.getChildren().add(one);
        }
        HBox actions = new HBox(8, Ui.button("Main Menu", "quiet", () -> {
            if (app.online().isHost()) {
                app.shell().confirm("Go to the main menu?", "The match ends for everyone, and nobody gets coins for it.",
                        "Leave the game", "Keep playing", app::showMenu, () -> { });
            } else {
                app.showMenu();
            }
        }));
        actions.setAlignment(Pos.CENTER);
        if (next != null) {
            javafx.scene.control.Button go = Ui.button(still.size() == 2 ? "Final Round" : "Next Round", "primary", next);
            actions.getChildren().add(go);
            javafx.application.Platform.runLater(go::requestFocus);
        }
        card.getChildren().addAll(Ui.label("ROUND OVER", "caps"), name, Ui.label("Still in the sky", "muted"), left);
        if (next == null) {
            card.getChildren().add(Ui.label("Waiting for " + app.online().hostName() + " to start the next round",
                    "muted"));
        }
        card.getChildren().add(actions);
        app.gameScreen().showOverlay(card);
    }

    static ArtKit artOf(SkyboundApp app) {
        return app.art();
    }

    static String toHex(javafx.scene.paint.Color c) {
        return String.format("#%02X%02X%02X", (int) (c.getRed() * 255), (int) (c.getGreen() * 255),
                (int) (c.getBlue() * 255));
    }

    static String format(java.time.Duration d) {
        long sec = d.getSeconds();
        return String.format("%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60);
    }
}
