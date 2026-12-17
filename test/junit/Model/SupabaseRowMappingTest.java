package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T3.11 (Samir): one row of public.questions as a game question, and a question as the body sent to the database
 * ({@link SupabaseQuestionStore#toQuestion}, {@link SupabaseQuestionStore#body}). In the database correct_answer is
 * 1 to 4; in the game it is answer index 0 to 3. A row the game can't use is left out (the load counts it).
 */
@DisplayName("Supabase rows and questions (SB-R)")
class SupabaseRowMappingTest {

    private Map<String, Object> row;

    @BeforeEach
    void validRow() {
        row = FakeSupabase.row(7, "Medium", "Which test level checks the whole system?",
                List.of("Unit", "Integration", "System", "Acceptance"), 3);
    }

    @Test
    @DisplayName("SB-R01: a valid row becomes the same question, with correct_answer 3 as answer index 2")
    void validRowIsRead() {
        Question q = SupabaseQuestionStore.toQuestion(row);
        assertNotNull(q);
        assertEquals(7, q.id());
        assertEquals(Difficulty.MEDIUM, q.level());
        assertEquals("Which test level checks the whole system?", q.text());
        assertEquals(List.of("Unit", "Integration", "System", "Acceptance"), q.answers());
        assertEquals(2, q.correctAnswer());
    }

    @ParameterizedTest(name = "correct_answer {0} is answer index {1}")
    @CsvSource({"1, 0", "4, 3"})
    @DisplayName("SB-R02: the lowest and highest correct_answer, 1 and 4, are answer index 0 and 3")
    void correctAnswerBoundaries(long stored, int index) {
        row.put("correct_answer", stored);
        assertEquals(index, SupabaseQuestionStore.toQuestion(row).correctAnswer());
    }

    @ParameterizedTest(name = "correct_answer {0}")
    @ValueSource(longs = {0, 5, -1, 100})
    @DisplayName("SB-R03: correct_answer outside 1 to 4 is left out")
    void correctAnswerOutOfRange(long stored) {
        row.put("correct_answer", stored);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @Test
    @DisplayName("SB-R04: a correct_answer that isn't a whole number (2.5) is left out")
    void fractionalCorrectAnswer() {
        row.put("correct_answer", 2.5);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {0, -3})
    @DisplayName("SB-R05: an id below 1 is left out")
    void idBelowOne(long id) {
        row.put("id", id);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @Test
    @DisplayName("SB-R06: id 1, the lowest id, is read")
    void lowestId() {
        row.put("id", 1L);
        assertEquals(1, SupabaseQuestionStore.toQuestion(row).id());
    }

    @Test
    @DisplayName("SB-R07: an id that isn't a whole number (1.5) is left out")
    void fractionalId() {
        row.put("id", 1.5);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @Test
    @DisplayName("SB-R08: an id sent as text (\"7\") is left out, not guessed")
    void idAsText() {
        row.put("id", "7");
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {"id", "level", "question", "answer_1", "answer_4", "correct_answer"})
    @DisplayName("SB-R09: a row missing a column is left out")
    void missingColumn(String column) {
        row.remove(column);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "{0} is null")
    @ValueSource(strings = {"level", "question", "answer_2"})
    @DisplayName("SB-R10: a row with a null value is left out")
    void nullValue(String column) {
        row.put(column, null);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "level \"{0}\" is {1}")
    @CsvSource({"Easy, EASY", "MEDIUM, MEDIUM", "' hard ', HARD"})
    @DisplayName("SB-R11: the level is read whatever its letter case and outer spaces")
    void levelSpelling(String stored, Difficulty expected) {
        row.put("level", stored);
        assertEquals(expected, SupabaseQuestionStore.toQuestion(row).level());
    }

    @ParameterizedTest(name = "level \"{0}\"")
    @ValueSource(strings = {"expert", "", "Easy Medium"})
    @DisplayName("SB-R12: a level that isn't Easy, Medium or Hard is left out")
    void unknownLevel(String stored) {
        row.put("level", stored);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "question \"{0}\"")
    @ValueSource(strings = {"", "   "})
    @DisplayName("SB-R13: an empty or blank question text is left out")
    void blankText(String text) {
        row.put("question", text);
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @Test
    @DisplayName("SB-R14: a blank answer is left out")
    void blankAnswer() {
        row.put("answer_3", "  ");
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @Test
    @DisplayName("SB-R15: two answers that are the same apart from letter case are left out")
    void sameAnswers() {
        row.put("answer_2", "unit");
        assertNull(SupabaseQuestionStore.toQuestion(row));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"מהי בדיקת יחידה?", "He said \"test\", then left", "a\\b, c; d", "line one\nline two",
            "Ludo 🎲 question"})
    @DisplayName("SB-R16: Hebrew, quotes, commas, backslashes, new lines and emoji survive being sent and read back")
    void textRoundTrip(String text) {
        Question q = new Question(0, text, Difficulty.HARD, List.of("א", "\"b\"", "c,d", "e\\f"), 1);
        Object parsed = Json.parse(SupabaseQuestionStore.body(q));
        @SuppressWarnings("unchecked")
        Map<String, Object> stored = new LinkedHashMap<>((Map<String, Object>) parsed);
        stored.put("id", 12L);
        Question back = SupabaseQuestionStore.toQuestion(stored);
        assertNotNull(back);
        assertEquals(text, back.text());
        assertEquals(q.answers(), back.answers());
        assertEquals(1, back.correctAnswer());
    }

    @Test
    @DisplayName("SB-R17: the body sent to the database never holds an id, so the database picks it")
    void bodyHasNoId() {
        Question q = new Question(41, "Which test level checks the whole system?", Difficulty.EASY,
                List.of("Unit", "Integration", "System", "Acceptance"), 2);
        @SuppressWarnings("unchecked")
        Map<String, Object> sent = (Map<String, Object>) Json.parse(SupabaseQuestionStore.body(q));
        assertFalse(sent.containsKey("id"));
        assertEquals(3L, ((Number) sent.get("correct_answer")).longValue(), "answer index 2 is sent as 3");
        assertEquals("easy", sent.get("level"), "lower case, as the database's check on level requires");
    }

    @Test
    @DisplayName("SB-R18: a very long question text (5,000 characters) is read in full")
    void longText() {
        String text = "Why? ".repeat(1000).trim();
        row.put("question", text);
        assertEquals(text, SupabaseQuestionStore.toQuestion(row).text());
    }
}
