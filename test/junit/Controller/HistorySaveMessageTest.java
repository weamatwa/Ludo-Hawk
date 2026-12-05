package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Difficulty;
import Model.GameResult;
import Model.HistoryFile;
import Model.Player;
import Model.PlayerColor;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The message on the results screen when a game couldn't be saved: what went wrong and what to do (FR-42, NFR-08). */
@DisplayName("Message of a failed history save")
class HistorySaveMessageTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("the file couldn't be read or written: the usual causes are named as possibilities, then Retry")
    void fileProblem() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.createDirectories(file); // a folder where the file should be: it can't be read or replaced
        HistoryController.Saved saved = new HistoryController(new HistoryFile(file)).save(game());
        assertFalse(saved.ok());
        assertTrue(saved.message().startsWith("Couldn't read the history file before saving ("), saved.message());
        assertTrue(saved.message().endsWith(" If history.csv is open in another program, such as Excel, close it there. "
                + "Check that history.csv and history.csv.bak aren't read-only, then press Retry."),
                saved.message());
        assertFalse(saved.message().contains(dir.toString()), "no paths in the message: " + saved.message());
    }

    @Test
    @DisplayName("history.csv isn't UTF-8: how to fix it, then Retry, without the Excel-or-read-only guess")
    void notUtf8() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.write(file, (String.join(",", Model.HistoryRecord.HEADER) + "\r\n1,easy,01/12/2026;10:00:00,René,Noy,,,00:05:00\r\n")
                .getBytes(Charset.forName("windows-1252")));
        HistoryController.Saved saved = new HistoryController(new HistoryFile(file)).save(game());
        assertFalse(saved.ok());
        assertTrue(saved.message().contains("isn't saved as UTF-8 text")
                && saved.message().endsWith("After saving it that way, press Retry."),
                saved.message());
        assertFalse(saved.message().contains("read-only"), saved.message());
    }

    @Test
    @DisplayName("the lock file or folder can't be written: only the folder advice, no guess about Excel")
    void folderProblemKeepsItsOwnAdvice() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.createDirectories(dir.resolve("history.csv.lock")); // the lock file can't be opened
        HistoryController.Saved saved = new HistoryController(new HistoryFile(file)).save(game());
        assertFalse(saved.ok());
        assertTrue(saved.message().startsWith("Couldn't save the game to the history file: "), saved.message());
        assertFalse(saved.message().contains("Excel"), "one piece of advice, not two: " + saved.message());
    }

    @Test
    @DisplayName("another copy of the game is saving: its own message is kept, with nothing added")
    void lockedByAnotherSave() throws Exception {
        Path file = dir.resolve("history.csv");
        try (FileChannel channel = FileChannel.open(dir.resolve("history.csv.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE);
                FileLock held = channel.lock()) {
            HistoryController.Saved saved = new HistoryController(new HistoryFile(file)).save(game());
            assertFalse(saved.ok());
            assertEquals("Couldn't save the game to the history file: it is locked by another save. Try again.",
                    saved.message());
        }
    }

    private static GameResult game() {
        return new GameResult(Difficulty.EASY, Instant.parse("2026-12-01T10:00:00Z"), Duration.ofMinutes(4),
                List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)));
    }
}
