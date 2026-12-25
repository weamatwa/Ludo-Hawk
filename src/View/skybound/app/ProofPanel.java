package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;

/**
 * The Proof on screen. Left: one square for every replay, filled when it was the same game. Right: how often every
 * number of steps came up, as bars, with a line where it should be. It shows the numbers it is given.
 */
public final class ProofPanel extends HBox {

    /** One outcome of the dice: its share so far and the share it should have, 0 to 1. */
    public record Bar(String name, double rolled, double expected) { }

    private static final int COLUMNS = 10;

    private final ArtKit art;
    private final boolean night;
    private final double scale;
    private final int games;
    private final Canvas squares;
    private final Canvas chart;
    private final Label count = Ui.label("", "h2");
    private final Label same = Ui.label("");
    private final Label facts = Ui.label("", "small", "muted");
    private final Label control = Ui.label("", "small", "muted");
    private final Label verdict = Ui.label("", "h3");
    private final Label numbers = Ui.label("", "small", "muted");
    private final Tooltip tip = new Tooltip();
    private List<Bar> bars = List.of();

    /** @param dice what is rolled, for example "Step die and Boost die" */
    public ProofPanel(ArtKit art, ViewSettings settings, int games, String dice) {
        this.art = art;
        this.night = settings.mode() == ArtKit.Mode.NIGHT;
        this.scale = settings.uiScale();
        this.games = games;
        double cell = 20 * scale;
        squares = new Canvas(cell * COLUMNS, cell * Math.ceil((double) games / COLUMNS));
        chart = new Canvas(370 * scale, squares.getHeight());
        tip.setShowDelay(Duration.millis(80));
        Tooltip.install(chart, tip);
        chart.setOnMouseMoved(e -> explain(e.getX()));

        VBox left = new VBox(8, Ui.label("One game, " + games + " times", "h3"), squares, count, same, facts,
                control);
        VBox right = new VBox(8, Ui.label(dice, "h3"), chart, legend(), verdict, numbers);
        for (Label l : List.of(facts, control, numbers)) {
            l.setWrapText(true);
            l.setMinHeight(36 * scale); // two lines from the start, so the sheet keeps its size
            l.setAlignment(Pos.TOP_LEFT);
        }
        left.setPrefWidth(236 * scale);
        left.setMinWidth(Region.USE_PREF_SIZE);
        setSpacing(40 * scale);
        getChildren().addAll(left, right);
        replays(0, 0, "", "");
        dice(List.of(), "", "");
    }

    private HBox legend() {
        Region bar = new Region();
        bar.setMinSize(11 * scale, 11 * scale);
        bar.setMaxSize(11 * scale, 11 * scale);
        bar.setStyle("-fx-background-color: " + Styles.rgb(barColor()) + "; -fx-background-radius: 2;");
        Region line = new Region();
        line.setMinSize(18 * scale, 2);
        line.setMaxSize(18 * scale, 2);
        line.setStyle("-fx-background-color: " + Styles.rgb(art.palette().text()) + ";");
        HBox box = new HBox(7, bar, Ui.label("rolled", "small", "muted"), Ui.label("  "), line,
                Ui.label("expected", "small", "muted"));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Dark enough on ivory, light enough on navy; not one of the players' colours. */
    private Color barColor() {
        return Color.web(night ? "#B98A35" : "#9A6A20");
    }

    /** Shows the replays so far. */
    public void replays(int done, int identical, String factsText, String controlText) {
        double cell = 20 * scale;
        double size = cell - 4;
        GraphicsContext g = squares.getGraphicsContext2D();
        g.clearRect(0, 0, squares.getWidth(), squares.getHeight());
        Color good = Color.web(night ? "#7FD6BD" : "#08765E");
        Color bad = Color.web(night ? "#F29BAD" : "#A43249");
        for (int i = 0; i < games; i++) {
            double x = i % COLUMNS * cell;
            double y = i / COLUMNS * cell;
            g.setFill(i >= done ? art.palette().mutedText().deriveColor(0, 1, 1, 0.22) : i < identical ? good : bad);
            g.fillRoundRect(x, y, size, size, 5, 5);
            if (i < done && i >= identical) { // a cross as well, so it reads without colour
                g.setStroke(Color.WHITE);
                g.setLineWidth(2);
                g.strokeLine(x + 4, y + 4, x + size - 4, y + size - 4);
                g.strokeLine(x + size - 4, y + 4, x + 4, y + size - 4);
            }
        }
        count.setText(identical + " of " + games);
        same.setText(done == games && identical < done ? (done - identical) + " were different" : "were the same game");
        facts.setText(factsText);
        control.setText(controlText);
    }

    /** Shows the dice so far. */
    public void dice(List<Bar> now, String verdictText, String numbersText) {
        bars = List.copyOf(now);
        verdict.setText(verdictText);
        numbers.setText(numbersText);
        double w = chart.getWidth();
        double bottom = chart.getHeight() - 34 * scale;
        double left = 38 * scale;
        GraphicsContext g = chart.getGraphicsContext2D();
        ArtKit.Palette p = art.palette();
        g.clearRect(0, 0, w, chart.getHeight());
        if (bars.isEmpty()) {
            return;
        }
        double most = bars.stream().mapToDouble(Bar::expected).max().orElse(1);
        double tick = most > 0.2 ? 0.1 : 0.05;
        double top = Math.ceil(most / tick + 0.2) * tick;
        g.setFont(p.ui(11 * scale));
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.RIGHT);
        g.setLineWidth(1);
        for (int i = 0; i * tick <= top + 1e-9; i++) {
            double y = Math.round(bottom - (bottom - 8) * i * tick / top) + 0.5;
            g.setStroke(p.mutedText().deriveColor(0, 1, 1, i == 0 ? 0.6 : 0.2));
            g.strokeLine(left, y, w, y);
            g.setFill(p.mutedText());
            g.fillText(Math.round(i * tick * 100) + "%", left - 6, y);
        }
        double slot = (w - left) / bars.size();
        double width = Math.min(24 * scale, slot * 0.62);
        g.setTextAlign(TextAlignment.CENTER);
        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            double x = left + slot * (i + 0.5);
            double high = (bottom - 8) * Math.min(1, b.rolled() / top);
            g.setFill(barColor());
            g.save();
            g.beginPath();
            g.rect(x - width / 2, 0, width, bottom);
            g.clip();
            g.fillRoundRect(x - width / 2, bottom - high, width, high + 8, 8, 8); // round only at the top
            g.restore();
            double y = bottom - (bottom - 8) * b.expected() / top;
            g.setStroke(p.text());
            g.setLineWidth(2);
            g.strokeLine(x - width / 2 - 3, y, x + width / 2 + 3, y);
            g.setFill(p.mutedText());
            g.fillText(b.name(), x, bottom + 11 * scale);
        }
        g.fillText("steps", (left + w) / 2, bottom + 27 * scale);
    }

    private void explain(double x) {
        double left = 38 * scale;
        int i = (int) ((x - left) / (chart.getWidth() - left) * bars.size());
        if (x < left || i >= bars.size()) {
            tip.hide();
            return;
        }
        Bar b = bars.get(i);
        tip.setText(String.format(Locale.ROOT, "%s steps: rolled %.2f%%, expected %.2f%%", b.name(), b.rolled() * 100,
                b.expected() * 100));
    }
}
