package Model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One multiple-choice question of the question bank (FR-27, SRS 3.6.1): its id, text, level, four answers and the
 * one correct answer. The level uses the same {@link Difficulty} as the question squares of the board
 * ({@link Square#getQuestionLevel()}), so a question square asks a question of its own level.
 * <p>
 * A question can hold anything, so the admin screen can show what was typed; {@link #problem()} says whether it may
 * go into the bank, and the question file never saves or loads one that may not (FR-45).
 *
 * @param correctAnswer index of the correct answer in {@code answers}, 0 to 3
 */
public record Question(int id, String text, Difficulty level, List<String> answers, int correctAnswer) {

    /** Every question has exactly this many answers (FR-27). */
    public static final int ANSWERS = 4;

    public Question {
        text = text == null ? "" : text.strip();
        List<String> cleaned = new ArrayList<>();
        if (answers != null) {
            for (String a : answers) {
                cleaned.add(a == null ? "" : a.strip());
            }
        }
        answers = List.copyOf(cleaned);
    }

    /** A question that isn't in the bank yet; the question file gives it its id when it is added. */
    public static Question draft(String text, Difficulty level, List<String> answers, int correctAnswer) {
        return new Question(0, text, level, answers, correctAnswer);
    }

    /** The same question with another id. */
    public Question withId(int newId) {
        return new Question(newId, text, level, answers, correctAnswer);
    }

    /** What's wrong with this question, or null if it can go into the bank (FR-27, FR-45). */
    public String problem() {
        if (id < 1) {
            return "the question id must be 1 or more";
        }
        if (text.isEmpty()) {
            return "the question has no text";
        }
        if (level == null) {
            return "the question has no level";
        }
        if (answers.size() != ANSWERS) {
            return "a question needs exactly " + ANSWERS + " answers";
        }
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < ANSWERS; i++) {
            if (answers.get(i).isEmpty()) {
                return "answer " + (i + 1) + " is empty";
            }
            if (!seen.add(answers.get(i).toLowerCase(Locale.ROOT))) {
                return "two answers are the same, so only one could be correct";
            }
        }
        if (correctAnswer < 0 || correctAnswer >= ANSWERS) {
            return "choose which of the " + ANSWERS + " answers is correct";
        }
        return null;
    }

    public boolean isValid() {
        return problem() == null;
    }

    /** Whether the answer at this index (0 to 3) is the correct one. */
    public boolean isCorrect(int answerIndex) {
        return answerIndex == correctAnswer;
    }

    public String correctAnswerText() {
        return answers.get(correctAnswer);
    }
}
