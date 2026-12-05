package Model;

import static Model.QuestionTest.ANSWERS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.6 final review: the independent review's findings F1-F9 and risks R1-R5, each reproduced with its original
 * input where there is one. Every file lives in a temporary folder.
 */
@DisplayName("Question file: final review fixes (F1-F9, R1-R5)")
class QuestionFileReviewFixesTest {

    private static final String HEADER = String.join(",", QuestionBankFile.HEADER) + "\r\n";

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

    private static List<Integer> ids(CsvFileStore.Rows<Question> rows) {
        return rows.records().stream().map(Question::id).toList();
    }

    private static Question q(String text, List<String> answers, int correct) {
        return Question.draft(text, Difficulty.MEDIUM, answers, correct);
    }

    @Nested
    @DisplayName("F1, F3, F4: a question row has exactly 8 fields, and nothing is cut off silently")
    class ExactRows {

        /** The independent review's F1 input, as it reported it. */
        private static final String F1 = "1,easy,Capital of France?,Paris,Rome,Oslo,Bern,1\r\n"
                + "2,easy,Which is the biggest?,ant,cat,dog,\"whale,4\r\n"
                + "3,medium,Which is 2 feet?,24\",2,\"three\r\nlines\",4,1\r\n";

        @Test
        @DisplayName("F1: nothing disappears: row 2 and the half-quoted multi-line row 3 are reported, question 1 is read")
        void f1NothingDisappearsSilently() throws IOException {
            write(F1);
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(List.of(1), ids(rows));
            assertEquals(List.of(3, 4, 5), rows.skippedLines(), "row 2 on line 3, and both lines of row 3, which isn't fully quoted");
        }

