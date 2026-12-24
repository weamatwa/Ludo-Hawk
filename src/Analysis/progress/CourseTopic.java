package Analysis.progress;

import Model.Question;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The course topic a question belongs to. The question bank has no topic column (its format is fixed by the course), so
 * the topic is read from the words of the question, and of its answers when the question alone doesn't tell.
 */
public enum CourseTopic {
    // the order matters: the first topic with a matching word is used, so the more specific words come first
    REVIEWS("Reviews and inspections", "inspection", "review session", "review guidelines", "walkthrough", "reviewed"),
    TESTING("Testing", "test", "fault", "cyclomatic", "flow graph", "boundary", "black-box", "white-box", "coverage", "stub",
            "verification", "validation"),
    ARCHITECTURE("Architecture and models", "architect", "mvc", "uml", "client-server", "context model", "layered",
            "component", "pipe"),
    REQUIREMENTS("Requirements and risk", "requirement", "elicitation", "risk", "user story", "use case", "goal?",
            "stakeholder"),
    DESIGN("Design and usability", "design", "pattern", "singleton", "observer", "usability", "norman", "coupling",
            "cohesion", "interface"),
    MAINTENANCE("Maintenance and evolution", "maintenance", "evolution", "refactor", "legacy", "regression"),
    METHODS("Development methods", "agile", "scrum", "sprint", "waterfall", "incremental", "process", "extreme",
            "delivery", "phase"),
    GENERAL("General");

    private final String label;
    private final List<String> words;

    CourseTopic(String label, String... words) {
        this.label = label;
        this.words = List.of(words);
    }

    public static CourseTopic of(Question question) {
        CourseTopic byText = of(question.text());
        return byText != GENERAL ? byText : of(String.join(" ", question.answers()));
    }

    private static CourseTopic of(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (CourseTopic topic : values()) {
            if (topic.words.stream().anyMatch(lower::contains)) {
                return topic;
            }
        }
        return GENERAL;
    }

    /** The topics these questions ask about, without {@link #GENERAL}. */
    public static Set<CourseTopic> in(List<Question> questions) {
        Set<CourseTopic> out = EnumSet.noneOf(CourseTopic.class);
        questions.forEach(q -> out.add(of(q)));
        out.remove(GENERAL);
        return out;
    }

    public String title() {
        return label;
    }
}
