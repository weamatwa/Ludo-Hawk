package Controller.skybound;

import Model.HistoryFile;
import Model.HistoryRecord;
import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The game history, read from history.csv with the model's own reader (newest first), and the Hall of the Hawks from
 * the separate Skybound stats file. history.csv is only read here, never written.
 */
final class HistorySheet {

    private HistorySheet() {
    }

    static void show(SkyboundShell shell, Path historyPath, HuntReportView hall) {
        HistoryFile file = new HistoryFile(historyPath);
        HistoryFile.Loaded loaded = file.load();
        VBox body = new VBox(14);
        GridPane g = SkyboundApp.grid();
        String[] head = {"GAME", "LEVEL", "DATE", "PLAYERS (BY PLACE)", "TIME"};
        for (int i = 0; i < head.length; i++) {
            g.add(Ui.label(head[i], "caps"), i, 0);
        }
        List<HistoryRecord> records = new ArrayList<>(loaded.records());
        records.sort((a, b) -> Integer.compare(b.gameId(), a.gameId()));
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm");
        int r = 1;
        for (HistoryRecord rec : records) {
            g.add(Ui.label("#" + rec.gameId()), 0, r);
            g.add(Ui.label(rec.difficulty().getCsvName(), "muted"), 1, r);
            g.add(Ui.label(rec.timestamp().format(f), "muted"), 2, r);
            Label names = Ui.label(String.join("  ·  ", rec.names()));
            names.setWrapText(true);
            g.add(names, 3, r);
            g.add(Ui.label(HistoryRecord.formatDuration(rec.duration()), "muted"), 4, r);
            r++;
        }
        if (records.isEmpty()) {
            body.getChildren().add(Ui.label(loaded.error() != null ? loaded.error() : "No games yet.", "muted"));
        } else {
            body.getChildren().add(g);
        }
        if (loaded.skippedRows() > 0) {
            body.getChildren().add(Ui.label(loaded.skippedRows() + " damaged rows were skipped; the file was left "
                    + "as it is.", "small", "muted"));
        }
        body.getChildren().addAll(Ui.label("Hall of the Hawks", "h3"), hall.hallTable());
        Region[] s = new Region[1];
        s[0] = shell.sheet("History", SkyboundShell.scroll(body, 460), Ui.button("Close", "primary",
                () -> shell.closeSheet(s[0])));
    }
}
