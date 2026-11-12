package View;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Difficulty;
import Model.HistoryRecord;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;

/** The history screen on its own: what each row shows, order, sorting, messages and layout. */
public final class HistoryScreenTest {

    private HistoryScreenTest() {
    }

    public static void run() {
        section("history screen");
        rowsShowEveryField();
        newestGameFirst();
        sortingByColumns();
        countText();
        emptyHistory();
        skippedRowsNotice();
        errorHidesTheTable();
        showingAgainReplacesEverything();
        thousandGamesAreQuick();
        int[][] sizes = {{1000, 700}, {1366, 768}, {1920, 1080}, {900, 650}};
        for (int[] s : sizes) {
            fits(s[0], s[1]);
        }
    }

    private static void rowsShowEveryField() {
        HistoryPanel p = panel(sample());
        int row = rowOf(p, "2");
        check(p.getCellText(row, 1).equals("Easy"), "level");
        check(p.getCellText(row, 2).equals("12/11/2026  15:08:58"), "date and time when the game ended");
        check(p.getCellText(row, 3).equals("Weam") && p.getCellText(row, 4).equals("Samir"), "1st and 2nd place");
        check(p.getCellText(row, 5).isEmpty() && p.getCellText(row, 6).isEmpty(), "3rd and 4th are blank in a 2 player game");
        check(p.getCellText(row, 7).equals("00:25:34"), "game time as HH:MM:SS");
        int four = rowOf(p, "1");
        check(p.getCellText(four, 1).equals("Hard") && p.getCellText(four, 6).equals("Muhammed"), "a 4 player game fills every place");
    }

    private static void newestGameFirst() {
        HistoryPanel p = panel(sample());
        check(p.getCellText(0, 0).equals("4") && p.getCellText(3, 0).equals("1"), "the newest game is at the top");
    }

    private static void sortingByColumns() {
        HistoryPanel p = panel(sample());
        p.sortBy(7, true);
        check(p.getCellText(0, 7).equals("00:25:34") && p.getCellText(3, 7).equals("01:05:04"), "sorting by game time puts the shortest first");
        p.sortBy(2, true);
        check(p.getCellText(0, 0).equals("1"), "sorting by date puts the oldest first");
        p.sortBy(0, true);
        check(p.getCellText(0, 0).equals("1") && p.getCellText(3, 0).equals("4"), "game numbers sort as numbers");
    }

    private static void countText() {
        check(panel(sample()).getCountText().equals("4 games"), "the number of games is shown");
        check(panel(sample().subList(0, 1)).getCountText().equals("1 game"), "one game reads \"1 game\"");
    }

    private static void emptyHistory() {
        HistoryPanel p = new HistoryPanel();
        p.showHistory(List.of(), 0, null, "Ludo\\history.csv", "C:\\Ludo\\history.csv");
        check(!p.isTableShown() && p.getMessageTitle().equals("No games yet"), "no games: a friendly message instead of an empty table");
        check(p.getCountText().equals("0 games"), "and 0 games");
        check(p.getLocationText().equals("Ludo\\history.csv") && p.getLocationTooltip().equals("C:\\Ludo\\history.csv"),
                "the file it looked in is shown, full path on hover");
    }

    private static void skippedRowsNotice() {
        HistoryPanel p = new HistoryPanel();
        p.showHistory(sample(), 1, null, "x", "x");
        check(p.getNoticeText().equals("1 row in the file couldn't be read and isn't shown."), "one broken row is mentioned");
        p.showHistory(sample(), 3, null, "x", "x");
        check(p.getNoticeText().startsWith("3 rows"), "several broken rows are counted");
        check(p.isTableShown() && p.getRowCount() == 4, "the good games are still listed");
        p.showHistory(sample(), 0, null, "x", "x");
        check(p.getNoticeText().isEmpty(), "no notice when every row was read");
    }