        @Test
        @DisplayName("F1: with question 3 written the way the game writes it, it is read whole after the broken row 2")
        void f1FullyQuotedQuestionSurvives() throws IOException {
            write("1,easy,Capital of France?,Paris,Rome,Oslo,Bern,1\r\n"
                    + "2,easy,Which is the biggest?,ant,cat,dog,\"whale,4\r\n"
                    + "\"3\",\"medium\",\"Which is 2 feet?\",\"24\"\"\",\"2\",\"three\r\nlines\",\"4\",\"1\"\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(List.of(1, 3), ids(rows));
            assertEquals(List.of(3), rows.skippedLines());
            Question three = rows.records().get(1);
            assertEquals("Which is 2 feet?", three.text());
            assertEquals(List.of("24\"", "2", "three\r\nlines", "4"), three.answers());
            assertEquals(List.of("Paris", "Rome", "Oslo", "Bern"), rows.records().get(0).answers(), "question 1 is untouched");
        }

        @Test
        @DisplayName("F1: saving after it is refused and changes no byte; dropping keeps row 2's text")
        void f1SavingLosesNothing() throws Exception {
            write(F1);
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            List<Question> good = f.load().records();
            assertThrows(QuestionBankException.class, () -> f.saveAll(good));
            assertArrayEquals(before, Files.readAllBytes(path()));
            f.saveAllDroppingUnreadableRows(good);
            assertEquals(good, f.load().records());
            String dropped = Files.readString(dir.resolve("questions.csv.dropped.txt"), StandardCharsets.UTF_8);
            assertTrue(dropped.contains("2,easy,Which is the biggest?,ant,cat,dog,\"whale,4"), dropped);
            assertTrue(dropped.contains("3,medium,Which is 2 feet?,24\",2,\"three") && dropped.contains("lines\",4,1"),
                    "both lines of question 3 are kept, so it can be typed in again: " + dropped);
        }

        @Test
        @DisplayName("F1 (related case): a question whose quoted text starts with a comma survives a broken row before it")
        void questionStartingWithACommaSurvives() throws IOException {
            write("1,easy,\"Open?,a,b,c,d,1\r\n\"3\",\"easy\",\", then what?\r\nSecond line\",\"w\",\"x\",\"y\",\"z\",\"2\"\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertEquals(List.of(3), ids(rows));
            assertEquals(", then what?\r\nSecond line", rows.records().get(0).text());
            assertEquals(List.of(2), rows.skippedLines());
        }

        @Test
        @DisplayName("F4: a comma left unquoted makes 9 fields, so the row is reported instead of misread")
        void f4UnquotedCommaIsReported() throws IOException {
            write("1,easy,Pick, quickly,1,2,3,4,2\r\n2,easy,Fine?,a,b,c,d,1\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertEquals(List.of(2), ids(rows));
            assertEquals(List.of(2), rows.skippedLines());
        }

        @Test
        @DisplayName("F3: a data row with an extra field is reported, and saving can't cut the extra field off")
        void f3ExtraDataFieldIsReported() throws Exception {
            write("1,easy,Q?,a,b,c,d,1,Book p.12\r\n2,easy,Fine?,a,b,c,d,1\r\n");
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> rows = f.load();
            assertEquals(List.of(2), ids(rows));
            assertEquals(List.of(2), rows.skippedLines());
            assertThrows(QuestionBankException.class, () -> f.saveAll(rows.records()));
            assertArrayEquals(before, Files.readAllBytes(path()));
        }

        @Test
        @DisplayName("second review B1: an open quote can't hide question 3 behind a 9-field row 4")
        void secondReviewB1() throws Exception {
            write("1,easy,What is MVC?,Model View Controller,b,c,d,1\r\n"
                    + "2,easy,\"Pipe size?,3 inch,4 inch,5 inch,6 inch,1\r\n"
                    + "3,medium,Capital of France?,Paris,Rome,Berlin,Madrid,1\r\n"
                    + "4,hard,Hi, which is 5\",x,y,z,w,2\r\n"
                    + "5,hard,Last?,p,q,r,s,4\r\n");
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> rows = f.load();
            assertEquals(List.of(1, 3, 5), ids(rows));
            assertEquals(List.of(3, 5), rows.skippedLines());
            assertThrows(QuestionBankException.class, () -> f.saveAll(rows.records()));
            assertEquals(6, f.add(q("New?", ANSWERS, 0)).id());
        }

        @Test
        @DisplayName("second review B1, small form: the next id can't collide with a swallowed row")
        void secondReviewB1Small() throws Exception {
            write("1,easy,\"Q open,a1,a2,a3,a4,1\r\n2,easy,Q2,b1,b2,b3,b4,2\r\n5\",c1,c2,c3,c4,3\r\n");
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> rows = f.load();
            assertEquals(List.of(2), ids(rows));
            assertEquals(List.of(2, 4), rows.skippedLines());
            assertTrue(f.add(q("New?", ANSWERS, 0)).id() > 5);
        }

        @Test
        @DisplayName("second review B2: a broken row's id counts even when quoted or after invisible characters")
        void secondReviewB2() throws Exception {
            for (String broken : List.of("\"2,easy,Q2,a,b,c,d,1", "\"2\",easy,\"open,a,b,c,d,1", " 2,easy,Q2,a,b,c,d,1")) {
                write("1,easy,Q,a,b,c,d,1\r\n" + broken + "\r\n");
                assertEquals(3, file().add(q("New?", ANSWERS, 0)).id(), broken);
            }
        }

        @Test
        @DisplayName("seven fields are reported too")
        void tooFewFields() throws IOException {
            write("1,easy,Q?,a,b,c,d\r\n");
            assertEquals(List.of(2), file().load().skippedLines());
        }
    }

    @Nested
    @DisplayName("F2: every question that saves reads back exactly")
    class RoundTrip {

        @Test
        @DisplayName("F2: the review's question with a CSV-like line inside its text is saved and read back")
        void f2CsvLikeTextReadsBack() throws Exception {
            QuestionBankFile f = file();
            f.add(q("Plain?", ANSWERS, 0));
            Question tricky = f.add(Question.draft("Which line is a CSV row?\n7,easy,Q,a,b,c,d,1\nnone of them", Difficulty.HARD,
                    List.of("the 2nd", "the 3rd", "both", "neither"), 0));
            CsvFileStore.Rows<Question> rows = f.load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(tricky, rows.records().get(1));
        }

        @Test
        @DisplayName("tricky but valid questions survive add and saveAll unchanged, in all three levels")
        void trickyQuestionsRoundTrip() throws Exception {
            List<Question> drafts = List.of(
                    Question.draft("Commas, \"quotes\", and \"\"doubled\"\" ones?", Difficulty.EASY, List.of("a,b", "\"c\"", "d\"", ",e"), 0),
                    Question.draft("Line one\r\nline two\nline three\rline four", Difficulty.MEDIUM, List.of("x\ny", "z", "w", "v"), 1),
                    Question.draft("\"Starts with a quote", Difficulty.HARD, List.of("\"", "\"\"", "a\"b", "end\""), 2),
                    Question.draft("מה זה MVC? / ما هو MVC؟ / What is MVC?", Difficulty.EASY, List.of("מודל", "نموذج", "Model", "None, really"), 3),
                    Question.draft("Rows inside:\n1,easy,Q,a,b,c,d,1\n2,hard,R,a,b,c,d,2\nend", Difficulty.HARD, List.of("1", "2", "3", "4"), 0),
                    Question.draft(", leading comma\n, and another", Difficulty.MEDIUM, List.of(",", ",,", ",,,", ",,,,"), 3));
            QuestionBankFile f = file();
            List<Question> added = new ArrayList<>();
            for (Question d : drafts) {
                added.add(f.add(d));
            }
            assertEquals(added, f.load().records());
            f.saveAll(added);
            assertEquals(added, f.load().records());
            assertEquals(0, f.load().skippedRows());
        }

        @Test
        @DisplayName("a text whose last line would read as a whole question row is refused, and the file isn't touched (R5 edge)")
        void lastLineThatLooksLikeARowIsRefused() throws Exception {
            QuestionBankFile f = file();
            f.add(q("Plain?", ANSWERS, 0));
            byte[] before = Files.readAllBytes(path());
            QuestionBankException e = assertThrows(QuestionBankException.class,
                    () -> f.add(Question.draft("What does this row mean?\n7,easy,Q", Difficulty.HARD, ANSWERS, 1)));
            assertTrue(e.getMessage().contains("Change that line of the text"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path()));
            assertTrue(f.load().ok());
        }

        @Test
        @DisplayName("nothing can be added to a file that can't be read safely, and it stays as it was")
        void noAddingToAnAmbiguousFile() throws Exception {
            write("1,easy,Good one?,a,b,c,d,1\r\n\"2\",\"easy\",\"Open quote?,a,b,c,d,1\r\n3,easy,Size 5\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n");
            byte[] before = Files.readAllBytes(path());
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> file().add(q("New?", ANSWERS, 0)));
            assertTrue(e.getMessage().contains("can't be read safely"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(path()));
        }
    }

    @Nested
    @DisplayName("F5, F7: ids and the dropped-rows file")
    class IdsAndRecovery {

        @Test
        @DisplayName("F5: a new id is one more than the highest id now in the file, broken rows and hidden rows included")
        void idAllocation() throws Exception {
            QuestionBankFile f = file();
            Question a = f.add(q("A?", ANSWERS, 0));
            Question b = f.add(q("B?", ANSWERS, 0));
            Question c = f.add(q("C?", ANSWERS, 0));
            f.saveAll(List.of(a, c));
            assertEquals(4, f.add(q("D?", ANSWERS, 0)).id(), "deleting b (2) doesn't lower the highest id");
            f.saveAll(List.of(a, b));
            assertEquals(3, f.add(q("E?", ANSWERS, 0)).id(), "the highest id was deleted, so it is given out again, as documented");
            write("9,easy,\"Open?,a,b,c,d,1\r\n");
            assertEquals(10, f.add(q("F?", ANSWERS, 0)).id(), "a broken row's id is never taken");
        }

        @Test
        @DisplayName("second review N5: saving no list at all is a programming mistake, reported like add(null)")
        void saveAllNull() {
            assertThrows(IllegalArgumentException.class, () -> file().saveAll(null));
            assertThrows(IllegalArgumentException.class, () -> file().saveAllDroppingUnreadableRows(null));
        }

        @Test
        @DisplayName("F7: when the save after dropping rows fails, the dropped-rows file is put back, so retries don't repeat it")
        void failedDropDoesNotRepeatTheLog() throws Exception {
            write("1,easy,Good?,a,b,c,d,1\r\n2,easy,Typo?,a,b,c,d,9\r\n");
            Path bak = dir.resolve("questions.csv.bak");
            Files.createDirectories(bak.resolve("blocker"));
            QuestionBankFile f = file();
            List<Question> good = f.load().records();
            Path log = dir.resolve("questions.csv.dropped.txt");
            for (int attempt = 0; attempt < 3; attempt++) {
                assertThrows(QuestionBankException.class, () -> f.saveAllDroppingUnreadableRows(good));
                assertFalse(Files.exists(log), "attempt " + attempt + " left a dropped-rows file behind");
            }
            Files.writeString(log, "kept from before\r\n", StandardCharsets.UTF_8);
            assertThrows(QuestionBankException.class, () -> f.saveAllDroppingUnreadableRows(good));
            assertEquals("kept from before\r\n", Files.readString(log, StandardCharsets.UTF_8));
            Files.delete(bak.resolve("blocker"));
            Files.delete(bak);
            f.saveAllDroppingUnreadableRows(good);
            String once = Files.readString(log, StandardCharsets.UTF_8);
            assertEquals(1, once.split("2,easy,Typo\\?", -1).length - 1, "the dropped row is in the file exactly once");
        }
    }

    @Nested
    @DisplayName("F9: text that shows nothing is empty")
    class InvisibleText {

        @Test
        @DisplayName("text or an answer made only of non-breaking or zero-width spaces is refused (FR-45)")
        void invisibleTextIsEmpty() {
            assertEquals("the question has no text", new Question(1, "   ", Difficulty.EASY, ANSWERS, 0).problem());
            assertEquals("the question has no text", new Question(1, "​﻿", Difficulty.EASY, ANSWERS, 0).problem());
            assertEquals("answer 2 is empty", new Question(1, "Q?", Difficulty.EASY, List.of("a", " ", "c", "d"), 0).problem());
            assertEquals("answer 4 is empty", new Question(1, "Q?", Difficulty.EASY, List.of("a", "b", "c", "​"), 0).problem());
        }

        @Test
        @DisplayName("answers that differ only by invisible characters at the ends count as the same")
        void invisibleEdgesDontMakeAnswersDifferent() {
            assertTrue(new Question(1, "Q?", Difficulty.EASY, List.of("Yes", "Yes ", "c", "d"), 0).problem().contains("the same"));
        }

        @Test
        @DisplayName("second review N4: blank fillers and a lone combining accent show nothing, so they are empty")
        void fillersAreEmpty() {
            for (String blank : List.of("ㅤ", "⠀", "́", "ᅟᅠﾠ")) {
                assertEquals("the question has no text", new Question(1, blank, Difficulty.EASY, ANSWERS, 0).problem(), blank);
            }
            assertNull(new Question(1, "été?", Difficulty.EASY, ANSWERS, 0).problem(), "a combining accent on a letter is fine");
        }

        @Test
        @DisplayName("second review N3: half of a character pair can't be saved, so it is refused with a reason and nothing is written")
        void loneSurrogateIsRefused(@TempDir Path folder) throws Exception {
            Question broken = new Question(1, "bad \uD800 text", Difficulty.EASY, ANSWERS, 0);
            assertEquals("the text has a broken character that can't be saved; type it again", broken.problem());
            assertNull(new Question(1, "emoji 😀 ok?", Difficulty.EASY, ANSWERS, 0).problem(), "a whole pair is fine");
            QuestionBankFile f = new QuestionBankFile(folder.resolve(QuestionBankFile.FILE_NAME));
            QuestionBankException e = assertThrows(QuestionBankException.class,
                    () -> f.add(Question.draft("bad \uD800 text", Difficulty.EASY, ANSWERS, 0)));
            assertTrue(e.getMessage().contains("broken character"), e.getMessage());
            assertFalse(Files.exists(folder.resolve(QuestionBankFile.FILE_NAME)));
        }

        @Test
        @DisplayName("a non-breaking space inside real text is fine, and the text is stored as typed")
        void spacesInsideTextAreKept() {
            Question q = new Question(1, "5 km?", Difficulty.EASY, List.of("a b", "b", "c", "d"), 0);
            assertNull(q.problem());
            assertEquals("5 km?", q.text());
        }
    }

    @Nested
    @DisplayName("R1-R5: remaining risks")
    class Risks {

        @Test
        @DisplayName("R1: a space before a quote breaks the strict format; the row is reported and nothing is lost")
        void r1SpaceBeforeQuote() throws Exception {
            write("1,easy, \"Spaced, quoted?\",a,b,c,d,1\r\n2,easy,Fine?,a,b,c,d,1\r\n");
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> rows = f.load();
            assertEquals(List.of(2), ids(rows));
            assertEquals(List.of(2), rows.skippedLines());
            assertThrows(QuestionBankException.class, () -> f.saveAll(rows.records()));
            assertArrayEquals(before, Files.readAllBytes(path()));
        }

        @Test
        @DisplayName("R2: rows may end with CRLF, LF or a lone CR, also mixed, and line numbers count each of them")
        void r2LineEndings() throws IOException {
            Files.writeString(path(), "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\r"
                    + "1,easy,One?,a,b,c,d,1\r2,easy,Two?,a,b,c,d,2\n3,easy,Three?,a,b,c,d,3\r\n4,easy,Bad?,a,b,c,d,7\r"
                    + "5,easy,Five?,a,b,c,d,4\r", StandardCharsets.UTF_8);
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(List.of(1, 2, 3, 5), ids(rows));
            assertEquals(List.of(5), rows.skippedLines());
        }

        @Test
        @DisplayName("R2: a lone CR no longer hides a row, so add() can't take its id")
        void r2LoneCrIdIsSeen() throws Exception {
            write("1,easy,One?,a,b,c,d,1\r62,easy,Two?,a,b,c,d,2\r\n");
            QuestionBankFile f = file();
            assertEquals(List.of(1, 62), ids(f.load()));
            assertEquals(63, f.add(q("Next?", ANSWERS, 0)).id());
        }

        @Test
        @DisplayName("R3: a file saved in the Hebrew Windows code page gets a message on how to save it as UTF-8")
        void r3NotUtf8() throws Exception {
            Files.write(path(), (HEADER + "1,easy,מה זה?,א,ב,ג,ד,1\r\n").getBytes(Charset.forName("windows-1255")));
            byte[] before = Files.readAllBytes(path());
            QuestionBankFile f = file();
            CsvFileStore.Rows<Question> rows = f.load();
            assertFalse(rows.ok());
            assertTrue(rows.error().startsWith("The question file isn't saved as UTF-8 text, so it wasn't read."), rows.error());
            assertTrue(rows.error().contains("CSV UTF-8 (Comma delimited)"), rows.error());
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> f.add(q("New?", ANSWERS, 0)));
            assertTrue(e.getMessage().contains("isn't saved as UTF-8 text"), e.getMessage());
            assertThrows(QuestionBankException.class, () -> f.saveAll(List.of()));
            assertArrayEquals(before, Files.readAllBytes(path()));
        }

        @Test
        @DisplayName("R3: a history file that isn't UTF-8 says how to save it as UTF-8, and is left as it is")
        void r3HistoryMessageGivesAdvice() throws Exception {
            Path history = dir.resolve(HistoryFile.FILE_NAME);
            byte[] ansi = (String.join(",", HistoryRecord.HEADER) + "\r\n1,easy,01/01/2026;10:00:00,נועה,ב,,,00:01:00\r\n")
                    .getBytes(Charset.forName("windows-1255"));
            Files.write(history, ansi);
            HistoryFile.Loaded loaded = new HistoryFile(history).load();
            assertNotNull(loaded.error());
            assertTrue(loaded.error().startsWith("The history file isn't saved as UTF-8 text, so it wasn't read.")
                    && loaded.error().contains("CSV UTF-8 (Comma delimited)"), loaded.error());
            assertArrayEquals(ansi, Files.readAllBytes(history));
        }

        @Test
        @DisplayName("R4: the history can't be rewritten, even from inside the model, and the file stays as it was")
        void r4HistoryIsAppendOnly() throws Exception {
            Path historyPath = dir.resolve(HistoryFile.FILE_NAME);
            HistoryFile history = new HistoryFile(historyPath, ZoneOffset.UTC);
            history.save(new GameResult(Difficulty.EASY, Instant.parse("2026-11-27T10:00:00Z"), Duration.ofMinutes(3),
                    List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED))));
            byte[] before = Files.readAllBytes(historyPath);
            assertThrows(UnsupportedOperationException.class, () -> history.replaceAll(List.of()));
            assertThrows(UnsupportedOperationException.class, () -> history.replaceAllDroppingUnreadableRows(List.of()));
            assertArrayEquals(before, Files.readAllBytes(historyPath));
        }

