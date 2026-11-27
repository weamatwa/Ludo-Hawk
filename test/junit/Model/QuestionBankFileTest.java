package Model;

import static Model.QuestionTest.ANSWERS;
import static Model.QuestionTest.question;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T2.6: the question bank file, questions.csv (FR-27, FR-45 to FR-48, DATA-01 to DATA-04, NFR-03, NFR-04). */
@DisplayName("Question bank file")
class QuestionBankFileTest {

    private static final String HEADER = "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer";

    @TempDir
    Path dir;

    private QuestionBankFile file() {
        return new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
    }

    private Path path() {
        return dir.resolve(QuestionBankFile.FILE_NAME);
    }

    private void write(String text) throws IOException {
        Files.writeString(path(), text, StandardCharsets.UTF_8);
    }

    // ---- missing and empty files ----

    @Test
    @DisplayName("a missing file means no questions yet, and reading doesn't create it")
    void missingFile() {
        CsvFileStore.Rows<Question> rows = file().load();
        assertTrue(rows.ok());
        assertTrue(rows.records().isEmpty());
        assertFalse(Files.exists(path()));
    }

    @Test
    @DisplayName("an empty or blank file means no questions yet")
    void emptyFile() throws IOException {
        write("");
        assertTrue(file().load().ok() && file().load().records().isEmpty());
        write(" \r\n\r\n");
        assertTrue(file().load().ok() && file().load().records().isEmpty());
    }

    // ---- adding and reading back ----

    @Test
    @DisplayName("the first question creates the file with the header; ids go 1, 2, 3")
    void firstQuestionCreatesTheFile() throws Exception {
        QuestionBankFile f = file();
        Question first = f.add(Question.draft("What does MVC stand for?", Difficulty.EASY, ANSWERS, 0));
        Question second = f.add(Question.draft("Which pattern has a final template method?", Difficulty.MEDIUM,
                List.of("Strategy", "Template Method", "Observer", "Singleton"), 1));
        Question third = f.add(Question.draft("Which diagram shows messages over time?", Difficulty.HARD,
                List.of("Class", "Sequence", "Use case", "State"), 1));
        assertEquals(List.of(1, 2, 3), List.of(first.id(), second.id(), third.id()));
        String text = Files.readString(path(), StandardCharsets.UTF_8);
        assertTrue(text.startsWith(HEADER + "\r\n"), "one header line first");
        assertEquals(1, text.split(HEADER, -1).length - 1, "exactly one header");
        assertTrue(text.contains("\r\n1,easy,What does MVC stand for?,Model View Controller,Many Visual Classes,"
                + "Main View Code,Model Video Control,1\r\n"), text);
        assertEquals(List.of(first, second, third), f.load().records());
    }

    @Test
    @DisplayName("questions of all three levels come back exactly as they were saved")
    void saveAndReload() throws Exception {
        QuestionBankFile f = file();
        List<Question> saved = new ArrayList<>();
        for (Difficulty level : Difficulty.values()) {
            saved.add(f.add(Question.draft("Level " + level, level, ANSWERS, level.ordinal())));
        }
        CsvFileStore.Rows<Question> rows = new QuestionBankFile(path()).load();
        assertTrue(rows.ok());
        assertEquals(0, rows.skippedRows());
        assertEquals(saved, rows.records());
    }

    @Test
    @DisplayName("Hebrew and Arabic texts are kept, and the file is UTF-8")
    void hebrewAndArabic() throws Exception {
        Question q = file().add(Question.draft("מהי תבנית העיצוב Strategy? / ما هو نمط الاستراتيجية؟", Difficulty.MEDIUM,
                List.of("התנהגותית", "יצירתית", "مبنية", "لا شيء"), 0));
        assertEquals(List.of(q), file().load().records());
        byte[] bytes = Files.readAllBytes(path());
        String text = new String(bytes, StandardCharsets.UTF_8);
        assertArrayEquals(text.getBytes(StandardCharsets.UTF_8), bytes);
        assertTrue(text.contains("ما هو نمط الاستراتيجية؟") && text.contains("התנהגותית"));
    }

    @Test
    @DisplayName("commas, quotes and line breaks in a question or an answer survive saving and reading")
    void commasQuotesAndLineBreaks() throws Exception {
        Question tricky = Question.draft("Which line is \"valid\" CSV,\nif any?\r\nPick one.", Difficulty.HARD,
                List.of("a,b", "\"quoted\"", "two\nlines", "plain"), 2);
        QuestionBankFile f = file();
        Question saved = f.add(tricky);
        Question after = f.add(question(0, Difficulty.EASY));
        CsvFileStore.Rows<Question> rows = f.load();
        assertEquals(List.of(saved, after), rows.records(), "the row after the multi-line one is read too");
        assertEquals("Which line is \"valid\" CSV,\nif any?\r\nPick one.", rows.records().get(0).text());
        assertEquals("two\nlines", rows.records().get(0).correctAnswerText());
    }

    // ---- invalid questions never enter the file ----

