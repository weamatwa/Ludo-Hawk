package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.ArtKit;
import View.skybound.art.EffectArt;
import View.skybound.art.Look;
import View.skybound.art.ThemeArt;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.EnumMap;
import java.util.Map;

/** The flat scenes of the store: a capture on the board, the sky of a winner, a board theme and a player's name. */
final class StoreScenes {

    /** Whose things are shown, and who gets captured. */
    static final PlayerColor OWN = PlayerColor.BLUE;
    private static final PlayerColor OTHER = PlayerColor.RED;
    /** The still picture shows a burst this far along, and a celebration after this many seconds. */
    private static final double BURST_STILL = 0.38;
    private static final double PARTY_STILL = 2.4;
    /** Seconds from one capture to the next, how long before it the piece jumps, and how long after it all stands. */
    private static final double ROUND = EffectArt.BURST + 1.9;
    private static final double JUMP = 0.35;
    private static final double AFTER = 0.7;

    private StoreScenes() {
    }

    /** The moment a scene begins with when it is chosen: shortly before the jump, or the start of the party. */
    static double beginning(StoreStage.Show show) {
        return switch (show) {
            case CAPTURE -> StoreStage.STILL - BURST_STILL * EffectArt.BURST - 2 * JUMP;
            case VICTORY -> StoreStage.STILL - PARTY_STILL;
            default -> StoreStage.STILL;
        };
    }

    /** Seconds since the last hit, from 0 to {@link #ROUND}. */
    static double sinceHit(double time) {
        return turn(time - StoreStage.STILL + BURST_STILL * EffectArt.BURST, ROUND);
    }

    /** Seconds since the celebration began; it starts again soon after its end. */
    static double sinceWin(double time) {
        return turn(time - StoreStage.STILL + PARTY_STILL, EffectArt.PARTY + 0.4);
    }

    private static double turn(double t, double length) {
        return t - Math.floor(t / length) * length;
    }

    /** A corner of a board: a piece jumps on the one in the middle, where another stands. */
    static void capture(GraphicsContext g, ArtKit art, ViewSettings s, String effect, double w, double h, double time) {
        window(g, art, w, h, () -> jump(g, art, s, effect, w, h, time));
    }

    private static void jump(GraphicsContext g, ArtKit art, ViewSettings s, String effect, double w, double h,
                             double time) {
        double cell = Math.min(w, h) / 2.7;
        double cx = w / 2;
        double cy = h / 2;
        boolean night = s.mode() == ArtKit.Mode.NIGHT;
        g.setFill(Color.web(night ? "#101C31" : "#B9C3D2"));
        g.fillRect(0, 0, w, h);
        int across = (int) Math.ceil(w / cell / 2);
        int down = (int) Math.ceil(h / cell / 2);
        for (int i = -across; i <= across; i++) {
            for (int j = -down; j <= down; j++) {
                square(g, cx + i * cell, cy + j * cell, cell, night);
            }
        }
        double since = sinceHit(time);
        boolean hit = since < EffectArt.BURST + AFTER;
        double way = hit ? 1 : Ease.clamp((since - (ROUND - JUMP)) / JUMP);
        double foot = cy + cell * 0.14;
        Map<PlayerColor, Look> before = new EnumMap<>(PlayerColor.class);
        for (PlayerColor c : PlayerColor.values()) {
            before.put(c, art.look(c));
        }
        art.setLooks(Map.of());
        try {
            if (!hit) {
                piece(g, art, OTHER, cx, foot, cell * 0.27, 0);
            }
            piece(g, art, OWN, cx - (1 - way) * cell, foot, cell * 0.27, Math.sin(way * Math.PI) * cell * 0.4);
        } finally {
            art.setLooks(before);
        }
        if (since < EffectArt.BURST) {
            EffectArt.burst(g, effect, art.palette().player(OWN), cx, cy, cell, since / EffectArt.BURST,
                    s.quality() == ArtKit.Quality.LOW);
        }
    }

    private static void piece(GraphicsContext g, ArtKit art, PlayerColor c, double x, double y, double r, double lift) {
        art.paintPiece(g, new ArtKit.PieceLook(c, x, y, r, lift, 0, 0, 0, false, 0));
    }

