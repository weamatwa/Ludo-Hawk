package Analysis.progress;

import Model.Question;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** What each player on this computer has learned: right answers by course topic, and the trophies. */
public final class Logbook {

    /** Answers in one topic. */
    public record Score(int right, int total) {
        public double share() {
            return total == 0 ? 0 : (double) right / total;
        }
    }

    /** From this many answers on, a topic can be called the weakest. */
    static final int ENOUGH = 3;
    private static final int MOST = 1_000_000;

    private static final class Page {
        String name;
        final Map<CourseTopic, Score> topics = new EnumMap<>(CourseTopic.class);
        final Set<Trophy> trophies = EnumSet.noneOf(Trophy.class);
    }

    /** By name; capitals and spaces do not matter, as in the leagues. */
    private final Map<String, Page> pages = new TreeMap<>();

    public void answered(String name, Question q, boolean correct) {
        if (key(name).isEmpty()) {
            return;
        }
        Page p = page(name);
        p.topics.merge(CourseTopic.of(q), new Score(correct ? 1 : 0, 1), (a, b) -> a.total() >= MOST ? a
                : new Score(a.right() + b.right(), a.total() + b.total()));
    }

    /**
     * Adds what {@code earned} brings, and what the answers so far bring. Returns only what is new.
     *
     * @param asked the topics the question bank has; a topic without questions can't be asked of anyone
     */
    public Set<Trophy> award(String name, Collection<Trophy> earned, Set<CourseTopic> asked) {
        Set<Trophy> fresh = EnumSet.noneOf(Trophy.class);
        if (key(name).isEmpty()) {
            return fresh;
        }
        fresh.addAll(earned);
        if (total(name).right() >= Trophy.SCHOLAR_ANSWERS) {
            fresh.add(Trophy.SCHOLAR);
        }
        if (!asked.isEmpty() && asked.stream().allMatch(t -> topic(name, t).right() > 0)) {
            fresh.add(Trophy.ALL_TOPICS);
        }
        Page p = page(name);
        fresh.removeAll(p.trophies);
        p.trophies.addAll(fresh);
        return fresh;
    }

    /** Everyone with something in the logbook, by name. */
    public List<String> names() {
        return pages.values().stream().map(p -> p.name).toList();
    }

    public Score topic(String name, CourseTopic topic) {
        Page p = pages.get(key(name));
        return p == null ? new Score(0, 0) : p.topics.getOrDefault(topic, new Score(0, 0));
    }

    public Score total(String name) {
        int right = 0;
        int total = 0;
        for (CourseTopic t : CourseTopic.values()) {
            right += topic(name, t).right();
            total += topic(name, t).total();
        }
        return new Score(right, total);
    }

    /** The topic with the smallest share of right answers, or null while nothing is missed often enough to tell. */
    public CourseTopic weakest(String name) {
        CourseTopic weakest = null;
        for (CourseTopic t : CourseTopic.values()) {
            Score s = topic(name, t);
            if (t != CourseTopic.GENERAL && s.total() >= ENOUGH && s.right() < s.total()
                    && (weakest == null || s.share() < topic(name, weakest).share())) {
                weakest = t;
            }
        }
        return weakest;
    }

    public Set<Trophy> trophies(String name) {
        Page p = pages.get(key(name));
        return p == null ? Set.of() : Set.copyOf(p.trophies);
    }

    private Page page(String name) {
        Page p = pages.computeIfAbsent(key(name), k -> new Page());
        if (p.name == null) {
            p.name = clean(name);
        }
        return p;
    }

    private static String clean(String name) {
        return name == null ? "" : name.strip().replaceAll("\\s+", " ");
    }

    private static String key(String name) {
        return clean(name).toLowerCase(Locale.ROOT);
    }

    /** Lines of "topic NAME right total player" and "trophy NAME player". */
    public List<String> toLines() {
        List<String> out = new ArrayList<>();
        for (Page p : pages.values()) {
            p.topics.forEach((t, s) -> out.add("topic " + t.name() + " " + s.right() + " " + s.total() + " " + p.name));
            p.trophies.forEach(t -> out.add("trophy " + t.name() + " " + p.name));
        }
        return out;
    }

    /** Reads the lines back; a damaged line is left out and the rest is kept. */
    public static Logbook fromLines(List<String> lines) {
        Logbook b = new Logbook();
        for (String line : lines) {
            try {
                if (line.startsWith("topic ")) {
                    String[] f = line.split(" ", 5);
                    CourseTopic topic = CourseTopic.valueOf(f[1]);
                    int right = Integer.parseInt(f[2]);
                    int total = Integer.parseInt(f[3]);
                    if (right >= 0 && right <= total && total > 0 && total <= MOST && !key(f[4]).isEmpty()) {
                        b.page(f[4]).topics.put(topic, new Score(right, total));
                    }
                } else if (line.startsWith("trophy ")) {
                    String[] f = line.split(" ", 3);
                    Trophy trophy = Trophy.valueOf(f[1]);
                    if (!key(f[2]).isEmpty()) {
                        b.page(f[2]).trophies.add(trophy);
                    }
                }
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                // a damaged line
            }
        }
        return b;
    }
}
