package Controller.skybound;

import Analysis.HuntReport;
import Controller.record.Recording;
import Model.GameResult;
import Model.Player;
import View.skybound.app.ChronicleView;
import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.art.ArtKit;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.TextAlignment;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Hunt Report after a game: the medals and the way into the Sky Chronicle, the race chart and every number behind
 * the "i", a share card saved as a
 * PNG, and the Hall of the Hawks across games. Stats go to their own file; history.csv keeps its format.
 */
final class HuntReportView {

    private final ArtKit art;
    private final Supplier<ViewSettings> settings;
    private final SkyboundShell shell;
    private final Path statsFile;
    private Consumer<Recording> onFork = r -> { };
    private BiConsumer<Recording, Runnable> onChronicle = (r, back) -> { };

    HuntReportView(ArtKit art, Supplier<ViewSettings> settings, SkyboundShell shell, Path statsFile) {
        this.art = art;
        this.settings = settings;
        this.shell = shell;
        this.statsFile = statsFile;
    }

    /** {@code handler} opens Fork in the Wind at the turning point of the game it is given. */
    void onFork(Consumer<Recording> handler) {
        onFork = handler;
    }

    /** {@code handler} opens the Sky Chronicle of the game it is given; the runnable comes back to the report. */
    void onChronicle(BiConsumer<Recording, Runnable> handler) {
        onChronicle = handler;
    }

