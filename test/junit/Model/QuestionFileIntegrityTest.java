package Model;

import static Model.QuestionTest.ANSWERS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.6 review fixes: a broken question file must never cost a valid question without anyone being told.
 * B1: rewriting the bank never drops rows it couldn't read, unless asked to by name.
 * B2: stray or unclosed quotes never let one row swallow the rows after it.
 */
@DisplayName("Question file integrity (review findings B1, B2)")
class QuestionFileIntegrityTest {

    private static final String HEADER = "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\r\n";

    @TempDir
    Path dir;

    private Path path() {
        return dir.resolve(QuestionBankFile.FILE_NAME);
    }

    private QuestionBankFile file() {
        return new QuestionBankFile(path());
    }

    private void write(String rows) throws IOException {
        Files.writeString(path(), HEADER + rows, StandardCharsets.UTF_8);
    }

    private static String row(int id, String text) {
        return id + ",easy," + text + ",a,b,c,d,1\r\n";
    }

    private static List<Integer> ids(CsvFileStore.Rows<Question> rows) {
        return rows.records().stream().map(Question::id).toList();
    }

    @Nested
    @DisplayName("B1: saving the bank never drops a row it couldn't read")
    class SafeRewrite {

        /** Line 3 has correct answer 5, line 4 a misspelt level. Lines 2 and 5 are good. */
        private void fileWithBrokenRows() throws IOException {
            write(row(1, "Good one?") + "2,easy,Typo in the answer?,a,b,c,d,5\r\n" + "3,meduim,Misspelt level?,a,b,c,d,1\r\n"
                    + "4,hard,Also good?,a,b,c,d,2\r\n");
        }

        @Test
        @DisplayName("broken rows stop a normal save, the message names their lines, and the file stays byte for byte")
        void brokenRowsStopTheSave() throws Exception {
            fileWithBrokenRows();
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> loaded = f.load();
            assertEquals(List.of(1, 4), ids(loaded));
            assertEquals(List.of(3, 4), loaded.skippedLines());
            List<Question> edited = new ArrayList<>(loaded.records());
            edited.set(0, new Question(1, "Good one, edited?", Difficulty.EASY, ANSWERS, 0));

            QuestionBankException e = assertThrows(QuestionBankException.class, () -> f.saveAll(edited));
            assertEquals("The question file wasn't changed: 2 rows (lines 3, 4) couldn't be read. "
                    + "Fix them in the file, or drop them on purpose first.", e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path()));
            assertFalse(Files.exists(dir.resolve("questions.csv.bak")), "nothing was written, so no backup either");
            assertFalse(Files.exists(dir.resolve("questions.csv.dropped.txt")));
        }

