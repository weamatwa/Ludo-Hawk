package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T2.12: editing and deleting questions in questions.csv (FR-46, FR-47, NFR-04), on top of the T2.6 file. */
class QuestionBankEditTest {

    @TempDir
    Path dir;

    private static final List<Question> BANK = BuiltInQuestions.all();

    private QuestionBankFile bankWith(List<Question> questions) throws Exception {
        QuestionBankFile file = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
        assertTrue(file.createIfMissing(questions));
        return file;
    }

    private static Question edited(Question q, String text) {
        return Question.draft(text, q.level(), q.answers(), q.correctAnswer());
    }

    private static List<Question> firstOfEachLevelAnd(int count) {
        return new ArrayList<>(BANK.subList(0, count));
    }

    @Test
    @DisplayName("an edit keeps the question's id and place; every other question stays as it was")
    void editKeepsIdAndPlace() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        Question q = BANK.get(9);
        Question saved = file.update(q, Question.draft("Which technique studies real work in its setting?", Difficulty.MEDIUM,
                List.of("Ethnography", "Interviews", "Use cases", "Reviews"), 0), false);
        assertEquals(q.id(), saved.id());
        List<Question> after = file.load().records();
        assertEquals(BANK.size(), after.size());
        assertEquals(saved, after.get(9));
        for (int i = 0; i < BANK.size(); i++) {
            if (i != 9) {
                assertEquals(BANK.get(i), after.get(i));
            }
        }
    }

    @Test
    @DisplayName("an invalid edit isn't saved and the file stays byte for byte (FR-46)")
    void invalidEditRefused() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        byte[] before = Files.readAllBytes(file.getPath());
        Question q = BANK.get(0);
        List<Question> bad = List.of(
                edited(q, "   "),
                Question.draft(q.text(), null, q.answers(), q.correctAnswer()),
                Question.draft(q.text(), q.level(), List.of("a", "b", "c", ""), 0),
                Question.draft(q.text(), q.level(), List.of("a", "b", "A", "d"), 0),
                Question.draft(q.text(), q.level(), q.answers(), -1));
        for (Question b : bad) {
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> file.update(q, b, false));
            assertTrue(e.getMessage().startsWith("The question wasn't changed: "), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(file.getPath()));
        }
    }

    @Test
    @DisplayName("a question changed or removed in the file since it was shown is never overwritten")
    void staleQuestionRefused() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        Question shown = BANK.get(3);
        List<Question> meanwhile = new ArrayList<>(BANK);
        meanwhile.set(3, edited(shown, "Changed by someone else").withId(shown.id()));
        file.saveAll(meanwhile);
        byte[] before = Files.readAllBytes(file.getPath());
        QuestionBankException changed = assertThrows(QuestionBankException.class,
                () -> file.update(shown, edited(shown, "My edit"), false));
        assertTrue(changed.getMessage().contains("was changed in the question file"), changed.getMessage());
        assertThrows(QuestionBankException.class, () -> file.delete(shown, false));
        assertArrayEquals(before, Files.readAllBytes(file.getPath()));

        Question gone = new Question(99, "Not in the file", Difficulty.EASY, BANK.get(0).answers(), 0);
        QuestionBankException missing = assertThrows(QuestionBankException.class,
                () -> file.update(gone, edited(gone, "x"), false));
        assertTrue(missing.getMessage().contains("is no longer in the question file"), missing.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file.getPath()));
    }

    @Test
    @DisplayName("a delete removes exactly that question; ids of the others don't change")
    void deleteRemovesOne() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        file.delete(BANK.get(5), false);
        List<Question> expected = new ArrayList<>(BANK);
        expected.remove(5);
        assertEquals(expected, file.load().records());
        Question next = file.add(Question.draft("New one?", Difficulty.HARD, BANK.get(0).answers(), 1));
        assertEquals(41, next.id(), "a new question never reuses a deleted id while higher ids exist");
    }

    @Test
    @DisplayName("a delete that would leave fewer than 30 questions is refused, and the file isn't changed (FR-47)")
    void deleteKeepsThirty() throws Exception {
        QuestionBankFile file = bankWith(firstOfEachLevelAnd(30));
        byte[] before = Files.readAllBytes(file.getPath());
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> file.delete(BANK.get(0), false));
        assertTrue(e.getMessage().contains("at least 30 questions"), e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file.getPath()));
    }

    @Test
    @DisplayName("deleting the last question of a level is refused (FR-47)")
    void deleteKeepsEveryLevel() throws Exception {
        List<Question> questions = new ArrayList<>();
        int id = 1;
        for (Question q : BANK) {
            if (q.level() != Difficulty.HARD) {
                questions.add(q.withId(id++));
            }
        }
        for (Question q : BANK) {
            if (q.level() == Difficulty.EASY && questions.size() < 34) {
                questions.add(Question.draft("Copy " + id + ": " + q.text(), q.level(), q.answers(), q.correctAnswer()).withId(id++));
            }
        }
        Question lastHard = new Question(id, "The only hard question", Difficulty.HARD, BANK.get(0).answers(), 0);
        questions.add(lastHard);
        QuestionBankFile file = bankWith(questions);
        byte[] before = Files.readAllBytes(file.getPath());
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> file.delete(lastHard, false));
        assertTrue(e.getMessage().contains("last hard question"), e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file.getPath()));
    }

    @Test
    @DisplayName("an edit can't move the last question of a level to another level; its text can still change (FR-47)")
    void editKeepsEveryLevel() throws Exception {
        List<Question> questions = new ArrayList<>();
        int id = 1;
        for (Question q : BANK) {
            if (q.level() != Difficulty.HARD) {
                questions.add(q.withId(id++));
            }
        }
        Question lastHard = new Question(id, "The only hard question", Difficulty.HARD, BANK.get(0).answers(), 0);
        questions.add(lastHard);
        QuestionBankFile file = bankWith(questions);
        byte[] before = Files.readAllBytes(file.getPath());
        for (Difficulty other : List.of(Difficulty.EASY, Difficulty.MEDIUM)) {
            QuestionBankException e = assertThrows(QuestionBankException.class, () -> file.update(lastHard,
                    Question.draft(lastHard.text(), other, lastHard.answers(), 0), false));
            assertTrue(e.getMessage().startsWith("The question wasn't changed: it is the last hard question"), e.getMessage());
            assertArrayEquals(before, Files.readAllBytes(file.getPath()));
        }
        Question reworded = file.update(lastHard, edited(lastHard, "Still the only hard question"), false);
        assertEquals(reworded, file.load().records().get(questions.size() - 1));

        Question easy = questions.get(0);
        Question moved = file.update(easy, Question.draft(easy.text(), Difficulty.HARD, easy.answers(), easy.correctAnswer()), false);
        assertEquals(Difficulty.HARD, file.load().records().get(0).level(), "a level with others left can give one away");
        assertEquals(easy.id(), moved.id());
    }

    @Test
    @DisplayName("rows that can't be read stop an edit or delete, unless the admin chose to drop them; then they are kept aside")
    void unreadableRows() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        String broken = "99,easy,Broken row with no answers\r\n";
        Files.writeString(file.getPath(), Files.readString(file.getPath()) + broken, StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file.getPath());
        Question q = BANK.get(0);
        QuestionBankException e = assertThrows(QuestionBankException.class, () -> file.update(q, edited(q, "Edited?"), false));
        assertTrue(e.getMessage().contains("line 42"), e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(file.getPath()));

        file.update(q, edited(q, "Edited?"), true);
        assertEquals("Edited?", file.load().records().get(0).text());
        assertEquals(0, file.load().skippedRows());
        Path dropped = dir.resolve(QuestionBankFile.FILE_NAME + ".dropped.txt");
        assertTrue(Files.readString(dropped).contains("Broken row with no answers"));
    }

    @Test
    @DisplayName("a file that can't be read at all is never changed, and the error says why (NFR-04)")
    void damagedFileUntouched() throws Exception {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        byte[] damaged = "not,the,header\r\n1,easy,Q,a,b,c,d,1\r\n".getBytes(StandardCharsets.UTF_8);
        Files.write(f, damaged);
        QuestionBankFile file = new QuestionBankFile(f);
        assertThrows(QuestionBankException.class, () -> file.update(BANK.get(0), BANK.get(0), false));
        assertThrows(QuestionBankException.class, () -> file.delete(BANK.get(0), true));
        assertArrayEquals(damaged, Files.readAllBytes(f));
    }

    @Test
    @DisplayName("isMissing is true only while nothing is at the path")
    void missing() throws Exception {
        QuestionBankFile file = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
        assertTrue(file.isMissing());
        file.createIfMissing(BANK);
        assertFalse(file.isMissing());
    }

    @Test
    @DisplayName("editing and deleting never change the built-in questions")
    void builtInBankUnchanged() throws Exception {
        QuestionBankFile file = bankWith(BANK);
        file.update(BANK.get(0), edited(BANK.get(0), "Edited"), false);
        file.delete(BANK.get(1), false);
        assertEquals(40, BuiltInQuestions.all().size());
        assertEquals(BANK, BuiltInQuestions.all());
    }
}