        @Test
        @DisplayName("R5: a fully quoted open quote closing on a whole later row is refused; correct multi-line text is not")
        void r5Ambiguity() throws IOException {
            write("1,easy,Good one?,a,b,c,d,1\r\n\"2\",\"easy\",\"Open quote?,a,b,c,d,1\r\n3,easy,Size 5\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n");
            assertFalse(file().load().ok());
            write("\"1\",\"easy\",\"Two\r\nlines, with 3,easy,Q,a,b,c,d,1 inside\",\"a\",\"b\",\"c\",\"d\",\"1\"\r\n");
            CsvFileStore.Rows<Question> rows = file().load();
            assertTrue(rows.ok(), rows.error());
            assertEquals(List.of(1), ids(rows));
        }
    }

    @Nested
    @DisplayName("F8: history reports problems in the iteration 1 order")
    class HistoryOrder {

        private GameResult fivePlayers() {
            List<Player> five = new ArrayList<>();
            for (PlayerColor c : PlayerColor.values()) {
                five.add(new Player("P" + c.ordinal(), c));
            }
            five.add(new Player("P5", PlayerColor.GREEN));
            return new GameResult(Difficulty.EASY, Instant.parse("2026-11-27T10:00:00Z"), Duration.ofMinutes(5), five);
        }

