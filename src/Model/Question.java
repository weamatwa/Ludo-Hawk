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
        text = cleanText(text);
        List<String> cleaned = new ArrayList<>();
        if (answers != null) {
            for (String a : answers) {
                cleaned.add(cleanText(a));
            }
        }
        answers = List.copyOf(cleaned);
    }

    /** Strips surrounding space, keeping a leading tab or carriage return in the question file (FR-45). */
    private static String cleanText(String text) {
        if (text == null) {
            return "";
        }
        return text.startsWith("\t") || text.startsWith("\r") ? text.stripTrailing() : text.strip();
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
        if (visible(text).isEmpty()) {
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
            String answer = visible(answers.get(i));
            if (answer.isEmpty()) {
                return "answer " + (i + 1) + " is empty";
            }
            if (!seen.add(answer.toLowerCase(Locale.ROOT))) {
                return "two answers are the same, so only one could be correct";
            }
        }
        if (correctAnswer < 0 || correctAnswer >= ANSWERS) {
            return "choose which of the " + ANSWERS + " answers is correct";
        }
        if (brokenCharacter(text) || answers.stream().anyMatch(Question::brokenCharacter)) {
            return "the text has a broken character that can't be saved; type it again";
        }
        return null;
    }

    /** Whether the text holds half of a character pair (a lone surrogate), which can't be written as UTF-8. */
    private static boolean brokenCharacter(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                i++;
            } else if (Character.isSurrogate(c)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The text without invisible characters at either end: white space, other space characters such as the
     * non-breaking space (U+00A0), format characters such as the zero-width space (U+200B), blank fillers such as
     * U+3164 and U+2800, and combining marks with nothing to sit on. A text that is only such characters shows
     * nothing, so it counts as empty (FR-45).
     */
    static String visible(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && invisible(text.charAt(start))) {
            start++;
        }
        while (end > start && invisible(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    /** A character that shows nothing by itself. */
    static boolean invisible(char c) {
        int type = Character.getType(c);
        return Character.isWhitespace(c) || Character.isSpaceChar(c) || type == Character.FORMAT
                || type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || c == '\u115F' || c == '\u1160' || c == '\u3164' || c == '\uFFA0' || c == '\u2800';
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
