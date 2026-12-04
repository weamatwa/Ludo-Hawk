package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** CR-8: a second writer must wait for the first writer to finish its change (FR-40, FR-46, NFR-04). */
class CsvWriteLockTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("a locked history reports the wait limit and gives the next id only after release")
    void historyWaitsForTheWriter() throws Exception {
        Path path = dir.resolve(HistoryFile.FILE_NAME);
        GameResult result = new GameResult(Difficulty.EASY, Instant.EPOCH, Duration.ofMinutes(2),
                List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED)));
        HistoryRecord first = new HistoryFile(path, ZoneOffset.UTC).save(result);
        HistoryFile other = new HistoryFile(path, ZoneOffset.UTC);
        byte[] before = Files.readAllBytes(path);
        try (FileChannel channel = FileChannel.open(dir.resolve("history.csv.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); FileLock held = channel.lock()) {
            HistoryException e = assertTimeoutPreemptively(Duration.ofSeconds(5),
                    () -> assertThrows(HistoryException.class, () -> other.save(result)));
            assertTrue(e.getMessage().contains("locked by another save"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path));
        }
        HistoryRecord second = other.save(result);
        assertEquals(first.gameId() + 1, second.gameId());
        assertEquals(List.of(first, second), other.load().records());
    }

    @Test
    @DisplayName("a locked question bank leaves the old question in place until the writer finishes")
    void questionEditWaitsForTheWriter() throws Exception {
        Path path = dir.resolve(QuestionBankFile.FILE_NAME);
        QuestionBankFile bank = new QuestionBankFile(path);
        bank.createIfMissing(BuiltInQuestions.all());
        Question shown = bank.load().records().get(0);
        Question edited = Question.draft("Changed question?", shown.level(), shown.answers(), shown.correctAnswer());
        byte[] before = Files.readAllBytes(path);
        try (FileChannel channel = FileChannel.open(dir.resolve("questions.csv.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); FileLock held = channel.lock()) {
            QuestionBankException e = assertTimeoutPreemptively(Duration.ofSeconds(5),
                    () -> assertThrows(QuestionBankException.class, () -> bank.update(shown, edited, false)));
            assertTrue(e.getMessage().contains("locked by another save"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path));
        }
        assertEquals(edited.withId(shown.id()), bank.update(shown, edited, false));
        assertEquals(edited.withId(shown.id()), bank.load().records().get(0));
    }
}