    @Test
    @DisplayName("an invalid question isn't saved, the reason is given, and the file stays as it was (FR-45)")
    void invalidQuestionIsNotSaved() throws Exception {
        QuestionBankFile f = file();
        f.add(question(0, Difficulty.EASY));
        byte[] before = Files.readAllBytes(path());
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> f.add(Question.draft("Q?", Difficulty.EASY, List.of("a", "b", "c"), 0)));
        assertTrue(e.getMessage().startsWith("The question wasn't saved: a question needs exactly 4 answers"), e.getMessage());
        assertThrows(QuestionBankException.class, () -> f.add(Question.draft("", Difficulty.EASY, ANSWERS, 0)));
        assertThrows(QuestionBankException.class, () -> f.add(Question.draft("Q?", null, ANSWERS, 0)));
        assertThrows(QuestionBankException.class, () -> f.add(Question.draft("Q?", Difficulty.EASY, ANSWERS, 9)));
        assertThrows(IllegalArgumentException.class, () -> f.add(null));
        assertArrayEquals(before, Files.readAllBytes(path()));
    }

    // ---- broken and foreign files ----

    @Test
    @DisplayName("broken rows are skipped and counted, and the good rows around them are kept")
    void brokenRowsAreSkipped() throws IOException {
        write(HEADER + "\r\n"
                + "1,easy,Good one?,a,b,c,d,1\r\n"
                + "2,expert,Unknown level?,a,b,c,d,1\r\n"
                + "3,easy,No correct answer?,a,b,c,d,0\r\n"
                + "4,easy,Correct answer 5?,a,b,c,d,5\r\n"
                + "5,easy,Correct answer x?,a,b,c,d,x\r\n"
                + "6,easy,Three answers?,a,b,c\r\n"
                + "7,medium,,a,b,c,d,2\r\n"
                + "eight,easy,Bad id?,a,b,c,d,1\r\n"
                + "9,hard,Same answers?,a,A,c,d,1\r\n"
                + "\r\n"
                + "10,hard,Also good?,a,b,c,d,4\r\n");
        CsvFileStore.Rows<Question> rows = file().load();
        assertTrue(rows.ok());
        assertEquals(List.of(1, 10), rows.records().stream().map(Question::id).toList());
        assertEquals(8, rows.skippedRows(), "the blank line isn't counted as broken");
    }

    @Test
    @DisplayName("a quote left open at the end only breaks its own row")
    void openQuoteAtTheEnd() throws IOException {
        write(HEADER + "\r\n1,easy,Good one?,a,b,c,d,1\r\n2,easy,\"Never closed?,a,b,c,d,1\r\n3,easy,Still read?,a,b,c,d,2\r\n");
        CsvFileStore.Rows<Question> rows = file().load();
        assertEquals(List.of(1, 3), rows.records().stream().map(Question::id).toList());
        assertEquals(1, rows.skippedRows());
    }

    @Test
    @DisplayName("a second row with an id already read is skipped, and new ids never reuse one")
    void duplicateIds() throws Exception {
        write(HEADER + "\r\n4,easy,First four?,a,b,c,d,1\r\n4,hard,Second four?,a,b,c,d,2\r\n9,broken\r\n");
        QuestionBankFile f = file();
        CsvFileStore.Rows<Question> rows = f.load();
        assertEquals(1, rows.records().size());
        assertEquals("First four?", rows.records().get(0).text());
        assertEquals(2, rows.skippedRows());
        assertEquals(10, f.add(question(0, Difficulty.EASY)).id(), "the id of the broken row 9 isn't reused");
    }

    @Test
    @DisplayName("a file with another header is not read, and is never written over")
    void foreignHeader() throws Exception {
        String foreign = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name\r\n1,easy,x,y\r\n";
        write(foreign);
        QuestionBankFile f = file();
        CsvFileStore.Rows<Question> rows = f.load();
        assertFalse(rows.ok());
        assertTrue(rows.records().isEmpty());
        assertTrue(rows.error().contains("isn't the expected header"));
        QuestionBankException add = assertThrows(QuestionBankException.class, () -> f.add(question(0, Difficulty.EASY)));
        assertTrue(add.getMessage().contains("wasn't changed"));
        assertThrows(QuestionBankException.class, () -> f.saveAll(List.of(question(1, Difficulty.EASY))));
        assertEquals(foreign, Files.readString(path(), StandardCharsets.UTF_8));
        assertFalse(Files.exists(dir.resolve("questions.csv.bak")));
    }

    @Test
    @DisplayName("a byte order mark before the header is accepted")
    void byteOrderMark() throws IOException {
        write("\uFEFF" + HEADER + "\r\n1,easy,From lecture 3?,a,b,c,d,3\r\n");
        CsvFileStore.Rows<Question> rows = file().load();
        assertTrue(rows.ok());
        assertEquals(1, rows.records().size());
        assertEquals("c", rows.records().get(0).correctAnswerText());
    }

    /**
     * Review finding F3 changed this rule: the question file used to accept extra columns and then lost them on the next
     * save. It now takes exactly its 8 columns, so a file with more isn't read and never written over.
     */
    @Test
    @DisplayName("a header with extra columns is refused, and the file is never written over (F3)")
    void extraColumnsAreRefused() throws Exception {
        String withSource = HEADER + ",source\r\n1,easy,From lecture 3?,a,b,c,d,3,lecture 3\r\n";
        write(withSource);
        QuestionBankFile f = file();
        CsvFileStore.Rows<Question> rows = f.load();
        assertFalse(rows.ok());
        assertTrue(rows.error().contains("isn't the expected header"), rows.error());
        assertThrows(QuestionBankException.class, () -> f.add(question(0, Difficulty.EASY)));
        assertThrows(QuestionBankException.class, () -> f.saveAll(List.of(question(1, Difficulty.EASY))));
        assertEquals(withSource, Files.readString(path(), StandardCharsets.UTF_8));
    }

    // ---- rewriting the bank ----

    @Test
    @DisplayName("saveAll writes exactly the given questions and keeps the previous file as a backup (FR-46 to FR-48)")
    void saveAllRewritesTheFile() throws Exception {
        QuestionBankFile f = file();
        Question a = f.add(question(0, Difficulty.EASY));
        Question b = f.add(question(0, Difficulty.MEDIUM));
        byte[] before = Files.readAllBytes(path());
        Question edited = new Question(b.id(), "Edited text?", Difficulty.HARD, b.answers(), 3);
        f.saveAll(List.of(edited));
        assertEquals(List.of(edited), f.load().records(), "a deleted, b edited");
        assertArrayEquals(before, Files.readAllBytes(dir.resolve("questions.csv.bak")));
        assertNotEquals(a.id(), edited.id());
    }

    @Test
    @DisplayName("saveAll refuses invalid questions and repeated ids, and then changes nothing (FR-46)")
    void saveAllRefusesBadBanks() throws Exception {
        QuestionBankFile f = file();
        f.add(question(0, Difficulty.EASY));
        byte[] before = Files.readAllBytes(path());
        QuestionBankException same = assertThrows(QuestionBankException.class,
                () -> f.saveAll(List.of(question(5, Difficulty.EASY), question(5, Difficulty.HARD))));
        assertEquals("The question file wasn't changed: two questions have the id 5.", same.getMessage());
        assertThrows(QuestionBankException.class,
                () -> f.saveAll(List.of(new Question(2, "", Difficulty.EASY, ANSWERS, 0))));
        assertThrows(QuestionBankException.class, () -> f.saveAll(java.util.Arrays.asList(question(1, Difficulty.EASY), null)));
        assertArrayEquals(before, Files.readAllBytes(path()));
    }

    // ---- input and output failures ----

    @Test
    @DisplayName("a file that can't be read gives an error, not a crash (NFR-04)")
    void unreadableFile() throws IOException {
        Files.createDirectories(path());
        CsvFileStore.Rows<Question> rows = file().load();
        assertFalse(rows.ok());
        assertTrue(rows.error().startsWith("Couldn't read the question file"));
        assertThrows(QuestionBankException.class, () -> file().add(question(0, Difficulty.EASY)));
    }

    @Test
    @DisplayName("a folder that can't be written gives an error and leaves nothing half written (NFR-04)")
    void unwritableFolder() throws IOException {
        Path blocker = dir.resolve("not-a-folder");
        Files.writeString(blocker, "keep me", StandardCharsets.UTF_8);
        QuestionBankFile f = new QuestionBankFile(blocker.resolve(QuestionBankFile.FILE_NAME));
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> f.add(question(0, Difficulty.EASY)));
        assertTrue(e.getMessage().startsWith("Couldn't save the question to the question file"), e.getMessage());
        assertEquals("keep me", Files.readString(blocker, StandardCharsets.UTF_8));
    }

    // ---- where the file lives, and how big it may get ----

    @Test
    @DisplayName("questions.csv sits next to history.csv, as a separate file (DATA-04, NFR-09)")
    void separateFileNextToTheHistory() {
        Path questions = QuestionBankFile.defaultPath();
        Path history = HistoryFile.defaultPath();
        assertEquals("questions.csv", questions.getFileName().toString());
        assertEquals(history.getParent(), questions.getParent());
        assertNotEquals(history, questions);
        assertTrue(questions.isAbsolute());
    }

    @Test
    @DisplayName("300 questions are saved and read back well within 2 seconds (NFR-03)")
    void threeHundredQuestions() throws Exception {
        List<Question> bank = new ArrayList<>();
        for (int id = 1; id <= 300; id++) {
            bank.add(new Question(id, "Question " + id + ", with a comma?", Difficulty.values()[id % 3], ANSWERS, id % 4));
        }
        QuestionBankFile f = file();
        f.saveAll(bank);
        CsvFileStore.Rows<Question> rows = assertTimeoutPreemptively(Duration.ofSeconds(2), f::load);
        assertEquals(bank, rows.records());
        assertNull(rows.error());
    }
}
