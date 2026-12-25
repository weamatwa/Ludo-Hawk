package Analysis.academy;

import Model.Question;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The questions a player missed. Each one waits here until it was answered right {@value #GOAL} times in a row, in a
 * game or in practice. Questions are remembered by their text, because the question file can give a number to another
 * question.
 */
public final class Nest {

    /** Right answers in a row that let a question go. */
    public static final int GOAL = 2;

    /** Question text to right answers in a row, oldest first. */
    private final Map<String, Integer> waiting = new LinkedHashMap<>();

    /** Takes note of one answer. */
    public void answered(Question q, boolean correct) {
        String key = key(q.text());
        if (!correct) {
            waiting.put(key, 0);
        } else if (waiting.containsKey(key) && waiting.merge(key, 1, Integer::sum) >= GOAL) {
            waiting.remove(key);
        }
    }

    /** The missed questions that are still in {@code bank}, oldest first. */
    public List<Question> waiting(List<Question> bank) {
        Map<String, Question> byText = new LinkedHashMap<>();
        for (Question q : bank) {
            byText.putIfAbsent(key(q.text()), q);
        }
        List<Question> out = new ArrayList<>();
        for (String text : waiting.keySet()) {
            if (byText.containsKey(text)) {
                out.add(byText.get(text));
            }
        }
        return out;
    }

    public boolean isEmpty() {
        return waiting.isEmpty();
    }

    /** One line per question: right answers in a row, a tab, the text. */
    public List<String> toLines() {
        return waiting.entrySet().stream().map(e -> e.getValue() + "\t" + e.getKey()).toList();
    }

    /** Reads {@link #toLines}; lines that make no sense are left out. */
    public static Nest fromLines(List<String> lines) {
        Nest nest = new Nest();
        for (String line : lines) {
            int tab = line.indexOf('\t');
            if (tab == 1 && line.charAt(0) >= '0' && line.charAt(0) < '0' + GOAL && !key(line).equals(
                    line.substring(0, 1))) {
                nest.waiting.put(key(line.substring(2)), line.charAt(0) - '0');
            }
        }
        return nest;
    }

    private static String key(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }
}
