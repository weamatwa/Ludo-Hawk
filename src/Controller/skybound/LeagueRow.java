package Controller.skybound;

import Analysis.league.League;
import Analysis.league.Rank;
import View.skybound.app.GameScreen;
import View.skybound.app.NamePlate;
import View.skybound.app.SoundBank;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.art.LeagueBadge;
import View.skybound.art.Look;
import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.List;

/** One player's climb after a game: the badge, and the bar that fills until the next rank, and what is new. */
final class LeagueRow extends VBox {

    /** What a player had before the game, and what a ranked game added or took. */
    record Gain(int before, int points, List<String> trophies) {
        Gain(int before, int points) {
            this(before, points, List.of());
        }
    }

    private static final double WAIT = 0.9;
    private static final double SECONDS = 2.0;

    private final Gain gain;
    private final double k;
    private final SoundBank sound;
    private final Canvas badge;
    private final Canvas bar;
    private final Label title = Ui.label("", "h3");
    private final Label next = Ui.label("", "small", "muted");
    private final Label news = Ui.label("", "small");
    private int shownRank = -1;
    private double start = -1;
    private double jumped = -9;

    LeagueRow(String place, String name, Gain gain, Look look, ViewSettings settings, SoundBank sound) {
        this.gain = gain;
        this.sound = sound;
        k = settings.uiScale();
        badge = new Canvas(44 * k, 44 * k);
        bar = new Canvas(150 * k, 10 * k);
        Label who = Ui.label(place + "   " + name);
        Label points = Ui.label((gain.points() < 0 ? "−" : "+") + Math.abs(gain.points()), "h3",
                gain.points() < 0 ? "bad" : "good");
        points.setMinWidth(54 * k);
        title.setMinWidth(120 * k);
        VBox middle = new VBox(3, bar, next);
        middle.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(14 * k, name(who, look), badge, title, middle, points);
        row.setAlignment(Pos.CENTER_LEFT);
        news.managedProperty().bind(news.textProperty().isNotEmpty());
        setAlignment(Pos.CENTER);
        if (!look.frame().isEmpty()) {
            setPadding(new Insets(0, 14 * k, 0, 14 * k));
            NamePlate.frame(this, look.frame());
        }
        getChildren().addAll(row, news);
        if (!gain.trophies().isEmpty()) {
            getChildren().add(trophies(gain.trophies()));
        }
        if (settings.reducedMotion()) {
            show(gain.before() + gain.points(), 9);
            return;
        }
        show(gain.before(), 0);
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                double t = now / 1e9;
                if (start < 0) {
                    start = t;
                }
                double u = Math.max(0, Math.min(1, (t - start - WAIT) / SECONDS));
                show(gain.before() + (int) Math.round(gain.points() * u * u * (3 - 2 * u)), t);
                if (getScene() == null && t - start > 1 || u >= 1 && t - jumped > 1) {
                    stop();
                }
            }
        }.start();
    }

    /** The name, with the title the player wears under it; both together are not higher than the badge. */
    private VBox name(Label who, Look look) {
        VBox box = new VBox(who);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMinWidth(130 * k);
        Node worn = NamePlate.title(look.title());
        if (worn != null) {
            box.getChildren().add(worn);
        }
        return box;
    }

    static Label trophies(List<String> names) {
        Label won = Ui.label((names.size() == 1 ? "New trophy  ·  " : "New trophies  ·  ")
                + String.join("  ·  ", names), "small", "good");
        won.setWrapText(true);
        return won;
    }

    private void show(int points, double t) {
        Rank rank = Rank.of(points);
        if (rank.index() != shownRank) {
            if (shownRank >= 0 && rank.index() > shownRank) {
                jumped = t;
                sound.play(SoundBank.Cue.CHIME);
            }
            shownRank = rank.index();
            title.setText(rank.title());
            League league = rank.league();
            boolean promoted = league.compareTo(Rank.of(gain.before()).league()) > 0;
            news.setText(promoted ? league.title().toUpperCase() + "  ·  " + league.news() : "");
            news.setStyle("-fx-font-weight: bold;");
        }
        var g = badge.getGraphicsContext2D();
        g.clearRect(0, 0, badge.getWidth(), badge.getHeight());
        // a new badge jumps up and settles
        double since = t - jumped;
        double size = 44 * k * (since >= 0 && since < 0.5 ? 0.8 + 0.2 * Math.cos(since * 4 * Math.PI)
                * (1 - 2 * since) : 0.8);
        LeagueBadge.paint(g, (44 * k - size) / 2, (44 * k - size) / 2, size, rank.league().ordinal(), rank.step());

        Color c = LeagueBadge.color(rank.league().ordinal());
        var b = bar.getGraphicsContext2D();
        double w = bar.getWidth();
        double h = bar.getHeight();
        b.clearRect(0, 0, w, h);
        b.setFill(Color.gray(0.5, 0.25));
        b.fillRoundRect(0, 0, w, h, h, h);
        b.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE, new Stop(0, c),
                new Stop(1, c.interpolate(Color.WHITE, 0.35))));
        b.fillRoundRect(0, 0, Math.max(h, w * Rank.progress(points)), h, h, h);
        next.setText(rank.index() == Rank.TOP ? "The highest league"
                : Rank.startOf(rank.index() + 1) - points + " to " + Rank.of(Rank.startOf(rank.index() + 1)).title());
    }

    static GameScreen.Badge badge(Rank rank) {
        return new GameScreen.Badge(rank.league().ordinal(), rank.step());
    }
}
