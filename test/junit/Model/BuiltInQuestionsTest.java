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
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.7 / T3.9: the built-in question bank (FR-27, answer 58) and creating questions.csv from it when the file is missing.
 */
class BuiltInQuestionsTest {

    private static final List<Question> BANK = BuiltInQuestions.all();

    @Test
    @DisplayName("at least 30 questions: 40, 13 easy, 14 medium and 13 hard, all valid (FR-27, answer 58, T3.9)")
    void countsAndLevels() {
        assertEquals(40, BANK.size());
        assertTrue(BANK.size() >= 30);
        Map<Difficulty, Integer> perLevel = new EnumMap<>(Difficulty.class);
        for (Question q : BANK) {
            assertNull(q.problem(), "question " + q.id() + ": " + q.problem());
            perLevel.merge(q.level(), 1, Integer::sum);
        }
        assertEquals(Map.of(Difficulty.EASY, 13, Difficulty.MEDIUM, 14, Difficulty.HARD, 13), perLevel);
    }

    @Test
    @DisplayName("ids 1 to 40, no question asked twice, four different answers and exactly one correct")
    void noDuplicates() {
        Set<String> texts = new HashSet<>();
        for (int i = 0; i < BANK.size(); i++) {
            Question q = BANK.get(i);
            assertEquals(i + 1, q.id());
            assertTrue(texts.add(q.text().toLowerCase(Locale.ROOT)), "repeated question: " + q.text());
            assertEquals(4, q.answers().size());
            assertEquals(4, q.answers().stream().map(a -> a.toLowerCase(Locale.ROOT)).distinct().count(), q.text());
            assertTrue(q.correctAnswer() >= 0 && q.correctAnswer() < 4);
            long correct = Stream.of(0, 1, 2, 3).filter(q::isCorrect).count();
            assertEquals(1, correct, q.text());
        }
    }

    @Test
    @DisplayName("the correct answer isn't always in the same place: each of the 4 places is used at least 6 times")
    void correctAnswersAreSpread() {
        int[] count = new int[4];
        BANK.forEach(q -> count[q.correctAnswer()]++);
        for (int place = 0; place < 4; place++) {
            assertTrue(count[place] >= 6, "answer " + (place + 1) + " is correct " + count[place] + " times");
        }
    }

    @Test
    @DisplayName("every text is one line, so the file stays safe to edit in Excel (T2.6 limit)")
    void singleLine() {
        for (Question q : BANK) {
            assertFalse(q.text().contains("\n") || q.text().contains("\r"), q.text());
            for (String a : q.answers()) {
                assertFalse(a.contains("\n") || a.contains("\r"), a);
            }
        }
    }

    @Test
    @DisplayName("a missing questions.csv is created with the built-in questions, reads back the same, and leaves no temp file")
    void createdWhenMissing(@TempDir Path dir) throws Exception {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        QuestionBankFile file = new QuestionBankFile(f);
        assertTrue(file.createIfMissing(BANK));
        CsvFileStore.Rows<Question> rows = file.load();
        assertNull(rows.error());
        assertEquals(0, rows.skippedRows());
        assertEquals(BANK, rows.records());
        String text = Files.readString(f, StandardCharsets.UTF_8);
        assertTrue(text.startsWith("id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\r\n"), "the header");
        assertEquals(BANK.size() + 1, text.split("\r\n").length, "one line per question plus the header");
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(Set.of(f, dir.resolve("questions.csv.lock")), Set.copyOf(files.toList()),
                    "only questions.csv and its write lock are in the folder");
        }
    }

    @Test
    @DisplayName("an existing questions.csv is never overwritten: valid, empty or damaged, it stays byte for byte")
    void neverOverwrites(@TempDir Path dir) throws Exception {
        byte[][] contents = {
            "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\r\n1,easy,Q,a,b,c,d,1\r\n"
                .getBytes(StandardCharsets.UTF_8),
            new byte[0],
            "foo,bar\nbroken".getBytes(StandardCharsets.UTF_8),
        };
        for (int i = 0; i < contents.length; i++) {
            Path folder = Files.createDirectories(dir.resolve("case" + i));
            Path f = folder.resolve(QuestionBankFile.FILE_NAME);
            Files.write(f, contents[i]);
            assertFalse(new QuestionBankFile(f).createIfMissing(BANK));
            assertArrayEquals(contents[i], Files.readAllBytes(f));
            try (Stream<Path> files = Files.list(folder)) {
                assertEquals(1, files.count(), "no temp file left");
            }
        }
        Path asFolder = dir.resolve("folder").resolve(QuestionBankFile.FILE_NAME);
        Files.createDirectories(asFolder);
        assertFalse(new QuestionBankFile(asFolder).createIfMissing(BANK), "a folder named questions.csv is left alone");
        assertTrue(Files.isDirectory(asFolder));
    }

    @Test
    @DisplayName("a missing folder: the file can't be created, a clear error, and nothing is created")
    void cannotCreate(@TempDir Path dir) {
        Path f = dir.resolve("missing-folder").resolve(QuestionBankFile.FILE_NAME);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> new QuestionBankFile(f).createIfMissing(BANK));
        assertTrue(e.getMessage().startsWith("The question file questions.csv was missing and couldn't be created"),
                e.getMessage());
        assertFalse(Files.exists(f.getParent()));
    }

    @Test
    @DisplayName("an invalid question is never written")
    void invalidRefused(@TempDir Path dir) {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        Question bad = new Question(1, "", Difficulty.EASY, List.of("a", "b", "c", "d"), 0);
        assertThrows(IllegalArgumentException.class, () -> new QuestionBankFile(f).createIfMissing(List.of(bad)));
        assertFalse(Files.exists(f));
    }

    @Test
    @DisplayName("the created bank works in a game: every question square of a Hard board gets a question of its level")
    void worksInAGame() {
        Game g = new Game(Difficulty.HARD, List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED)));
        g.start();
        g.useQuestions(BANK);
        assertEquals(BANK, g.getQuestions(), "the game keeps all 40: none is filtered out as invalid");
        for (Difficulty level : Difficulty.values()) {
            long squares = g.getBoard().getTrack().stream().filter(s -> s.getQuestionLevel() == level).count();
            long questions = BANK.stream().filter(q -> q.level() == level).count();
            assertEquals(3, squares, "a Hard board has 3 question squares of each level");
            assertTrue(questions >= 4 * squares, level + ": enough questions that one game rarely repeats");
        }
    }
}
