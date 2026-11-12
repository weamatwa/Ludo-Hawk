package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Difficulty;
import Model.Game;
import Model.GameSetup;
import Model.HistoryFile;
import Model.HistoryRecord;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.TestKit;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The whole saving path through the real app: AppController, GameController, ResultsPanel, HistoryController
 * and HistoryFile, nothing mocked. The history is a copy of the course template in a temp folder.
 */
public final class AppHistoryFlowTest {

    private AppHistoryFlowTest() {
    }

    public static void run() {
        section("finished game to history.csv through the app");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("ludo-app-history");
            Path file = dir.resolve("history.csv");
            Files.writeString(file, Model.HistoryFileTest.TEMPLATE, StandardCharsets.UTF_8);
            String before = Files.readString(file, StandardCharsets.UTF_8);

            AppController app = new AppController(new HistoryFile(file));
            Game first = playToTheEnd(app, "Weam", "Samir");
            check(first.isOver() && app.isShowingResults(), "the results screen opens when the game ends");
            String status = app.resultsPanel().getSaveStatus();
            check(status.startsWith("Saved to history as game 2"), "it says the game was saved as game 2: " + status);
            check(status.contains(dir.getFileName().toString()), "and names the folder the file is in");
            check(file.toAbsolutePath().toString().equals(app.resultsPanel().getSaveTooltip()), "with the full path on hover");

            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            check(lines.size() == 3, "the file has the header, the template's game and one new game");
            check(Files.readString(file, StandardCharsets.UTF_8).startsWith(before), "the template's text is kept as is");
            HistoryRecord row = HistoryRecord.parse(Model.Csv.split(lines.get(2)));
            check(row != null && row.gameId() == 2 && row.difficulty() == Difficulty.EASY, "the new row is game 2, easy");
            check(row != null && row.names().equals(List.of("Weam", "Samir", "", "")), "with the places as on the results screen");
            LocalDateTime end = LocalDateTime.ofInstant(first.getEndTime(), ZoneId.systemDefault()).withNano(0);
            check(row != null && row.timestamp().equals(end), "the time is when the game ended");
            check(row != null && row.duration().equals(Duration.ofSeconds(first.getElapsed().getSeconds())), "the game time matches the clock");

            app.gameController().afterPause();
            check(Files.readAllLines(file, StandardCharsets.UTF_8).size() == 3, "showing the end again doesn't add a second row");

            AppController restarted = new AppController(new HistoryFile(file));
            Game second = playToTheEnd(restarted, "Fawzi", "Mohammed");
            check(second.isOver() && restarted.resultsPanel().getSaveStatus().startsWith("Saved to history as game 3"),
                    "after a restart the next game is saved as game 3");
            HistoryFile.Loaded loaded = new HistoryFile(file).load();
            check(loaded.ok() && loaded.skippedRows() == 0 && loaded.records().size() == 3, "all three games read back after a restart");
            check(loaded.records().get(1).names().get(0).equals("Weam") && loaded.records().get(2).names().get(0).equals("Fawzi"),
                    "the first saved game is still there, not overwritten");
        } catch (IOException e) {
            check(false, "temporary folder: " + e.getMessage());
        } finally {
            deleteAll(dir);
        }
    }

    /** Starts a 2 player game through the app's controller, one roll from the end, and plays that roll. */
    private static Game playToTheEnd(AppController app, String winner, String other) {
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
            p.moveTo(57);
            p.reachHome();
        }
        first.getPiece(4).enterBoard();
        first.getPiece(4).moveTo(56);

        GameController gc = app.gameController();
        gc.setStepDelay(0);
        gc.start(game);
        gc.roll();
        gc.pieceChosen(first.getPiece(4));
        gc.afterPause();
        gc.stop();
        return game;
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
