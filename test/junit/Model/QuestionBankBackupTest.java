package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.12 Stage B: the backup questions.csv.bak when questions.csv is read-only. A failed save used to copy the
 * read-only flag onto the backup (Windows keeps file attributes on a copy), so every later save failed at the backup
 * step, even after questions.csv was made writable again. Read-only files block a save only on systems that enforce
 * the flag on rename (Windows); elsewhere those parts are skipped.
 */
class QuestionBankBackupTest {

    @TempDir
    Path dir;

    private Path csv;
    private Path bak;

    private QuestionBankFile bank() throws Exception {
        csv = dir.resolve(QuestionBankFile.FILE_NAME);
        bak = dir.resolve(QuestionBankFile.FILE_NAME + ".bak");
        QuestionBankFile file = new QuestionBankFile(csv);
        assertTrue(file.createIfMissing(BuiltInQuestions.all()));
        return file;
    }

    @AfterEach
    void writableAgain() {
        for (Path p : new Path[] {csv, bak}) {
            if (p != null) {
                p.toFile().setWritable(true);
            }
        }
    }

    private static Question edited(Question q, String text) {
        return Question.draft(text, q.level(), q.answers(), q.correctAnswer());
    }

    private List<String> files() throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    private static void makeReadOnly(Path p) {
        Assumptions.assumeTrue(p.toFile().setReadOnly() && !Files.isWritable(p), "read-only files aren't supported here");
    }

    @Test
    @DisplayName("a save keeps the previous file as .bak, as a normal file, and leaves no temporary file")
    void normalSave() throws Exception {
        QuestionBankFile file = bank();
        byte[] v0 = Files.readAllBytes(csv);
        file.update(BuiltInQuestions.all().get(0), edited(BuiltInQuestions.all().get(0), "First edit?"), false);
        assertArrayEquals(v0, Files.readAllBytes(bak), "the backup is the file as it was before the save");
        assertTrue(Files.isWritable(bak));
        assertEquals("First edit?", file.load().records().get(0).text());
        assertEquals(List.of("questions.csv", "questions.csv.bak", "questions.csv.lock"), files());
    }

    @Test
    @DisplayName("a read-only questions.csv refuses the save; once it is writable again, saving works and .bak is right")
    void readOnlySourceThenWritable() throws Exception {
        QuestionBankFile file = bank();
        Question q1 = BuiltInQuestions.all().get(0);
        Question first = file.update(q1, edited(q1, "First edit?"), false);
        byte[] v1 = Files.readAllBytes(csv);

        makeReadOnly(csv);
        Question q2 = file.load().records().get(1);
        assertThrows(QuestionBankException.class, () -> file.update(q2, edited(q2, "Refused edit?"), false));
        assertArrayEquals(v1, Files.readAllBytes(csv), "the question file is untouched");
        assertTrue(Files.isWritable(bak), "the backup didn't take the read-only flag of questions.csv");
        assertEquals(List.of("questions.csv", "questions.csv.bak", "questions.csv.lock"), files(), "no temporary file is left");

        assertTrue(csv.toFile().setWritable(true));
        file.update(q2, edited(q2, "Edit after the fix?"), false);
        List<Question> now = file.load().records();
        assertEquals(first, now.get(0));
        assertEquals("Edit after the fix?", now.get(1).text());
        assertArrayEquals(v1, Files.readAllBytes(bak), "the backup is the version before this save");
        assertEquals(List.of("questions.csv", "questions.csv.bak", "questions.csv.lock"), files());
    }

    @Test
    @DisplayName("a read-only .bak is never overwritten or made writable: the save is refused and names the backup")
    void readOnlyBackupKept() throws Exception {
        QuestionBankFile file = bank();
        Question q1 = BuiltInQuestions.all().get(0);
        file.update(q1, edited(q1, "First edit?"), false);
        byte[] v1 = Files.readAllBytes(csv);
        byte[] v0 = Files.readAllBytes(bak);

        makeReadOnly(bak);
        Question q2 = file.load().records().get(1);
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> file.update(q2, edited(q2, "Refused edit?"), false));
        assertTrue(e.getMessage().contains("questions.csv.bak"), e.getMessage());
        assertArrayEquals(v1, Files.readAllBytes(csv), "the question file is untouched");
        assertArrayEquals(v0, Files.readAllBytes(bak), "the backup is untouched");
        assertFalse(Files.isWritable(bak), "the backup's read-only flag is left as the user set it");
        assertEquals(List.of("questions.csv", "questions.csv.bak", "questions.csv.lock"), files(), "no temporary file is left");

        assertTrue(bak.toFile().setWritable(true));
        file.update(q2, edited(q2, "Edit after the fix?"), false);
        assertEquals("Edit after the fix?", file.load().records().get(1).text());
        assertArrayEquals(v1, Files.readAllBytes(bak));
    }
}
