package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the player is told when history.csv can't be saved or read, and that the file is never changed then
 * (FR-42, NFR-04, NFR-08).
 */
@DisplayName("history.csv that can't be saved or read")
class HistoryFileProblemsTest {

    private static final String HEADER = String.join(",", HistoryRecord.HEADER);

    @TempDir
    Path dir;

    @Test
    @DisplayName("a read-only history.csv: the message says it couldn't be replaced, without a temporary file's path")
    void readOnlyFile() throws Exception {
        Path file = dir.resolve("history.csv");
        HistoryFile history = new HistoryFile(file);
        history.save(game("Mor"));
        Assumptions.assumeTrue(file.toFile().setReadOnly() && !Files.isWritable(file), "read-only files aren't supported here");
        try {
            byte[] before = Files.readAllBytes(file);
            HistoryException e = assertThrows(HistoryException.class, () -> history.save(game("Noy")));
            assertEquals("Couldn't save the game to the history file: history.csv couldn't be replaced (access was denied).",
                    e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(file), "the games already saved are kept");
            assertNoTemporaryFiles();
        } finally {
            file.toFile().setWritable(true);
        }
    }

    @Test
    @DisplayName("history.csv kept open by another program: the reason is in plain words, the file is kept")
    void fileKeptOpen() throws Exception {
        Path file = dir.resolve("history.csv");
        HistoryFile history = new HistoryFile(file);
        history.save(game("Mor"));
        byte[] before = Files.readAllBytes(file);
        try (FileInputStream held = new FileInputStream(file.toFile())) { // on Windows this blocks replacing it
            HistoryException e;
            try {
                history.save(game("Noy"));
                e = null;
            } catch (HistoryException failed) {
                e = failed;
            }
            Assumptions.assumeTrue(e != null, "this system lets an open file be replaced");
            assertTrue(e.getMessage().startsWith("Couldn't save the game to the history file: history.csv couldn't be replaced ("),
                    e.getMessage());
            assertFalse(e.getMessage().contains(".tmp") || e.getMessage().contains(dir.toString()), e.getMessage());
        }
        assertArrayEquals(before, Files.readAllBytes(file));
        assertNoTemporaryFiles();
    }

    @Test
    @DisplayName("the reason given for a file system error leaves out the file names it starts with")
    void plainReasons() {
        assertEquals("access was denied", CsvFileStore.reason(new AccessDeniedException("C:\\a\\x123.tmp", "C:\\a\\h.csv", null)));
        assertEquals("The process cannot access the file because it is being used by another process.",
                CsvFileStore.reason(new FileSystemException("C:\\a\\x123.tmp", "C:\\a\\h.csv",
                        "The process cannot access the file because it is being used by another process.\r\n")));
        assertEquals("There is not enough space on the disk",
                CsvFileStore.reason(new java.io.IOException("There is not enough space on the disk")));
        assertEquals("the system gave no reason", CsvFileStore.reason(new java.io.IOException()));
        assertEquals("a file it needed was missing", CsvFileStore.reason(new java.nio.file.NoSuchFileException("C:\\a\\h.csv")));
    }

    @Test
    @DisplayName("history.csv that isn't UTF-8: reading and saving say how to fix it, and the file is never changed")
    void notUtf8() throws Exception {
        Path file = dir.resolve("history.csv");
        byte[] ansi = (HEADER + "\r\n1,easy,01/12/2026;10:00:00,Ren\u00e9,Noy,,,00:05:00\r\n")
                .getBytes(java.nio.charset.Charset.forName("windows-1252"));
        Files.write(file, ansi);
        HistoryFile history = new HistoryFile(file);

        HistoryFile.Loaded loaded = history.load();
        assertTrue(loaded.records().isEmpty());
        assertEquals("The history file isn't saved as UTF-8 text, so it wasn't read. Open it in Excel, use Save As and "
                + "choose \"CSV UTF-8 (Comma delimited)\", keeping the name history.csv. The games already in it are kept.",
                loaded.error());

        HistoryException e = assertThrows(HistoryException.class, () -> history.save(game("Mor")));
        assertTrue(e.getMessage().startsWith("The history file isn't saved as UTF-8 text, so the game wasn't saved and "
                + "the file wasn't changed. Open it in Excel"), e.getMessage());
        assertArrayEquals(ansi, Files.readAllBytes(file), "the unreadable file is kept for fixing");
        assertFalse(Files.exists(dir.resolve("history.csv.bak")), "not even a backup was written");
        assertNoTemporaryFiles();
    }

    private static GameResult game(String winner) {
        return new GameResult(Difficulty.EASY, Instant.parse("2026-12-01T10:00:00Z"), Duration.ofMinutes(4),
                List.of(new Player(winner, PlayerColor.GREEN), new Player("Safa", PlayerColor.RED)));
    }

    private void assertNoTemporaryFiles() throws Exception {
        try (Stream<Path> files = Files.list(dir)) {
            List<String> left = files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".tmp")).toList();
            assertTrue(left.isEmpty(), "temporary files left: " + left);
        }
    }

    @Test
    @DisplayName("the History screen's message for a file that can't be read gives the reason, not the file's path")
    void loadMessageWithoutPath() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.createDirectories(file);
        String error = new HistoryFile(file).load().error();
        assertTrue(error.startsWith("Couldn't read the history file ("), error);
        assertFalse(error.contains(dir.toString()), error);
    }

    @Test
    @DisplayName("the question file keeps its own UTF-8 advice")
    void questionFileAdviceUnchanged() throws Exception {
        Path file = dir.resolve("questions.csv");
        Files.write(file, (String.join(",", QuestionBankFile.HEADER) + "\r\n1,easy,Caf\u00e9?,a,b,c,d,1\r\n")
                .getBytes(java.nio.charset.Charset.forName("windows-1252")));
        String error = new QuestionBankFile(file).load().error();
        assertEquals("The question file isn't saved as UTF-8 text, so it wasn't read. Save it as UTF-8: in Excel use "
                + "Save As and choose \"CSV UTF-8 (Comma delimited)\".", error);
        assertNull(new QuestionBankFile(dir.resolve("other.csv")).load().error());
    }
}
