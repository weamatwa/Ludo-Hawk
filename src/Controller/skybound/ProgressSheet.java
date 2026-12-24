package Controller.skybound;

import Analysis.progress.CourseTopic;
import Analysis.progress.Logbook;
import Analysis.progress.Trophy;
import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** One player's right answers by course topic, a way to practise the weakest one, and the trophies. */
final class ProgressSheet {

    private ProgressSheet() {
    }

    /**
     * @param bank the topics the question file has
     * @param practise starts a practice round for a player on a topic
     */
    static void show(SkyboundShell shell, ViewSettings settings, Logbook book, Set<CourseTopic> bank, String player,
                     BiConsumer<String, CourseTopic> practise) {
        Region[] sheet = new Region[1];
        Button close = Ui.button("Close", "quiet", () -> shell.closeSheet(sheet[0]));
        List<String> names = book.names();
        if (names.isEmpty()) {
            Label none = Ui.label("Nothing here yet. Play a game: every question you answer counts for its course "
                    + "topic, and a finished game can bring a trophy.", "muted");
            none.setWrapText(true);
            sheet[0] = shell.sheet("Progress", none, close);
            return;
        }
        String name = player != null ? player : names.get(0);
        double k = settings.uiScale();
        VBox body = new VBox(14);
        if (names.size() > 1) {
            FlowPane who = new FlowPane(8, 8);
            for (String n : names) {
                who.getChildren().add(Ui.button(n, n.equalsIgnoreCase(name) ? "primary" : "quiet", () -> {
                    shell.closeSheet(sheet[0]);
                    show(shell, settings, book, bank, n, practise);
                }));
            }
            body.getChildren().add(who);
        }

        Logbook.Score all = book.total(name);
        CourseTopic weakest = book.weakest(name);
        Label sum = Ui.label(all.total() == 0 ? "No questions answered yet."
                : all.right() + " of " + all.total() + " answers right"
                + (weakest == null ? "" : ". Weakest: " + weakest.title() + "."), "muted");
        sum.setWrapText(true);
        body.getChildren().add(sum);
        if (all.total() > 0) {
            GridPane g = SkyboundApp.grid();
            int row = 0;
            for (CourseTopic t : CourseTopic.values()) {
                Logbook.Score s = book.topic(name, t);
                if (s.total() == 0 && !bank.contains(t)) {
                    continue;
                }
                g.add(Ui.label(t.title(), s.total() == 0 ? "muted" : "body"), 0, row);
                g.add(bar(s, 220 * k, 10 * k), 1, row);
                g.add(Ui.label(s.total() == 0 ? "not asked yet" : s.right() + " of " + s.total(), "small", "muted"),
                        2, row++);
            }
            body.getChildren().add(g);
        }

        Set<Trophy> won = book.trophies(name);
        body.getChildren().add(Ui.label("Trophies  ·  " + won.size() + " of " + Trophy.values().length, "h3"));
        GridPane shelf = new GridPane();
        shelf.setHgap(26 * k);
        shelf.setVgap(10);
        int i = 0;
        for (Trophy t : Trophy.values()) {
            boolean has = won.contains(t);
            Label title = Ui.label(t.title());
            title.setStyle(has ? "-fx-font-weight: bold;" : "");
            VBox words = new VBox(1, title, Ui.label(t.how(), "small", "muted"));
            Region item = SkyboundApp.row(cup(has, 26 * k), words);
            item.setOpacity(has ? 1 : 0.55);
            shelf.add(item, i % 2, i / 2);
            i++;
        }
        body.getChildren().add(shelf);

        List<Button> actions = new ArrayList<>(List.of(close));
        if (weakest != null) {
            actions.add(Ui.button("Practise " + weakest.title(), "primary", () -> {
                shell.closeSheet(sheet[0]);
                practise.accept(name, weakest);
            }));
        }
        sheet[0] = shell.sheet("Progress  ·  " + name, SkyboundShell.scroll(body, Math.min(480 * k,
                shell.getHeight() - 220)), actions.toArray(Button[]::new));
    }

    private static Canvas bar(Logbook.Score s, double w, double h) {
        Canvas c = new Canvas(w, h);
        var g = c.getGraphicsContext2D();
        g.setFill(Color.gray(0.5, 0.25));
        g.fillRoundRect(0, 0, w, h, h, h);
        if (s.right() > 0) {
            g.setFill(s.share() >= 0.75 ? Color.web("#2F9E7E") : s.share() >= 0.5 ? Color.web("#D9A441")
                    : Color.web("#C9566B"));
            g.fillRoundRect(0, 0, Math.max(h, w * s.share()), h, h, h);
        }
        return c;
    }

    /** A small cup: gold when it is won, an outline while it isn't. */
    private static Canvas cup(boolean won, double size) {
        Canvas c = new Canvas(size, size);
        var g = c.getGraphicsContext2D();
        g.scale(size / 24, size / 24);
        g.setLineWidth(1.6);
        g.setStroke(won ? Color.web("#A87A1F") : Color.gray(0.5, 0.8));
        g.setFill(won ? Color.web("#E9BE57") : Color.TRANSPARENT);
        g.strokeOval(2.5, 4.5, 7, 7);
        g.strokeOval(14.5, 4.5, 7, 7);
        g.beginPath();
        g.moveTo(6, 3);
        g.lineTo(18, 3);
        g.bezierCurveTo(18, 11, 15.5, 14, 12, 14.5);
        g.bezierCurveTo(8.5, 14, 6, 11, 6, 3);
        g.closePath();
        g.fill();
        g.stroke();
        g.strokeLine(12, 14.5, 12, 18.5);
        g.fillRoundRect(7.5, 18.5, 9, 3, 1.5, 1.5);
        g.strokeRoundRect(7.5, 18.5, 9, 3, 1.5, 1.5);
        return c;
    }
}
