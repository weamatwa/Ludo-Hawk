package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Text that starts with an apostrophe in a questions or history file. The protection against spreadsheet formulas
 * (CR-7) adds an apostrophe when writing and removes it when reading, so text in single quotes that was typed into an
 * older file, like the Java char literal '-', must not lose its first apostrophe.
 */
@DisplayName("Leading apostrophes in the data files (CR-7)")
class SpreadsheetApostropheTest {

    private static final String HEADER = String.join(",", QuestionBankFile.HEADER);

    @TempDir
    Path dir;

    @Test
    @DisplayName("char literals typed into an older questions.csv are read exactly as typed")
    void olderCharLiteralsKeepTheirApostrophes() throws Exception {
        Path file = dir.resolve("questions.csv");
        Files.writeString(file, HEADER + "\r\n"
                + "1,easy,Which char literal is the minus sign?,'-','+','=','@',1\r\n"
                + "2,easy,Which char literal is two characters long?,'==','-5','@x,-'0',1\r\n"
                + "3,easy,Which line compares chars?,'=' == c,'-' is minus,'+' and '-' differ,x,1\r\n", StandardCharsets.UTF_8);
        CsvFileStore.Rows<Question> rows = new QuestionBankFile(file).load();
        assertNull(rows.error());
        assertEquals(List.of("'-'", "'+'", "'='", "'@'"), rows.records().get(0).answers());
        assertEquals(List.of("'=='", "'-5'", "@x", "-'0'"), rows.records().get(1).answers(),
                "'@x has no closing apostrophe, so it is read as a protected @x; -'0' has no protection to remove");
        assertEquals(List.of("'=' == c", "'-' is minus", "'+' and '-' differ", "x"), rows.records().get(2).answers(),
                "text that starts with a char literal is read as typed");
    }

    @Test
    @DisplayName("everything the game writes reads back exactly, and no written field starts like a formula")
    void newTextReadsBackExactly() throws Exception {
        Path file = dir.resolve("questions.csv");
        QuestionBankFile bank = new QuestionBankFile(file);
        List<String> texts = List.of("-5", "=1+1", "+44", "@Override", "'-'", "''-'", "'=x", "'abc", "'",
                "-It doesn't compile", "'+' == c", "=SUM(A1)'s total", "plain text");
        for (int i = 0; i < texts.size(); i += 4) {
            List<String> answers = List.of(at(texts, i), at(texts, i + 1), at(texts, i + 2), at(texts, i + 3));
            bank.add(Question.draft("Question " + i, Difficulty.EASY, answers, 0));
        }
        List<String> readBack = bank.load().records().stream().flatMap(q -> q.answers().stream()).toList();
        for (String text : texts) {
            assertTrue(readBack.contains(text), "read back as written: " + text + " in " + readBack);
        }
        for (Csv.Row row : Csv.rows(Files.readString(file, StandardCharsets.UTF_8), true)) {
            if (row.fields() == null || row.fields().size() != QuestionBankFile.HEADER.size()) {
                continue; // the empty line after the last row
            }
            for (String field : row.fields().subList(2, 7)) {
                assertFalse(!field.isEmpty() && "=+-@\t\r".indexOf(field.charAt(0)) >= 0,
                        "a spreadsheet would read this as a formula: " + field);
            }
        }
    }

    @Test
    @DisplayName("text the file can't keep exactly is refused with a clear message, and the file stays as it was")
    void textThatWouldChangeIsRefused() throws Exception {
        Path file = dir.resolve("questions.csv");
        QuestionBankFile bank = new QuestionBankFile(file);
        bank.add(Question.draft("Which is fine?", Difficulty.EASY, List.of("a", "b", "c", "d"), 0));
        byte[] before = Files.readAllBytes(file);

        QuestionBankException e = assertThrows(QuestionBankException.class, () -> bank.add(
                Question.draft("What is -'0' in Java?", Difficulty.EASY, List.of("-'0'", "-48", "0", "48"), 1)));
        assertTrue(e.getMessage().contains("\"-'0'\" starts with - and has an apostrophe right after it or at its end"),
                e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file), "nothing was written");

