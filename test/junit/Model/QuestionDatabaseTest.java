package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.10 / T3.11: the question database with the 40-question bank of T3.9, read and written through
 * {@link QuestionBankFile}. Every test works on its own questions.csv in a new temporary folder, made before the test
 * and deleted after it, so the real questions.csv is never touched and no test depends on another.
 */
class QuestionDatabaseTest {

    private static final String HEADER = "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer";

    private static final List<String> ANSWERS = List.of("Model", "View", "Controller", "Database");

    private Path folder;
    private Path csv;
    private QuestionBankFile bank;

    @BeforeEach
    void setUp() throws IOException {
        folder = Files.createTempDirectory("hawk-questions");
        csv = folder.resolve(QuestionBankFile.FILE_NAME);
        bank = new QuestionBankFile(csv);
    }

    @AfterEach
    void tearDown() throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }

    /** Writes the header and these rows to the test's questions.csv, one row per line. */
    private void writeRows(String... rows) throws IOException {
        StringBuilder text = new StringBuilder(HEADER).append("\r\n");
        for (String row : rows) {
            text.append(row).append("\r\n");
        }
        Files.writeString(csv, text, StandardCharsets.UTF_8);
    }

    /** The test's questions.csv read by a new QuestionBankFile, as the game does when it starts again. */
    private CsvFileStore.Rows<Question> reopen() {
        return new QuestionBankFile(csv).load();
    }

    private static Question byId(List<Question> questions, int id) {
        return questions.stream().filter(q -> q.id() == id).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("JU-F13: a missing questions.csv is created with all 40 questions, and all 40 are read back")
    void testMissingFileIsCreatedWithFortyQuestions() throws Exception {
        assertTrue(bank.createIfMissing(BuiltInQuestions.all()));
        CsvFileStore.Rows<Question> rows = reopen();
        assertNull(rows.error());
        assertEquals(0, rows.skippedRows());
        assertEquals(40, rows.records().size());
        assertEquals(BuiltInQuestions.all(), rows.records());
    }

    @Test
    @DisplayName("JU-F14: the file keeps each level: 13 easy, 14 medium, 13 hard; ids 37-40 are easy, medium, medium, hard")
    void testLevelsAreReadBackFromTheFile() throws Exception {
        bank.createIfMissing(BuiltInQuestions.all());
        List<Question> read = reopen().records();
        Map<Difficulty, Integer> perLevel = new EnumMap<>(Difficulty.class);
        read.forEach(q -> perLevel.merge(q.level(), 1, Integer::sum));
        assertEquals(Map.of(Difficulty.EASY, 13, Difficulty.MEDIUM, 14, Difficulty.HARD, 13), perLevel);
        assertEquals(List.of(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.MEDIUM, Difficulty.HARD),
                read.subList(36, 40).stream().map(Question::level).toList());
        assertTrue(Files.readString(csv).contains("\r\n37,easy,"), "the level is written as easy, medium or hard");
    }

    @Test
    @DisplayName("JU-F15: correct_answer counts from 1 in the file and from 0 in the game: 2, 3, 4 and 2 for ids 37-40")
    void testCorrectAnswerNumberingForTheNewQuestions() throws Exception {
        bank.createIfMissing(BuiltInQuestions.all());
        List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
        assertTrue(lines.get(37).startsWith("37,") && lines.get(37).endsWith(",2"), lines.get(37));
        assertTrue(lines.get(38).startsWith("38,") && lines.get(38).endsWith(",3"), lines.get(38));
        assertTrue(lines.get(39).startsWith("39,") && lines.get(39).endsWith(",4"), lines.get(39));
        assertTrue(lines.get(40).startsWith("40,") && lines.get(40).endsWith(",2"), lines.get(40));
        List<Question> read = reopen().records();
        assertEquals("Pipe and filter", byId(read, 37).answers().get(byId(read, 37).correctAnswer()));
        assertEquals(2, byId(read, 38).correctAnswer());
        assertEquals("Practically untestable", byId(read, 39).answers().get(byId(read, 39).correctAnswer()));
        assertTrue(byId(read, 40).isCorrect(1));
        assertFalse(byId(read, 40).isCorrect(0));
    }

    @Test
    @DisplayName("JU-F16: the four member questions are read back word for word as approved")
    void testMemberQuestionsKeepTheirExactWording() throws Exception {
        bank.createIfMissing(BuiltInQuestions.all());
        List<Question> read = reopen().records();
        assertEquals(new Question(37,
                "In which architectural pattern does data flow through a chain of processing steps, as in a compiler or a billing system?",
                Difficulty.EASY, List.of("Repository", "Pipe and filter", "Microkernel", "Broker"), 1), byId(read, 37));
        assertEquals(new Question(38, "Which of these is a problem with incremental delivery, not an advantage?",
                Difficulty.MEDIUM, List.of(
                        "Early increments act as a prototype that helps find requirements for later increments",
                        "The highest-priority services tend to get the most testing",
                        "Requirements aren't detailed until an increment is built, so it's hard to find the common facilities that all increments need",
                        "Customers get some working functionality earlier"), 2), byId(read, 38));
        assertEquals(new Question(39,
                "According to the empirical thresholds in the lecture (Jones, 1996), what does a cyclomatic complexity above 50 mean?",
                Difficulty.MEDIUM, List.of("Simple and easy to understand", "Still manageable", "High complexity",
                        "Practically untestable"), 3), byId(read, 39));
        assertEquals(new Question(40,
                "In the lecture's fee-calculation flow graph, full path coverage needs 24 paths, but full line coverage needs only 3. Why?",
                Difficulty.HARD, List.of(
                        "Line coverage only tests the paths that can actually be reached, and path coverage also counts the ones that can't",
                        "Line coverage only needs every statement to run at least once, while path coverage needs every possible combination of decision outcomes from entry to exit",
                        "Line coverage ignores branch nodes, so it only tests the main path through the graph",
                        "Path coverage counts each loop iteration as a separate path, and line coverage counts every loop only once"),
                1), byId(read, 40));
    }

    @Test
    @DisplayName("JU-F17: a user's existing 36-question file isn't overwritten by the 40-question bank")
    void testExistingFileIsNotOverwritten() throws Exception {
        assertTrue(new QuestionBankFile(csv).createIfMissing(BuiltInQuestions.all().subList(0, 36)));
        byte[] before = Files.readAllBytes(csv);
        assertFalse(bank.createIfMissing(BuiltInQuestions.all()), "the game finds a file, so it creates nothing");
        assertArrayEquals(before, Files.readAllBytes(csv));
        assertEquals(36, reopen().records().size());
    }

    @Test
    @DisplayName("JU-F18: a question added to the 40 gets id 41, and after a restart all 41 are there")
    void testAddedQuestionSurvivesARestart() throws Exception {
        bank.createIfMissing(BuiltInQuestions.all());
        Question added = bank.add(Question.draft("Which MVC part handles user input?", Difficulty.HARD, ANSWERS, 2));
        assertEquals(41, added.id());
        List<Question> read = reopen().records();
        assertEquals(41, read.size());
        assertEquals(BuiltInQuestions.all(), read.subList(0, 40), "the existing 40 are kept");
        assertEquals(new Question(41, "Which MVC part handles user input?", Difficulty.HARD, ANSWERS, 2), read.get(40));
    }

    @Test
    @DisplayName("JU-F19: rows with a missing answer, an unknown level or a missing correct answer are skipped by line")
    void testIncompleteRowsAreSkippedWithTheirLine() throws Exception {
        writeRows("1,easy,Good?,a,b,c,d,1",
                "2,easy,Three answers?,a,b,c,1",
                "3,simple,Unknown level?,a,b,c,d,1",
                "4,hard,No correct answer?,a,b,c,d,",
                "5,medium,Empty answer?,a,,c,d,2",
                "6,hard,Also good?,a,b,c,d,4");
        CsvFileStore.Rows<Question> rows = reopen();
        assertNull(rows.error());
        assertEquals(List.of(3, 4, 5, 6), rows.skippedLines());
        assertEquals(List.of(1, 6), rows.records().stream().map(Question::id).toList());
    }

    @Test
    @DisplayName("JU-F20: correct_answer boundaries: 1 and 4 are read, 0 and 5 are skipped")
    void testCorrectAnswerBoundaries() throws Exception {
        writeRows("1,easy,First answer?,a,b,c,d,1",
                "2,easy,Last answer?,a,b,c,d,4",
                "3,easy,Below range?,a,b,c,d,0",
                "4,easy,Above range?,a,b,c,d,5");
        CsvFileStore.Rows<Question> rows = reopen();
        assertEquals(List.of(4, 5), rows.skippedLines());
        assertEquals(0, rows.records().get(0).correctAnswer());
        assertEquals(3, rows.records().get(1).correctAnswer());
    }

    @Test
    @DisplayName("JU-F21: a second row with an id already read is skipped; saving two questions with one id is refused")
    void testDuplicateIdsAreSkippedAndRefused() throws Exception {
        writeRows("7,easy,First with id 7?,a,b,c,d,1",
                "7,hard,Second with id 7?,a,b,c,d,2");
        CsvFileStore.Rows<Question> rows = reopen();
        assertEquals(List.of(3), rows.skippedLines());
        assertEquals("First with id 7?", rows.records().get(0).text());

        byte[] before = Files.readAllBytes(csv);
        Question a = new Question(7, "First with id 7?", Difficulty.EASY, ANSWERS, 0);
        Question b = new Question(7, "Another with id 7?", Difficulty.EASY, ANSWERS, 1);
        QuestionBankException e = assertThrows(QuestionBankException.class,
                () -> bank.saveAllDroppingUnreadableRows(List.of(a, b)));
        assertTrue(e.getMessage().contains("two questions have the id 7"), e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(csv), "nothing is written");
    }

    @Test
    @DisplayName("JU-F22: Medium and Hard games get questions of every square's level, the new ones included")
    void testQuestionsAreAvailableInEveryGameLevel() throws Exception {
        bank.createIfMissing(BuiltInQuestions.all());
        List<Question> loaded = reopen().records();
        for (Difficulty gameLevel : Difficulty.values()) {
            Game g = new Game(gameLevel, List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED)));
            g.start();
            g.useQuestions(loaded);
            assertEquals(40, g.getQuestions().size(), gameLevel + ": the game keeps all 40");
            List<Difficulty> squareLevels = g.getBoard().getTrack().stream()
                    .map(Square::getQuestionLevel).filter(level -> level != null).toList();
            if (gameLevel == Difficulty.EASY) {
                assertTrue(squareLevels.isEmpty(), "the Easy board has no question squares");
            } else {
                assertEquals(Difficulty.values().length, squareLevels.stream().distinct().count(),
                        gameLevel + ": question squares of all three levels");
            }
            for (Difficulty level : squareLevels) {
                assertTrue(g.getQuestions().stream().anyMatch(q -> q.level() == level), level.toString());
            }
        }
        for (int id = 37; id <= 40; id++) {
            Question q = byId(loaded, id);
            assertTrue(loaded.stream().filter(o -> o.level() == q.level()).anyMatch(q::equals),
                    "question " + id + " is among the questions of its level");
        }
    }
}
