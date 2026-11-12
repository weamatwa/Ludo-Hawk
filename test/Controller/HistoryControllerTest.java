package Controller;

import static Model.TestKit.check;
import static Model.TestKit.section;

import Model.Difficulty;
import Model.GameResult;
import Model.HistoryFile;
import Model.Player;
import Model.PlayerColor;
import View.ResultsPanel;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Saving finished games from the app: once per game, with a message for the results screen. */
public final class HistoryControllerTest {

    private HistoryControllerTest() {
    }

    public static void run() {
        section("saving games from the app");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("ludo-history-ctrl");
            Path file = dir.resolve("history.csv");
            HistoryController c = new HistoryController(new HistoryFile(file, ZoneOffset.UTC));

            GameResult first = result("Mor", "Safa");
            HistoryController.Saved s1 = c.save(first);
            check(s1.ok() && s1.message().startsWith("Saved to history as game 1"), "a finished game is saved and the message says which game");
            String where = dir.getFileName() + java.io.File.separator + "history.csv";
            check(s1.message().endsWith("(" + where + ")"), "the message names the folder and file it went into");
            check(s1.file().equals(file.toAbsolutePath().toString()), "and carries the full path");
            HistoryController.Saved again = c.save(first);
            check(again.ok() && lines(file) == 2, "the same game asked twice is still one row");
            HistoryController.Saved s2 = c.save(result("Noy", "Mor", "Safa"));
            check(s2.message().startsWith("Saved to history as game 2") && lines(file) == 3, "the next game is added below it");

            HistoryController.Saved none = c.save(null);
            check(!none.ok() && lines(file) == 3, "nothing is saved for a game that didn't finish");

            Path folder = dir.resolve("not-a-file.csv");
            Files.createDirectories(folder);
            HistoryController broken = new HistoryController(new HistoryFile(folder, ZoneOffset.UTC));
            HistoryController.Saved failed = broken.save(result("A", "B"));
            check(!failed.ok() && !failed.message().isBlank(), "a file that can't be written gives a message instead of a crash");

            ResultsPanel panel = new ResultsPanel();
            panel.showResult(first, "00:01:00");
            panel.setSaveStatus(s1.message(), s1.ok(), s1.file());
            check(panel.getSaveStatus().equals(s1.message()), "the results screen shows the save message");
            check(file.toAbsolutePath().toString().equals(panel.getSaveTooltip()), "with the full path when the mouse is over it");
            panel.showResult(first, "00:01:00");
            check(panel.getSaveStatus().isBlank(), "showing a result clears the old message first");
        } catch (IOException e) {
            check(false, "temporary folder: " + e.getMessage());
        } finally {
            deleteAll(dir);
        }
    }

    private static int lines(Path file) throws IOException {
        return Files.readAllLines(file, StandardCharsets.UTF_8).size();
    }

    private static GameResult result(String... names) {
        List<Player> standings = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            Player p = new Player(names[i], PlayerColor.values()[i]);
            p.setPlace(i + 1);
            standings.add(p);
        }
        return new GameResult(Difficulty.EASY, Instant.parse("2026-11-12T10:00:00Z"), Duration.ofSeconds(60), standings);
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
