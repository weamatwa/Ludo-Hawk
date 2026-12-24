package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Fork in the Wind beside the board: one row for each thing the player could have done, with a bar that settles while
 * the futures are flown and then one word: better, the same or worse. The numbers are behind the "i". It shows what it is told and reports the row that was picked.
 */
public final class ForkPanel extends VBox {

    /** One option: its letter on the board, what it does, and whether it is what really happened. */
    public record Row(String letter, String text, boolean played) { }

    /** One option's numbers, 0 to 1. {@code clear}: the difference to the real choice is more than luck. */
    public record Chance(double chance, double margin, double gain, boolean clear) { }

    private static final class Line {
        Button button;
        final Label number = Ui.label("", "h3");
        final Label detail = Ui.label("", "small", "muted");
        final Region fill = new Region();
        double shown;
        double target;
        Runnable fit = () -> { };
    }

    private final Color color;
    private final double scale;
    private final List<Row> rows;
    private final List<Line> lines = new ArrayList<>();
    private final Label verdict = Ui.label("Looking ahead…", "h3");
    private final Label status = Ui.label("", "small", "muted");
    private final Button fly;
    private int selected = -1;
    private boolean explained;
    private IntConsumer onSelect = i -> { };

    /**
     * @param situation what had just happened, for example "Noa rolled 4"
     * @param question what the numbers are, for example "Noa's chance to win"
     */
    public ForkPanel(ArtKit art, ViewSettings settings, Color color, String situation, String question,
                     List<Row> rows, Runnable onFly, Runnable onBefore, Runnable onNext, Runnable onClose) {
        this.color = color;
        this.scale = settings.uiScale();
        this.rows = List.copyOf(rows);
        getStyleClass().add("glass");
        setSpacing(9 * scale);
        setPadding(new Insets(16, 18, 14, 18));

        Label title = Ui.label(situation, "h3");
        title.setWrapText(true);
        Label ask = Ui.label(question, "small", "muted");
        ask.setWrapText(true);
        ask.setMinHeight(Region.USE_PREF_SIZE);
        title.setMinHeight(Region.USE_PREF_SIZE);
        VBox list = new VBox(6 * scale);
        for (int i = 0; i < rows.size(); i++) {
            list.getChildren().add(row(i));
        }
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(60 * scale);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        verdict.setWrapText(true);
        verdict.setMinHeight(Region.USE_PREF_SIZE);
        status.setWrapText(true);
        status.setMinHeight(Region.USE_PREF_SIZE);
        fly = Ui.button("Watch", "primary", onFly);
        fly.setMaxWidth(Double.MAX_VALUE);
        fly.setMinHeight(Region.USE_PREF_SIZE);
        title.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(title, Priority.ALWAYS);
        HBox head = new HBox(0, title, Ui.icon(Ui.Icon.LEFT, "Earlier choice", onBefore),
                Ui.icon(Ui.Icon.RIGHT, "Later choice", onNext), Ui.icon(Ui.Icon.CLOSE, "Close", onClose));
        head.setAlignment(Pos.CENTER_LEFT);
        head.setMinHeight(Region.USE_PREF_SIZE);
        verdict.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(verdict, Priority.ALWAYS);
        HBox answer = new HBox(4, verdict, Ui.icon(Ui.Icon.INFO, "How sure is this?", () -> explain(!explained)));
        answer.setAlignment(Pos.CENTER_LEFT);
        answer.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(head, ask, scroll, answer, status, fly);
        explain(false);
    }