        @Test
        @DisplayName("a wrong header is reported before a name count that doesn't fit")
        void headerFirst() throws Exception {
            Path history = dir.resolve(HistoryFile.FILE_NAME);
            Files.writeString(history, "not,the,header\r\n", StandardCharsets.UTF_8);
            HistoryException e = assertThrows(HistoryException.class, () -> new HistoryFile(history, ZoneOffset.UTC).save(fivePlayers()));
            assertEquals("The history file's first line isn't the expected header, so the game wasn't saved and the file wasn't changed.",
                    e.getMessage());
        }

        @Test
        @DisplayName("an id that can't go higher is reported before a name count that doesn't fit")
        void idFirst() throws Exception {
            Path history = dir.resolve(HistoryFile.FILE_NAME);
            Files.writeString(history, String.join(",", HistoryRecord.HEADER) + "\r\n" + Integer.MAX_VALUE
                    + ",easy,01/01/2026;10:00:00,A,B,,,00:01:00\r\n", StandardCharsets.UTF_8);
            HistoryException e = assertThrows(HistoryException.class, () -> new HistoryFile(history, ZoneOffset.UTC).save(fivePlayers()));
            assertEquals("The game wasn't saved: game id must be 1 or more.", e.getMessage());
        }

        @Test
        @DisplayName("second review N2: a game with no end time meets the file's problem first, as in iteration 1")
        void gameIsBuiltAfterTheFileIsRead() throws Exception {
            Path history = dir.resolve(HistoryFile.FILE_NAME);
            Files.writeString(history, "not,the,header\r\n", StandardCharsets.UTF_8);
            GameResult noEnd = new GameResult(Difficulty.EASY, null, Duration.ofMinutes(5),
                    List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED)));
            HistoryException e = assertThrows(HistoryException.class, () -> new HistoryFile(history, ZoneOffset.UTC).save(noEnd));
            assertTrue(e.getMessage().contains("isn't the expected header"), e.getMessage());
        }

        @Test
        @DisplayName("on a good file, a name count that doesn't fit is still refused with the same message")
        void nameCount() {
            Path history = dir.resolve(HistoryFile.FILE_NAME);
            HistoryException e = assertThrows(HistoryException.class, () -> new HistoryFile(history, ZoneOffset.UTC).save(fivePlayers()));
            assertEquals("The game wasn't saved: the number of names doesn't match the number of players.", e.getMessage());
        }
    }
}