    /** Adds the finished game to the stats file (one row per player). */
    void record(HuntReport report, GameResult result) {
        StringBuilder sb = new StringBuilder();
        try {
            if (!Files.exists(statsFile)) {
                sb.append("time,level,name,colour,place,captures,right,asked\n");
            }
            String when = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            for (HuntReport.Line l : report.lines().values()) {
                sb.append(when).append(',').append(result.difficulty().name()).append(',')
                        .append(l.name.replace(",", " ")).append(',').append(l.color.name()).append(',')
                        .append(l.place).append(',').append(l.captures).append(',').append(l.right).append(',')
                        .append(l.asked).append('\n');
            }
            Files.writeString(statsFile, sb.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Stats not saved: " + e.getMessage());
        }
    }

    /** The Hall of the Hawks: wins, games, captures and answer accuracy per name, best first. */
    Region hallTable() {
        Map<String, int[]> byName = new LinkedHashMap<>();
        try {
            if (Files.exists(statsFile)) {
                List<String> lines = Files.readAllLines(statsFile, StandardCharsets.UTF_8);
                for (String line : lines.subList(1, lines.size())) {
                    String[] f = line.split(",");
                    if (f.length < 8) {
                        continue;
                    }
                    int[] v = byName.computeIfAbsent(f[2], k -> new int[5]);
                    v[0]++;
                    if ("1".equals(f[4])) {
                        v[1]++;
                    }
                    v[2] += Integer.parseInt(f[5]);
                    v[3] += Integer.parseInt(f[6]);
                    v[4] += Integer.parseInt(f[7]);
                }
            }
        } catch (IOException | RuntimeException e) {
            return Ui.label("The stats file couldn't be read.", "muted");
        }
        if (byName.isEmpty()) {
            return Ui.label("No finished Skybound games yet.", "muted");
        }
        GridPane g = SkyboundApp.grid();
        String[] head = {"NAME", "WINS", "GAMES", "CAPTURES", "ANSWERS"};
        for (int i = 0; i < head.length; i++) {
            g.add(Ui.label(head[i], "caps"), i, 0);
        }
        int r = 1;
        for (Map.Entry<String, int[]> e : byName.entrySet().stream()
                .sorted((a, b) -> b.getValue()[1] != a.getValue()[1] ? b.getValue()[1] - a.getValue()[1]
                        : b.getValue()[2] - a.getValue()[2]).limit(10).toList()) {
            int[] v = e.getValue();
            g.add(Ui.auto(e.getKey()), 0, r);
            g.add(Ui.label(String.valueOf(v[1])), 1, r);
            g.add(Ui.label(String.valueOf(v[0]), "muted"), 2, r);
            g.add(Ui.label(String.valueOf(v[2]), "muted"), 3, r);
            g.add(Ui.label(v[4] == 0 ? "–" : v[3] + "/" + v[4], "muted"), 4, r);
            r++;
        }
        return g;
    }

    /** Shows the report sheet. */
    Region show(Recording recording, GameResult result, Runnable onClose) {
        HuntReport report = HuntReport.of(recording);
        double k = settings.get().uiScale();
        Canvas chart = new Canvas(620 * k, 230 * k);
        paintChart(chart.getGraphicsContext2D(), report, chart.getWidth(), chart.getHeight());

        GridPane medals = new GridPane();
        medals.setHgap(26 * k);
        medals.setVgap(18 * k);
        medals.setAlignment(Pos.CENTER);
        List<Label> reasons = new ArrayList<>();
        for (HuntReport.Award a : report.awards()) {
            int i = medals.getChildren().size();
            Label why = Ui.label(a.reason(), "small", "muted");
            reasons.add(why);
            HBox row = new HBox(14 * k, medal(a, 58 * k), new VBox(0, Ui.auto(a.player(), "h3"),
                    Ui.label(plain(a.title()), "muted"), why));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setMinWidth(285 * k);
            medals.add(row, i % 2, i / 2);
        }
        // the race and every number: behind the "i", or at once where the 3D race cannot be shown
        Runnable[] details = new Runnable[1];
        ScrollPane[] window = new ScrollPane[1];
        java.util.function.ToDoubleFunction<Boolean> room = o -> Math.min((o ? 400 : 305) * k, shell.getHeight() - 220);
        boolean[] open = {!ChronicleView.isSupported()};
        details[0] = () -> {
            chart.setVisible(open[0]);
            chart.setManaged(open[0]);
            reasons.forEach(r -> {
                r.setVisible(open[0]);
                r.setManaged(open[0]);
            });
        };
        details[0].run();
        HBox info = new HBox(Ui.icon(Ui.Icon.INFO, "Show the numbers", () -> {
            open[0] = !open[0];
            details[0].run();
            window[0].setPrefViewportHeight(room.applyAsDouble(open[0]));
        }));
        info.setAlignment(Pos.CENTER_RIGHT);
        VBox body = new VBox(18 * k, medals, chart);
        body.setPadding(new Insets(0));

        Region[] sheet = new Region[1];
        Label saved = Ui.label("", "small", "muted");
        var export = Ui.button("Save picture", "quiet", () -> {
            Path file = statsFile.resolveSibling("hawk_hunt_" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
                    .format(LocalDateTime.now()) + ".png");
            try {
                writePng(shareCard(report, result), file);
                saved.setText("Saved " + file.getFileName());
            } catch (IOException e) {
                saved.setText("Couldn't save: " + e.getMessage());
            }
        });
        Button chronicle = Ui.button("Watch the race in the sky", "primary", () -> {
            shell.closeSheet(sheet[0]);
            onChronicle.accept(recording, () -> show(recording, result, onClose));
        });
        Ui.tip(chronicle, "The Sky Chronicle: this race as ribbons in the sky, in 3D");
        chronicle.setMaxWidth(Double.MAX_VALUE);
        chronicle.setMinHeight(58 * k);
        chronicle.setVisible(ChronicleView.isSupported());
        chronicle.setManaged(chronicle.isVisible());
        saved.managedProperty().bind(saved.textProperty().isNotEmpty());
        body.getChildren().addAll(chronicle, info, saved);
        window[0] = SkyboundShell.scroll(body, room.applyAsDouble(open[0]));
        window[0].setMaxHeight(room.applyAsDouble(true));
        sheet[0] = shell.sheet("Hunt Report", window[0], export,
                Ui.button("What if?", "quiet", () -> {
                    shell.closeSheet(sheet[0]);
                    onFork.accept(recording);
                }),
                Ui.button("Close", "quiet", () -> {
                    shell.closeSheet(sheet[0]);
                    onClose.run();
                }));
        return sheet[0];
    }

    /** What a medal is for, in plain words. */
    private static String plain(String title) {
        return switch (title) {
            case "Sharpest Talon" -> "Most captures";
            case "Scholar of the Nest" -> "Best answers";
            case "Comeback Flight" -> "Best comeback";
            case "Lucky Feather" -> "Luckiest dice";
            default -> title;
        };
    }

    /** A gold medal on a ribbon in the player's colour, with the picture of what it is for. */
    private Canvas medal(HuntReport.Award a, double size) {
        Canvas c = new Canvas(size, size * 1.25);
        GraphicsContext g = c.getGraphicsContext2D();
        g.scale(size / 60, size / 60);
        Color own = art.palette().player(a.color());
        g.setFill(own);
        g.fillPolygon(new double[]{14, 28, 34, 22}, new double[]{0, 0, 30, 34}, 4);
        g.setFill(own.darker());
        g.fillPolygon(new double[]{46, 32, 26, 38}, new double[]{0, 0, 30, 34}, 4);
        g.setFill(Color.web("#8A5A17"));
        g.fillOval(8, 27, 44, 44);
        g.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE, new Stop(0, Color.web("#FFE9A8")),
                new Stop(.5, Color.web("#E9B949")), new Stop(1, Color.web("#B57A1E"))));
        g.fillOval(9.5, 27, 41, 41);
        g.setStroke(Color.web("#FFF3CF"));
        g.setLineWidth(1.2);
        g.strokeOval(13, 30.5, 34, 34);
        g.translate(30, 47.5);
        g.setStroke(Color.web("#4A2F0C"));
        g.setFill(Color.web("#4A2F0C"));
        g.setLineWidth(2.6);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        switch (a.title()) {
            case "Sharpest Talon" -> {
                for (int i = -1; i <= 1; i++) { // three claw marks
                    g.strokeArc(i * 7 - 9, -10, 14, 21, 300, 100, ArcType.OPEN);
                }
            }
            case "Scholar of the Nest" -> { // an open book
                g.strokePolyline(new double[]{0, -5, -11, -11, -5, 0, 5, 11, 11, 5, 0},
                        new double[]{-5, -8, -7, 6, 5, 8, 5, 6, -7, -8, -5}, 11);
                g.strokeLine(0, -5, 0, 8);
            }
            case "Comeback Flight" -> // up and over
                    g.strokePolyline(new double[]{-11, -4, 2, 10, 10, 10, 3}, new double[]{-2, 7, 2, -8, -1, -8, -8}, 7);
            default -> { // a feather
                g.rotate(35);
                g.fillOval(-4.5, -12, 9, 19);
                g.strokeLine(0, 3, 0, 12);
            }
        }
        return c;
    }

    /** The race: each player's share of the way home after every roll, and the turning point. */
    void paintChart(GraphicsContext g, HuntReport r, double w, double h) {
        ArtKit.Palette p = art.palette();
        double left = 34;
        double bottom = h - 22;
        double top = 10;
        double right = w - 10;
        g.setStroke(p.mutedText().deriveColor(0, 1, 1, 0.35));
        g.setLineWidth(1);
        g.setFont(p.ui(11));
        g.setFill(p.mutedText());
        g.setTextBaseline(VPos.CENTER);
        for (int i = 0; i <= 4; i++) {
            double y = bottom - (bottom - top) * i / 4.0;
            g.strokeLine(left, y, right, y);
            g.setTextAlign(TextAlignment.RIGHT);
            g.fillText(i * 25 + "%", left - 6, y);
        }
        int n = Math.max(2, r.rolls());
        if (r.turningPoint() > 0) {
            double x = left + (right - left) * r.turningPoint() / (n - 1.0);
            g.setStroke(p.gold());
            g.setLineWidth(1.5);
            g.setLineDashes(4, 4);
            g.strokeLine(x, top, x, bottom);
            g.setLineDashes((double[]) null);
            g.setFill(p.engraving());
            g.setTextAlign(TextAlignment.LEFT);
            g.fillText("turning point", x + 6, top + 8);
        }
        // end labels, kept at least 13 px apart so names never sit on each other
        java.util.List<HuntReport.Line> order = new java.util.ArrayList<>(r.lines().values());
        order.sort((a, b) -> Double.compare(last(b), last(a)));
        java.util.Map<HuntReport.Line, Double> labelY = new java.util.HashMap<>();
        double prev = -1e9;
        for (HuntReport.Line l : order) {
            double y = Math.max(top + 8, bottom - (bottom - top) * last(l) - 8);
            y = Math.max(y, prev + 13);
            labelY.put(l, y);
            prev = y;
        }
        for (HuntReport.Line l : r.lines().values()) {
            g.setStroke(p.player(l.color));
            g.setLineWidth(2.2);
            g.beginPath();
            for (int i = 0; i < l.progress.size(); i++) {
                double x = left + (right - left) * i / (n - 1.0);
                double y = bottom - (bottom - top) * l.progress.get(i);
                if (i == 0) {
                    g.moveTo(x, y);
                } else {
                    g.lineTo(x, y);
                }
            }
            g.stroke();
            if (!l.progress.isEmpty()) {
                // the name at the end of each line, so the chart reads without colour
                g.setFill(p.player(l.color));
                g.setTextAlign(TextAlignment.RIGHT);
                g.setFont(p.uiStrong(11));
                g.fillText(l.name, right - 4, labelY.get(l));
            }
        }
        g.setFont(p.ui(11));
        g.setFill(p.mutedText());
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("rolls", (left + right) / 2, h - 8);
    }

    private static double last(HuntReport.Line l) {
        return l.progress.isEmpty() ? 0 : l.progress.get(l.progress.size() - 1);
    }

    /** The share card: title, winner, chart and awards on a quiet ivory card. */
    WritableImage shareCard(HuntReport r, GameResult result) {
        double w = 1200;
        double h = 675;
        Canvas c = new Canvas(w, h);
        GraphicsContext g = c.getGraphicsContext2D();
        ArtKit.Palette p = art.palette();
        art.paintSky(g, w, h, new ArtKit.SkyState(12, 0, 0, 0, 0.6, -1));
        g.setFill(p.glass());
        g.fillRoundRect(40, 40, w - 80, h - 80, 36, 36);
        art.paintLogo(g, 190, 120, 240);
        Player winner = result.winner();
        g.setFill(p.text());
        g.setFont(p.display(46));
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
        g.fillText(winner.getName() + " takes the sky", 360, 120);
        g.setFont(p.ui(18));
        g.setFill(p.mutedText());
        g.fillText(result.difficulty().getCsvName() + "  ·  " + r.lines().size() + " players  ·  " + r.rolls()
                + " rolls", 362, 152);
        g.save();
        g.translate(80, 200);
        paintChart(g, r, 640, 380);
        g.restore();
        double y = 230;
        for (HuntReport.Award a : r.awards()) {
            art.paintEmblem(g, a.color(), 790, y - 6, 11);
            g.setFill(p.text());
            g.setFont(p.display(22));
            g.fillText(a.title(), 812, y);
            g.setFill(p.mutedText());
            g.setFont(p.ui(15));
            g.fillText(a.player() + "  ·  " + a.reason(), 812, y + 24);
            y += 78;
        }
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        return c.snapshot(sp, null);
    }

    /** Writes a JavaFX image as PNG without the Swing bridge module. */
    static void writePng(WritableImage img, Path file) throws IOException {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader pr = img.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, pr.getArgb(x, y));
            }
        }
        ImageIO.write(out, "png", file.toFile());
    }
}