    private Button row(int i) {
        Row r = rows.get(i);
        Line line = new Line();
        Label letter = Ui.label(r.letter(), "h3");
        letter.setMinWidth(18 * scale);
        Label text = Ui.label(r.text());
        text.setWrapText(true);
        HBox.setHgrow(text, Priority.ALWAYS);
        text.setMaxWidth(Double.MAX_VALUE);
        line.number.setMinWidth(66 * scale); // kept from the start, so the text's room doesn't change
        line.number.setAlignment(Pos.CENTER_RIGHT);
        text.setMinHeight(Region.USE_PREF_SIZE);
        HBox top = new HBox(8 * scale, letter, text, line.number);
        top.setAlignment(Pos.CENTER_LEFT);

        Region track = new Region();
        track.setStyle("-fx-background-color: rgba(128,128,128,0.25); -fx-background-radius: 3;");
        line.fill.setStyle("-fx-background-color: " + Styles.rgb(color) + "; -fx-background-radius: 3;");
        Pane bar = new Pane(track, line.fill) {
            @Override
            protected void layoutChildren() {
                track.resizeRelocate(0, 0, getWidth(), getHeight());
                line.fill.resizeRelocate(0, 0, getWidth() * line.shown, getHeight());
            }
        };
        bar.setMinHeight(6 * scale);
        bar.setPrefHeight(6 * scale);
        Label badge = Ui.label("played", "badge");
        badge.setMinWidth(Region.USE_PREF_SIZE);
        VBox box = new VBox(4 * scale, top, bar, line.detail);

        Button b = Ui.button("", "answer", () -> select(i));
        b.setGraphic(box);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.setAccessibleText(r.letter() + ": " + r.text());
        b.setMaxWidth(Double.MAX_VALUE);
        b.setPadding(new Insets(7 * scale, 12, 7 * scale, 12));
        // a button doesn't ask its graphic how high it is at the width it gets, so wrapped text needs telling
        line.fit = () -> {
            double w = b.getWidth() - 26;
            if (r.played()) {
                // beside the text, or under it where the panel is narrow
                top.getChildren().remove(badge);
                box.getChildren().remove(badge);
                if (w > 230 * scale) {
                    top.getChildren().add(2, badge);
                } else {
                    box.getChildren().add(1, badge);
                }
            }
            double h = Math.ceil(box.prefHeight(w) + 14 * scale + 2);
            box.setPrefWidth(w);
            b.setMinHeight(h);
            b.setPrefHeight(h);
        };
        b.widthProperty().addListener((o, was, is) -> line.fit.run());
        b.setPrefHeight(48 * scale);
        line.button = b;
        lines.add(line);
        return b;
    }

    /** Shows or hides the small print: margins, differences and where the numbers come from. */
    private void explain(boolean on) {
        explained = on;
        status.setVisible(on);
        status.setManaged(on);
        for (Line line : lines) {
            line.detail.setVisible(on);
            line.detail.setManaged(on);
            if (line.button.getWidth() > 0) {
                line.fit.run();
            }
        }
    }

    /** Told which row is picked, by the player or by {@link #select}. */
    public void onSelect(IntConsumer handler) {
        onSelect = handler;
    }

    public void select(int i) {
        if (i == selected) {
            return;
        }
        selected = i;
        for (int k = 0; k < lines.size(); k++) {
            lines.get(k).button.getStyleClass().remove("on");
        }
        lines.get(i).button.getStyleClass().add("on");
        fly.setText(rows.get(i).played() ? "Go on" : "Watch " + rows.get(i).letter());
        onSelect.accept(i);
    }

    public int selected() {
        return selected;
    }

    /**
     * New numbers, one for each row. The bars move there in {@link #tick}; the word (Better, Same, Worse) comes when
     * the numbers are {@code settled}.
     */
    public void setChances(List<Chance> chances, boolean settled) {
        for (int i = 0; i < lines.size(); i++) {
            Chance c = chances.get(i);
            Line line = lines.get(i);
            line.target = c.chance();
            line.number.setText(settled ? word(rows.get(i), c) : "");
            String margin = "≈ " + Math.round(c.chance() * 100) + "%  ·  ± " + Math.max(1, Math.round(c.margin() * 100));
            long points = Math.round(c.gain() * 100);
            line.detail.setText(rows.get(i).played() ? margin + " points"
                    : c.clear() && points != 0 ? (points > 0 ? "+" : "−") + Math.abs(points) + " points  ·  " + margin
                    : "too close to call  ·  " + margin);
        }
    }

    /** What a choice would have done, in one word. */
    static String word(Row row, Chance c) {
        return row.played() ? "" : !c.clear() || Math.round(c.gain() * 100) == 0 ? "Same"
                : c.gain() > 0 ? "Better" : "Worse";
    }

    public void setVerdict(String text) {
        verdict.setText(text);
    }

    public void setStatus(String text) {
        status.setText(text);
    }

    /** Moves the bars toward their numbers. */
    public void tick(double dt, boolean still) {
        for (Line line : lines) {
            double next = still ? line.target : Ease.approach(line.shown, line.target, dt, 0.25);
            if (Math.abs(next - line.shown) > 1e-4) {
                line.shown = next;
                line.fill.getParent().requestLayout();
            }
        }
    }
}