    /** A stone of the board, as the board itself has them. */
    private static void square(GraphicsContext g, double x, double y, double cell, boolean night) {
        double a = cell * 0.93;
        double round = cell * 0.25;
        g.setFill(Color.web("#061124", 0.25));
        g.fillRoundRect(x - a / 2, y - a / 2 + cell * 0.09, a, a, round, round);
        g.setFill(Color.web(night ? "#152339" : "#D8D3C7"));
        g.fillRoundRect(x - a / 2, y - a / 2 + cell * 0.05, a, a, round, round);
        g.setFill(Color.web(night ? "#364961" : "#FFFCF3"));
        g.fillRoundRect(x - a / 2, y - a / 2, a, a, round, round);
        g.setStroke(night ? Color.web("#8394AA") : Color.WHITE);
        g.setLineWidth(Math.max(1, cell / 40));
        g.strokeRoundRect(x - a / 2, y - a / 2, a, a, round, round);
    }

    /** A window onto the evening sky in which the celebration goes on. */
    static void sky(GraphicsContext g, ArtKit art, ViewSettings s, String effect, double w, double h, double time) {
        boolean night = s.mode() == ArtKit.Mode.NIGHT;
        window(g, art, w, h, () -> {
            g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web(night ? "#0A1530" : "#1D3B6E")),
                    new Stop(0.65, Color.web(night ? "#1B2F56" : "#5B82B8")),
                    new Stop(1, Color.web(night ? "#33486F" : "#C9B9B4"))));
            g.fillRect(0, 0, w, h);
            EffectArt.party(g, effect, art.palette().player(OWN), w, h, sinceWin(time),
                    s.quality() == ArtKit.Quality.LOW);
        });
    }

    /** A board theme; in a high place it keeps the shape of a board. */
    static void theme(GraphicsContext g, ArtKit art, String theme, double w, double h) {
        double high = Math.min(h, w);
        g.save();
        g.translate(0, (h - high) / 2);
        window(g, art, w, high, () -> ThemeArt.preview(g, theme, w, high));
        g.restore();
    }

    /** Draws inside round corners, with a thin gold edge. */
    private static void window(GraphicsContext g, ArtKit art, double w, double h, Runnable inside) {
        double r = Math.min(w, h) * 0.07;
        g.save();
        g.beginPath();
        g.moveTo(r, 0);
        g.arcTo(w, 0, w, h, r);
        g.arcTo(w, h, 0, h, r);
        g.arcTo(0, h, 0, 0, r);
        g.arcTo(0, 0, w, 0, r);
        g.closePath();
        g.clip();
        inside.run();
        g.restore();
        g.setStroke(art.palette().gold());
        g.setLineWidth(Math.max(1, Math.min(w, h) / 160));
        g.strokeRoundRect(1, 1, w - 2, h - 2, 2 * r, 2 * r);
    }

    /** A player's row as a game shows it, in a frame or with a title. */
    static final class Sample extends HBox {
        private final Label name;

        /** @param k the size of the interface */
        Sample(ArtKit art, StoreScreen.Card card, String player, double k) {
            name = Ui.plain(player, "h3");
            name.setMinWidth(0);
            name.setMaxWidth(130 * k);
            VBox text = new VBox(2 * k, name);
            text.setAlignment(Pos.CENTER_LEFT);
            Canvas sign = Ui.emblem(art, OWN, 30 * k);
            getChildren().addAll(sign, text);
            setAlignment(Pos.CENTER_LEFT);
            setSpacing(12 * k);
            if (card.kind() == StoreScreen.Kind.FRAME) {
                setPadding(new Insets(10 * k, 18 * k, 10 * k, 14 * k));
                setMinWidth(200 * k);
            }
            setMinHeight(USE_PREF_SIZE);
            if (card.kind() == StoreScreen.Kind.TITLE) {
                Node title = NamePlate.title(card.title());
                if (title != null) {
                    text.getChildren().add(title);
                }
            } else {
                NamePlate.frame(this, StoreShelf.word(card));
            }
        }

        void player(String player) {
            name.setText(player);
        }

        /** As large as fits into {@code w} by {@code h}, but at most {@code most} times its own size. */
        void fit(double w, double h, double most) {
            applyCss();
            double wide = Math.max(1, Math.max(minWidth(-1), prefWidth(-1)));
            double by = Math.min(most, Math.min(w / wide, h / Math.max(1, prefHeight(-1))));
            setScaleX(by);
            setScaleY(by);
        }
    }
}
