package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** T2.6: a question of the bank has text, a level, four answers and exactly one correct answer (FR-27, FR-45). */
@DisplayName("Question model (FR-27, FR-45)")
class QuestionTest {

    static final List<String> ANSWERS = List.of("Model View Controller", "Many Visual Classes", "Main View Code", "Model Video Control");

    static Question question(int id, Difficulty level) {
        return new Question(id, "What does MVC stand for?", level, ANSWERS, 0);
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("a complete question is valid at every level, the same levels as the board's question squares")
    void validAtEveryLevel(Difficulty level) {
        Question q = question(1, level);
        assertNull(q.problem());
        assertTrue(q.isValid());
        assertEquals(level, q.level());
        assertEquals(4, q.answers().size());
    }

    @Test
    @DisplayName("exactly one answer is correct")
    void oneCorrectAnswer() {
        Question q = new Question(3, "Which is a creational pattern?", Difficulty.MEDIUM,
                List.of("Observer", "Factory Method", "Strategy", "Template Method"), 1);
        assertEquals("Factory Method", q.correctAnswerText());
        long correct = 0;
        for (int i = 0; i < Question.ANSWERS; i++) {
            if (q.isCorrect(i)) {
                correct++;
            }
        }
        assertEquals(1, correct);
    }

    @Test
    @DisplayName("a question without text, level, four answers or a correct answer is refused, with the reason (FR-45)")
    void incompleteQuestionsAreRefused() {
        assertProblem(new Question(1, "  ", Difficulty.EASY, ANSWERS, 0), "no text");
        assertProblem(new Question(1, null, Difficulty.EASY, ANSWERS, 0), "no text");
        assertProblem(new Question(1, "Q?", null, ANSWERS, 0), "no level");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, ANSWERS.subList(0, 3), 0), "exactly 4 answers");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, List.of("a", "b", "c", "d", "e"), 0), "exactly 4 answers");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, null, 0), "exactly 4 answers");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, List.of("a", " ", "c", "d"), 0), "answer 2 is empty");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, Arrays.asList("a", "b", null, "d"), 0), "answer 3 is empty");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, ANSWERS, -1), "is correct");
        assertProblem(new Question(1, "Q?", Difficulty.EASY, ANSWERS, 4), "is correct");
    }

    @Test
    @DisplayName("two answers that are the same are refused, so only one answer can be the correct one")
    void sameAnswerTwiceIsRefused() {
        assertProblem(new Question(1, "Q?", Difficulty.HARD, List.of("Yes", "no", "YES", "maybe"), 0), "the same");
    }

    @Test
    @DisplayName("a draft has no id yet, so it can't go into the bank until the file gives it one")
    void draftsNeedAnId() {
        Question draft = Question.draft("Q?", Difficulty.EASY, ANSWERS, 2);
        assertEquals(0, draft.id());
        assertProblem(draft, "id");
        Question added = draft.withId(7);
        assertEquals(7, added.id());
        assertEquals(draft.text(), added.text());
        assertEquals(draft.answers(), added.answers());
        assertEquals(2, added.correctAnswer());
        assertTrue(added.isValid());
    }

    @Test
    @DisplayName("spaces around texts are dropped and the answers can't be changed from outside")
    void textsAreCleanedAndCopied() {
        List<String> answers = new ArrayList<>(List.of(" a ", "b", "c", "d"));
        Question q = new Question(1, "  Hebrew: מה זה MVC?  ", Difficulty.EASY, answers, 0);
        answers.set(1, "changed");
        assertEquals("Hebrew: מה זה MVC?", q.text());
        assertEquals(List.of("a", "b", "c", "d"), q.answers());
        assertThrows(UnsupportedOperationException.class, () -> q.answers().set(0, "x"));
    }

    private static void assertProblem(Question q, String expectedPart) {
        String problem = q.problem();
        assertNotNull(problem, q + " should be refused");
        assertTrue(problem.contains(expectedPart), "'" + problem + "' should mention '" + expectedPart + "'");
        assertFalse(q.isValid());
    }
}
