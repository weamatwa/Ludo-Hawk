package Analysis.academy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BuiltInQuestions;
import Model.Question;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Hawk's Insight and the Nest's rules. */
class AcademyTest {

    private static final List<Question> BANK = BuiltInQuestions.all();

    @Test
    @DisplayName("every built-in question has one insight, short enough to read during a game")
    void allCovered() {
        assertEquals(BANK.size(), Insight.all().size());
        for (Question q : BANK) {
            Insight i = Insight.of(q);
            assertNotNull(i, q.text());
            assertEquals(q.id(), i.id());
            int words = i.why().split("\\s+").length;
            assertTrue(words >= 10 && words <= 50, q.id() + ": " + words + " words");
        }
    }

    @Test
    @DisplayName("the lecture and slides are the ones recorded in question_sources.md")
    void sources() throws Exception {
        String doc = Files.readString(Path.of("docs/questions/question_sources.md"));
        Matcher m = Pattern.compile("(?m)^\\| (\\d+) \\|.*\\| L(\\d), slides? ([^|(]+?) (?:\\([^|]*\\) )?\\|").matcher(doc);
        int seen = 0;
        while (m.find()) {
            Insight i = Insight.all().get(Integer.parseInt(m.group(1)) - 1);
            assertEquals(m.group(2) + ": " + m.group(3).replace('-', '–'), i.lecture() + ": " + i.slides(), "question " + i.id());
            seen++;
        }
        assertTrue(seen >= 36, "only " + seen + " rows were compared");
    }

    @Test
    @DisplayName("the list for checking says exactly what the game shows")
    void reviewSheet() throws Exception {
        String doc = Files.readString(Path.of("docs/questions/insights.md"));
        for (Insight i : Insight.all()) {
            assertTrue(doc.contains("- **Insight:** " + i.why()), "question " + i.id());
        }
    }

    @Test
    @DisplayName("an edited question gets no insight; shuffled answers and a new number keep it")
    void editedQuestion() {
        Question q = BANK.get(0);
        assertNull(Insight.of(new Question(q.id(), q.text() + "!", q.level(), q.answers(), q.correctAnswer())));
        assertNull(Insight.of(new Question(q.id(), q.text(), q.level(), q.answers(), (q.correctAnswer() + 1) % 4)));
        List<String> turned = List.of(q.answers().get(1), q.answers().get(0), q.answers().get(2), q.answers().get(3));
        int right = turned.indexOf(q.answers().get(q.correctAnswer()));
        assertEquals(1, Insight.of(new Question(99, q.text(), q.level(), turned, right)).id());
    }

    @Test
    @DisplayName("a missed question stays in the Nest until it is right twice in a row")
    void nest() {
        Nest nest = new Nest();
        Question a = BANK.get(3);
        Question b = BANK.get(7);
        nest.answered(a, true);
        assertTrue(nest.isEmpty(), "a right answer adds nothing");
        nest.answered(a, false);
        nest.answered(b, false);
        assertEquals(List.of(a, b), nest.waiting(BANK), "oldest first");
        nest.answered(a, true);
        nest.answered(a, false);
        nest.answered(a, true);
        assertTrue(nest.waiting(BANK).contains(a), "a miss starts the count again");
        nest.answered(a, true);
        assertEquals(List.of(b), nest.waiting(BANK));
    }

    @Test
    @DisplayName("a question that left the question file is not asked, and nothing breaks")
    void gone() {
        Nest nest = new Nest();
        nest.answered(BANK.get(0), false);
        assertTrue(nest.waiting(BANK.subList(1, 5)).isEmpty());
        assertFalse(nest.isEmpty());
    }

    @Test
    @DisplayName("the Nest survives being written as lines and read again; damaged lines are skipped")
    void lines() {
        Nest nest = new Nest();
        nest.answered(BANK.get(0), false);
        nest.answered(BANK.get(1), false);
        nest.answered(BANK.get(1), true);
        List<String> lines = new java.util.ArrayList<>(nest.toLines());
        assertEquals(lines, Nest.fromLines(lines).toLines());
        lines.addAll(List.of("", "no tab", "x\ttext", "7\ttoo many", "-1\ttoo few", "0\t"));
        assertEquals(nest.toLines(), Nest.fromLines(lines).toLines());
    }
}
