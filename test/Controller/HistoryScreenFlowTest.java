package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.GameSetup;
import Model.Game;
import Model.HistoryFile;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.TestKit;
import View.HistoryPanel;
import View.RoundButton;
import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The history screen inside the real app: the menu button, reading the same file games are saved to,
 * and every kind of file it can meet. History files live in a temp folder.
 */
public final class HistoryScreenFlowTest {

    private HistoryScreenFlowTest() {
    }

    public static void run() {
        section("history screen in the app");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("ludo-history-screen");
            missingFile(dir);
            templateFileAndNewGames(dir);
            brokenRows(dir);
            wrongHeader(dir);
            unreadablePath(dir);
        } catch (IOException e) {
            check(false, "temporary folder: " + e.getMessage());
        } finally {
            deleteAll(dir);
        }
    }

    private static void missingFile(Path dir) {
        Path file = dir.resolve("none").resolve("history.csv");
        AppController app = new AppController(new HistoryFile(file));
        clickMenu(app, "Game History");
        HistoryPanel p = app.historyPanel();
        check(app.isShowing(AppController.HISTORY), "the Game History button opens the history screen");
        check(p.getMessageTitle().equals("No games yet") && p.getNoticeText().isEmpty(), "no file yet: no games, no error");
        check(!Files.exists(file), "looking at the history doesn't create the file");
        click(p, "Back");
        check(app.isShowing(AppController.MENU), "Back returns to the main menu");
    }

    private static void templateFileAndNewGames(Path dir) throws IOException {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, Model.HistoryFileTest.TEMPLATE, StandardCharsets.UTF_8);
        AppController app = new AppController(new HistoryFile(file));
        clickMenu(app, "Game History");
        HistoryPanel p = app.historyPanel();
        check(p.isTableShown() && p.getRowCount() == 1, "the course template's game is listed");
        check(p.getCellText(0, 0).equals("1") && p.getCellText(0, 1).equals("Hard")
                && p.getCellText(0, 2).equals("19/10/2026  12:01:00") && p.getCellText(0, 3).equals("Mor")
                && p.getCellText(0, 6).equals("Muhammed") && p.getCellText(0, 7).equals("01:05:04"),
                "with every field from the file");

        playToTheEnd(app, "Weam", "Samir");
        String savedTo = app.resultsPanel().getSaveTooltip();
        clickMenu(app, "Game History");
        check(p.getRowCount() == 2 && p.getCellText(0, 0).equals("2") && p.getCellText(0, 3).equals("Weam"),
                "a game finished in this session shows up straight away, at the top");
        check(p.getLocationTooltip().equals(savedTo), "the screen reads the same file the game was saved to");
        check(p.getCountText().equals("2 games"), "2 games");

        AppController restarted = new AppController(new HistoryFile(file));
        clickMenu(restarted, "Game History");
        check(restarted.historyPanel().getRowCount() == 2, "after a restart the saved games are still listed");
        check(Files.readString(file, StandardCharsets.UTF_8).startsWith(Model.HistoryFileTest.TEMPLATE),
                "opening the history never changes the file");
    }

    private static void brokenRows(Path dir) throws IOException {
        Path file = dir.resolve("broken.csv");
        String text = Model.HistoryFileTest.TEMPLATE + "\r\n"
                + "2,easy,not a date,A,B,,,00:01:00\r\n"
                + "3,easy,12/11/2026;10:00:00,Noy,Mor,,,00:02:00\r\n"
                + "4,mystery,12/11/2026;10:00:00,A,B,,,00:01:00\r\n";
        Files.writeString(file, text, StandardCharsets.UTF_8);
        AppController app = new AppController(new HistoryFile(file));
        clickMenu(app, "Game History");
        HistoryPanel p = app.historyPanel();
        check(p.getRowCount() == 2 && p.getNoticeText().startsWith("2 rows"), "broken rows are skipped and counted, good ones listed");
        check(Files.readString(file, StandardCharsets.UTF_8).equals(text), "the file is left as it was (DATA-03)");
    }

    private static void wrongHeader(Path dir) throws IOException {
        Path file = dir.resolve("other.csv");
        Files.writeString(file, "id,level\r\n1,easy\r\n", StandardCharsets.UTF_8);
        AppController app = new AppController(new HistoryFile(file));
        clickMenu(app, "Game History");
        HistoryPanel p = app.historyPanel();
        check(!p.isTableShown() && p.getMessageTitle().equals("Couldn't open the history"), "a file with another header shows an error, no crash");
    }

    private static void unreadablePath(Path dir) throws IOException {
        Path folder = dir.resolve("folder.csv");
        Files.createDirectories(folder);
        AppController app = new AppController(new HistoryFile(folder));
        clickMenu(app, "Game History");
        check(app.historyPanel().getMessageTitle().equals("Couldn't open the history"), "a path that can't be read shows an error, no crash");
    }

    private static void playToTheEnd(AppController app, String winner, String other) {
        GameSetup setup = new GameSetup();
        setup.addPlayer(winner, PlayerColor.GREEN);
        setup.addPlayer(other, PlayerColor.YELLOW);
        Game game = setup.createGame();
        game.setStepDie(new TestKit.FixedDie(1));
        game.start();
        Player first = game.getPlayers().get(0);
        for (int i = 1; i <= 3; i++) {
            Piece p = first.getPiece(i);
            p.enterBoard();
            p.moveTo(56);
            p.reachHome();
        }
        first.getPiece(4).enterBoard();
        first.getPiece(4).moveTo(55);
        GameController gc = app.gameController();
        gc.setStepDelay(0);
        gc.start(game);
        gc.roll();
        gc.pieceChosen(first.getPiece(4));
        gc.afterPause();
        gc.stop();
    }

    private static void clickMenu(AppController app, String text) {
        click(app.menuPanel(), text);
    }

    private static void click(Container root, String text) {
        for (Component c : all(root)) {
            if (c instanceof RoundButton b && text.equals(b.getText())) {
                b.doClick();
                return;
            }
        }
        throw new IllegalStateException("no button " + text);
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

    private static void deleteAll(Path root) {
        if (root == null) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // temp folder, the OS will clean it
                }
            });
        } catch (IOException ignored) {
            // temp folder, the OS will clean it
        }
    }
}