        Question shown = bank.load().records().get(0);
        QuestionBankException edit = assertThrows(QuestionBankException.class, () -> bank.update(shown,
                Question.draft("=x'", Difficulty.EASY, List.of("a", "b", "c", "d"), 0), false));
        assertTrue(edit.getMessage().contains("can't keep exactly"), edit.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file), "nothing was changed");
    }

    @Test
    @DisplayName("an older row the file can't keep exactly is named by its question id when another question is edited")
    void olderRowIsNamed() throws Exception {
        Path file = dir.resolve("questions.csv");
        Files.writeString(file, HEADER + "\r\n"
                + "1,easy,Older question?,-1',a,b,c,1\r\n"
                + "2,easy,Second question?,a,b,c,d,1\r\n", StandardCharsets.UTF_8);
        QuestionBankFile bank = new QuestionBankFile(file);
        byte[] before = Files.readAllBytes(file);
        Question second = bank.load().records().get(1);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> bank.update(second,
                Question.draft("Second question, changed?", Difficulty.EASY, List.of("a", "b", "c", "d"), 0), false));
        assertTrue(e.getMessage().contains("question 1: \"-1'\" starts with -"), e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file), "nothing was changed");
    }

    @Test
    @DisplayName("a tab or line break at the start is named in the message, not printed")
    void invisibleSignsAreNamed() throws Exception {
        QuestionBankFile bank = new QuestionBankFile(dir.resolve("questions.csv"));
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> bank.add(
                Question.draft("Which?", Difficulty.EASY, List.of("\tx'", "b", "c", "d"), 0)));
        assertTrue(e.getMessage().contains("starts with a tab and"), e.getMessage());
    }

    @Test
    @DisplayName("every short text: keepsExactly matches the real round trip, and nothing is written unprotected")
    void everyShortText() {
        char[] letters = {'\'', '-', '=', 'a', ' '};
        List<String> texts = new java.util.ArrayList<>(List.of(""));
        for (int length = 1, from = 0; length <= 5; length++) {
            int to = texts.size();
            for (int i = from; i < to; i++) {
                for (char c : letters) {
                    texts.add(texts.get(i) + c);
                }
            }
            from = to;
        }
        for (String text : texts) {
            String written = CsvFileStore.escapeSpreadsheetText(text);
            assertEquals(CsvFileStore.unescapeSpreadsheetText(written).equals(text), CsvFileStore.keepsExactly(text), text);
            assertFalse(!written.isEmpty() && "=+-@\t\r".indexOf(written.charAt(0)) >= 0, "unprotected: " + written);
        }
    }

    @Test
    @DisplayName("a protected value typed by hand, like '+44, is still read without its protection")
    void handProtectedValues() {
        assertEquals("+44", CsvFileStore.unescapeSpreadsheetText("'+44"));
        assertEquals("=x", CsvFileStore.unescapeSpreadsheetText("'=x"));
        assertEquals("-", CsvFileStore.unescapeSpreadsheetText("'-"));
        assertEquals("'=x", CsvFileStore.unescapeSpreadsheetText("''=x"));
        assertEquals("'-'", CsvFileStore.unescapeSpreadsheetText("''-'"));
        assertEquals("'-'", CsvFileStore.unescapeSpreadsheetText("'-'"));
    }

    @Test
    @DisplayName("history names: a quoted name in an older file is kept; names the game writes read back exactly")
    void historyNames() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, String.join(",", HistoryRecord.HEADER) + "\r\n"
                + "1,easy,01/12/2026;10:00:00,'-','=x,Noy,,00:05:00\r\n", StandardCharsets.UTF_8);
        HistoryFile history = new HistoryFile(file);
        assertEquals(List.of("'-'", "=x", "Noy", ""), history.load().records().get(0).names());

        Player first = new Player("-Ari", PlayerColor.GREEN);
        Player second = new Player("'=Noy'", PlayerColor.YELLOW);
        history.save(new GameResult(Difficulty.EASY, java.time.Instant.parse("2026-12-01T10:00:00Z"),
                java.time.Duration.ofMinutes(3), List.of(first, second)));
        assertEquals(List.of("-Ari", "'=Noy'", "", ""), history.load().records().get(1).names());
    }

    private static String at(List<String> texts, int i) {
        return i < texts.size() ? texts.get(i) : "filler " + i;
    }
}