        @Test
        @DisplayName("a second row with an id already used stops a normal save as well")
        void duplicateIdStopsTheSave() throws Exception {
            write(row(4, "First four?") + row(4, "Second four?") + row(5, "Five?"));
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> f.saveAll(f.load().records()));
            assertTrue(e.getMessage().contains("1 row (line 3) couldn't be read. Fix it in the file"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path()));
        }

        @Test
        @DisplayName("trying again and again never wears the file down")
        void repeatedSavesLoseNothing() throws Exception {
            fileWithBrokenRows();
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            for (int attempt = 0; attempt < 5; attempt++) {
                assertThrows(QuestionBankException.class, () -> f.saveAll(f.load().records()));
                assertArrayEquals(before, Files.readAllBytes(path()), "attempt " + attempt);
            }
            assertEquals(List.of(3, 4), f.load().skippedLines());
        }

        @Test
        @DisplayName("dropping broken rows must be asked for by name, keeps them in a file, and leaves the backup")
        void droppingIsExplicitAndKept() throws Exception {
            fileWithBrokenRows();
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            List<Question> good = f.load().records();

            f.saveAllDroppingUnreadableRows(good);

            CsvFileStore.Rows<Question> after = f.load();
            assertEquals(good, after.records());
            assertEquals(0, after.skippedRows());
            assertArrayEquals(before, Files.readAllBytes(dir.resolve("questions.csv.bak")));
            String dropped = Files.readString(dir.resolve("questions.csv.dropped.txt"), StandardCharsets.UTF_8);
            assertTrue(dropped.contains("2,easy,Typo in the answer?,a,b,c,d,5\r\n"), dropped);
            assertTrue(dropped.contains("3,meduim,Misspelt level?,a,b,c,d,1\r\n"), dropped);

            f.saveAll(after.records());
            assertEquals(good, f.load().records(), "a clean file saves normally again");

            Files.writeString(path(), Files.readString(path(), StandardCharsets.UTF_8) + "9,easy,Another typo?,a,b,c,d,7\r\n",
                    StandardCharsets.UTF_8);
            f.saveAllDroppingUnreadableRows(f.load().records());
            String both = Files.readString(dir.resolve("questions.csv.dropped.txt"), StandardCharsets.UTF_8);
            assertTrue(both.contains("Typo in the answer?") && both.contains("Another typo?"), "the dropped file is only added to");
        }

        @Test
        @DisplayName("a file that can't be read safely is refused even when dropping rows")
        void ambiguousFileIsNeverRewritten() throws Exception {
            write(row(1, "Good one?") + "\"2\",\"easy\",\"Open quote?,a,b,c,d,1\r\n3,easy,Size 5\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n"
                    + row(4, "Four?"));
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            QuestionBankException e = assertThrows(QuestionBankException.class,
                    () -> f.saveAllDroppingUnreadableRows(List.of(QuestionTest.question(1, Difficulty.EASY))));
            assertTrue(e.getMessage().startsWith("The question file wasn't changed. The question file couldn't be read safely"),
                    e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path()));
        }
    }

    @Nested
    @DisplayName("B2: quotes never let one row swallow the rows after it")
    class Quotes {

        @Test
        @DisplayName("a quote inside plain text is just a character")
        void bareQuoteInText() throws IOException {
            write(row(1, "Good one?") + row(2, "How long is 5\" in cm?") + row(3, "Third?"));
            CsvFileStore.Rows<Question> rows = file().load();
            assertEquals(List.of(1, 2, 3), ids(rows));
            assertEquals("How long is 5\" in cm?", rows.records().get(1).text());
            assertEquals(0, rows.skippedRows());
        }

        @Test
        @DisplayName("review case B6: two rows with stray quotes, valid rows between them, all five questions kept")
        void caseB6() throws IOException {
            write(row(1, "Good one?") + row(2, "A 5\" pipe?") + row(3, "Third?") + row(4, "A 6\" pipe?") + "5,medium,Fifth?,a,b,c,d,3\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertEquals(List.of(1, 2, 3, 4, 5), ids(rows));
            assertEquals("A 5\" pipe?", rows.records().get(1).text());
            assertEquals("Third?", rows.records().get(2).text(), "row 3 isn't swallowed by row 2");
        }

        @Test
        @DisplayName("hundreds of rows with stray quotes are all read")
        void hundredsOfStrayQuotes() throws IOException {
            StringBuilder rows = new StringBuilder();
            for (int id = 1; id <= 300; id++) {
                rows.append(row(id, "Is a " + id + "\" pipe long?"));
            }
            write(rows.toString());
            CsvFileStore.Rows<Question> read = file().load();
            assertEquals(IntStream.rangeClosed(1, 300).boxed().toList(), ids(read));
            assertEquals(0, read.skippedRows());
        }

        @Test
        @DisplayName("review case D13: 300 rows with a quote left open are each reported, none hidden in another")
        void caseD13() throws IOException {
            StringBuilder rows = new StringBuilder();
            for (int id = 1; id <= 300; id++) {
                rows.append(id).append(",easy,\"Q").append(id).append("?,a,b,c,d,1\r\n");
            }
            write(rows.toString());
            CsvFileStore.Rows<Question> read = file().load();
            assertTrue(read.records().isEmpty(), "none of them is a valid question");
            assertEquals(IntStream.rangeClosed(2, 301).boxed().toList(), read.skippedLines(), "every row is accounted for");
        }

        @Test
        @DisplayName("two malformed rows between valid rows: the valid ones are kept and each bad one is reported")
        void twoMalformedRows() throws IOException {
            write(row(1, "One?") + "2,easy,\"Open two?,a,b,c,d,1\r\n" + row(3, "Three?") + "4,easy,\"Quoted\" then text?,a,b,c,d,1\r\n"
                    + row(5, "Five?"));
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok());
            assertEquals(List.of(1, 3, 5), ids(rows));
            assertEquals(List.of(3, 5), rows.skippedLines());
        }

        @Test
        @DisplayName("an open quote at the start, in the middle or at the end only costs its own row")
        void openQuoteAnywhere() throws IOException {
            write("1,easy,\"Open first?,a,b,c,d,1\r\n" + row(2, "Two?") + "3,easy,\"Open middle?,a,b,c,d,1\r\n" + row(4, "Four?")
                    + "5,easy,\"Open last?,a,b,c,d,1\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertEquals(List.of(2, 4), ids(rows));
            assertEquals(List.of(2, 4, 6), rows.skippedLines());
        }

        @Test
        @DisplayName("an open quote in a hand-written row can't swallow the next row: that row is read, the bad one reported")
        void openQuoteBeforeAClosingRow() throws IOException {
            write(row(1, "Good one?") + "2,easy,\"Open quote?,a,b,c,d,1\r\n" + row(3, "Size 5\"") + row(4, "Four?"));
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(List.of(1, 3, 4), ids(rows));
            assertEquals("Size 5\"", rows.records().get(1).text());
            assertEquals(List.of(3), rows.skippedLines());
        }

        @Test
        @DisplayName("if a fully quoted row's open quote closes on a whole later row, the file isn't read and the error names the line")
        void ambiguousQuoteIsAnError() throws IOException {
            write(row(1, "Good one?") + "\"2\",\"easy\",\"Open quote?,a,b,c,d,1\r\n3,easy,Size 5\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n"
                    + row(4, "Four?"));
            CsvFileStore.Rows<Question> rows = file().load();
            assertFalse(rows.ok());
            assertTrue(rows.records().isEmpty(), "no half-guessed bank is returned");
            assertEquals("The question file couldn't be read safely: the quoted text that starts on line 3 runs on to "
                    + "line 4, which looks like a question of its own. Check the quotes on line 3.", rows.error());
        }

        @Test
        @DisplayName("doubled quotes, commas and line breaks inside quotes still work, with LF or CRLF")
        void properQuotingStillWorks() throws IOException {
            Files.writeString(path(), HEADER.replace("\r\n", "\n")
                    + "1,easy,\"Say \"\"hi\"\", then, bye?\",\"a,1\",b,c,d,1\n"
                    + "\"2\",\"medium\",\"First line\r\nsecond line\nthird line\",\"a\",\"b\",\"c\",\"d\",\"2\"\r\n"
                    + "3,hard,Plain?,a,b,c,d,3\n", StandardCharsets.UTF_8);
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok());
            assertEquals(List.of(1, 2, 3), ids(rows));
            assertEquals("Say \"hi\", then, bye?", rows.records().get(0).text());
            assertEquals("a,1", rows.records().get(0).answers().get(0));
            assertEquals("First line\r\nsecond line\nthird line", rows.records().get(1).text());
            assertEquals(0, rows.skippedRows());
        }

        @Test
        @DisplayName("line numbers count the lines of a multi-line question")
        void lineNumbersAfterMultiLineRows() throws IOException {
            write("\"1\",\"easy\",\"Two\r\nlines?\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n" + "2,easy,Bad answer?,a,b,c,d,9\r\n");
            assertEquals(List.of(4), file().load().skippedLines(), "header 1, question 1 on lines 2-3, the bad row on 4");
        }

        @Test
        @DisplayName("a question added after a row with an open quote can still be read")
        void addAfterAnOpenQuote() throws Exception {
            write(row(1, "One?") + "2,easy,\"Open at the end?,a,b,c,d,1\r\n");
            QuestionBankFile f = file();
            Question added = f.add(Question.draft("New, with a comma?", Difficulty.HARD, ANSWERS, 3));
            CsvFileStore.Rows<Question> rows = f.load();
            assertEquals(List.of(1, 3), ids(rows));
            assertEquals(added, rows.records().get(1));
            assertEquals(List.of(3), rows.skippedLines());
        }
    }
}