    private static void errorHidesTheTable() {
        HistoryPanel p = new HistoryPanel();
        p.showHistory(sample(), 0, "The history file's first line isn't the expected header, so it wasn't read.", "x", "x");
        check(!p.isTableShown() && p.getMessageTitle().equals("Couldn't open the history"), "a file that can't be read shows an error");
        check(p.getRowCount() == 0, "and no rows");
    }

    private static void showingAgainReplacesEverything() {
        HistoryPanel p = new HistoryPanel();
        p.showHistory(List.of(), 0, "broken", "x", "x");
        p.showHistory(sample(), 0, null, "x", "x");
        check(p.isTableShown() && p.getRowCount() == 4 && p.getMessageTitle().isEmpty(), "opening again after an error shows the games");
        p.sortBy(7, true);
        p.showHistory(sample(), 0, null, "x", "x");
        check(p.getCellText(0, 0).equals("4"), "and goes back to newest first");
    }

    private static void thousandGamesAreQuick() {
        List<HistoryRecord> many = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            many.add(new HistoryRecord(i, Difficulty.EASY, LocalDateTime.of(2026, 11, 1, 10, 0).plusMinutes(i),
                    List.of("A" + i, "B" + i), Duration.ofSeconds(i)));
        }
        HistoryPanel p = new HistoryPanel();
        long start = System.nanoTime();
        p.showHistory(many, 0, null, "x", "x");
        p.setSize(1366, 768);
        layoutAll(p);
        long ms = (System.nanoTime() - start) / 1_000_000;
        check(p.getRowCount() == 1000 && ms < 2000, "1,000 games show in under 2 seconds (NFR-03): " + ms + " ms");
    }

    private static void fits(int w, int h) {
        HistoryPanel p = panel(sample());
        p.setSize(w, h);
        layoutAll(p);
        Rectangle window = new Rectangle(0, 0, w, h);
        boolean inside = true;
        for (Component c : all(p)) {
            if (!c.isVisible() || c.getWidth() == 0 || c.getHeight() == 0 || c.getParent() instanceof javax.swing.JViewport) {
                continue;
            }
            Point at = SwingUtilities.convertPoint(c.getParent(), c.getLocation(), p);
            if (!window.contains(new Rectangle(at.x, at.y, c.getWidth(), c.getHeight()))) {
                inside = false;
            }
        }
        check(inside, "everything fits in the window (" + w + "x" + h + ")");
    }

    private static int rowOf(HistoryPanel p, String id) {
        for (int i = 0; i < p.getRowCount(); i++) {
            if (p.getCellText(i, 0).equals(id)) {
                return i;
            }
        }
        throw new IllegalStateException("no game " + id);
    }

    private static HistoryPanel panel(List<HistoryRecord> records) {
        HistoryPanel p = new HistoryPanel();
        p.showHistory(records, 0, null, "Ludo\\history.csv", "C:\\Ludo\\history.csv");
        return p;
    }

    static List<HistoryRecord> sample() {
        return List.of(
                new HistoryRecord(1, Difficulty.HARD, LocalDateTime.of(2026, 10, 19, 12, 1), List.of("Mor", "Noy", "Safa", "Muhammed"), Duration.ofSeconds(3904)),
                new HistoryRecord(2, Difficulty.EASY, LocalDateTime.of(2026, 11, 12, 15, 8, 58), List.of("Weam", "Samir"), Duration.ofSeconds(1534)),
                new HistoryRecord(3, Difficulty.EASY, LocalDateTime.of(2026, 11, 12, 15, 40, 2), List.of("Fawzi", "Mohammed", "Weam"), Duration.ofSeconds(2101)),
                new HistoryRecord(4, Difficulty.EASY, LocalDateTime.of(2026, 11, 12, 16, 22, 41), List.of("Samir", "Weam", "Fawzi", "Mohammed"), Duration.ofSeconds(2877)));
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }

    private static List<Component> all(Container root) {
        List<Component> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            found.add(c);
            if (c instanceof Container k) {
                found.addAll(all(k));
            }
        }
        return found;
    }
}
