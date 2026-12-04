package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** CR-9: calls to the same file object may come from background tasks (FR-40, NFR-04). */
class FileBackgroundTest {

    @Test
    @DisplayName("a timed-out save on the same object cannot change the game another thread is saving")
    void sameHistoryFileKeepsEachGameSeparate(@TempDir Path dir) throws Exception {
        CountDownLatch assigningId = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        HistoryFile history = new HistoryFile(dir.resolve(HistoryFile.FILE_NAME), ZoneOffset.UTC) {
            @Override
            protected HistoryRecord withId(HistoryRecord record, int id) {
                assigningId.countDown();
                try {
                    assertTrue(resume.await(10, TimeUnit.SECONDS), "the other save did not finish");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(e);
                }
                return super.withId(record, id);
            }
        };
        try (var worker = Executors.newSingleThreadExecutor()) {
            var firstSave = worker.submit(() -> history.save(result("First")));
            try {
                assertTrue(assigningId.await(5, TimeUnit.SECONDS), "the first writer reached id assignment");
                HistoryException e = assertThrows(HistoryException.class, () -> history.save(result("Second")));
                assertTrue(e.getMessage().contains("locked by another save"), e.getMessage());
                assertEquals(List.of(), history.load().records(), "the reader sees the file before the write");
            } finally {
                resume.countDown();
            }
            HistoryRecord saved = firstSave.get(5, TimeUnit.SECONDS);
            assertEquals(List.of("First", "Other", "", ""), saved.names());
            assertEquals(List.of(saved), history.load().records());
        }
    }

    private static GameResult result(String winner) {
        return new GameResult(Difficulty.EASY, Instant.EPOCH, Duration.ofMinutes(2),
                List.of(new Player(winner, PlayerColor.GREEN), new Player("Other", PlayerColor.RED)));
    }
}
