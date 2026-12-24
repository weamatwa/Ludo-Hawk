package View.skybound.app;

import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The interface in English, Hebrew or Arabic. The game writes English everywhere; a label or button made with
 * {@link Ui} looks its text up here at the last moment, so no other class knows there are languages. The course's
 * questions, their answers and what players type are never translated.
 * <p>
 * A text is looked up as a whole, then line by line and between the dots ("EASY  ·  TEAMS"), then by sentences with a
 * gap: <code>{}</code> stands for any words (looked up too) and <code>#</code> for a number. What isn't found stays
 * English.
 */
public final class Words {

    private static final String KEY = "words.en";
    private static final String SHOWN = "words.shown";
    private static final String TURNS = "words.turns";
    private static final int REMEMBERED = 3000;

    private record Sentence(Pattern pattern, String to, int fixed) { }

    private static final Map<String, Map<String, String>> EXACT = new HashMap<>();
    private static final Map<String, List<Sentence>> SENTENCES = new HashMap<>();
    private static final Map<String, String> known = new HashMap<>();
    private static String language = "en";

    static {
        for (String l : List.of("he", "ar")) {
            EXACT.put(l, new HashMap<>());
            SENTENCES.put(l, new ArrayList<>());
        }
        for (String part : WordList.parts()) {
            part.lines().filter(x -> !x.isBlank()).forEach(line -> {
                String[] f = line.split("\\|");
                add("he", f[0], f[1]);
                add("ar", f[0], f[2]);
            });
        }
        SENTENCES.values().forEach(s -> s.sort(Comparator.comparingInt(Sentence::fixed).reversed()));
    }

    private Words() {
    }

    private static void add(String l, String en, String to) {
        if (!en.contains("{}") && !en.contains("#")) {
            EXACT.get(l).put(en.toLowerCase(Locale.ROOT), to);
            return;
        }
        StringBuilder p = new StringBuilder();
        Matcher gaps = Pattern.compile("\\{}|#").matcher(en);
        int at = 0;
        while (gaps.find()) {
            p.append(Pattern.quote(en.substring(at, gaps.start())))
                    .append(gaps.group().equals("#") ? "(\\d[\\d:.%/]*)" : "(.+?)");
            at = gaps.end();
        }
        p.append(Pattern.quote(en.substring(at)));
        SENTENCES.get(l).add(new Sentence(Pattern.compile(p.toString(), Pattern.CASE_INSENSITIVE), to,
                en.replaceAll("\\{}|#", "").length()));
    }

    /** {@code en} in every language. */
    static List<String> all(String en) {
        List<String> out = new ArrayList<>(List.of(en));
        EXACT.values().forEach(m -> out.add(m.getOrDefault(en.toLowerCase(Locale.ROOT), en)));
        return out;
    }

    /** From now on texts are in {@code l}: "en", "he" or "ar". What is already on screen changes with {@link #refresh}. */
    public static void use(String l) {
        language = EXACT.containsKey(l) ? l : "en";
        known.clear();
    }

    public static String language() {
        return language;
    }

    public static boolean rightToLeft() {
        return !language.equals("en");
    }

    /** {@code en} in the chosen language. */
    public static String t(String en) {
        if (en == null || en.isBlank() || language.equals("en")) {
            return en;
        }
        String found = known.get(en);
        if (found == null) {
            found = look(en, 0);
            if (known.size() > REMEMBERED) {
                known.clear();
            }
            known.put(en, found);
        }
        return found;
    }

    private static String look(String en, int depth) {
        String whole = EXACT.get(language).get(en.strip().toLowerCase(Locale.ROOT));
        if (whole != null) {
            return whole;
        }
        for (String between : new String[]{"\n", "  ·  "}) {
            if (en.contains(between)) {
                List<String> parts = new ArrayList<>();
                for (String s : en.split(Pattern.quote(between), -1)) {
                    parts.add(s.isBlank() ? s : look(s, depth));
                }
                return String.join(between, parts);
            }
        }
        if (depth < 3) {
            for (Sentence s : SENTENCES.get(language)) {
                Matcher m = s.pattern.matcher(en);
                if (m.matches()) {
                    String out = s.to;
                    for (int i = 1; i <= m.groupCount(); i++) {
                        out = out.replace("{" + i + "}", look(m.group(i), depth + 1));
                    }
                    return out;
                }
            }
        }
        return en;
    }

    /** Keeps the text of {@code l} in the chosen language, now and whenever the game changes it. */
    static <T extends Labeled> T follow(T l) {
        l.textProperty().addListener((o, was, is) -> write(l, is));
        write(l, l.getText());
        return l;
    }

    private static void write(Labeled l, String text) {
        if (text == null || text.equals(l.getProperties().get(SHOWN))) {
            return;
        }
        l.getProperties().put(KEY, text);
        String to = t(text);
        l.getProperties().put(SHOWN, to);
        if (!to.equals(text)) {
            l.setText(to);
        }
    }

    /** What the game wrote on {@code l}, in English. */
    static String written(Labeled l) {
        Object en = l.getProperties().get(KEY);
        return en == null ? l.getText() : (String) en;
    }

    /** {@code n} is laid out in the direction of the language, now and when it changes. */
    static <T extends Node> T turns(T n) {
        n.getProperties().put(TURNS, true);
        turn(n);
        return n;
    }

    private static void turn(Node n) {
        n.setNodeOrientation(rightToLeft() ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
    }

    /** Writes everything in {@code root} again after {@link #use}. */
    public static void refresh(Node root) {
        if (root.getProperties().containsKey(TURNS)) {
            turn(root);
        }
        if (root instanceof Labeled l && l.getProperties().get(KEY) instanceof String en) {
            String to = t(en);
            l.getProperties().put(SHOWN, to);
            l.setText(to);
        }
        if (root instanceof Labeled l && l.getTooltip() != null
                && l.getTooltip().getProperties().get(KEY) instanceof String en) {
            l.getTooltip().setText(t(en));
        }
        if (root instanceof Labeled l && l.getSkin() == null && l.getGraphic() != null) {
            refresh(l.getGraphic()); // not among the children before it was first on screen
        }
        if (root instanceof javafx.scene.control.ScrollPane s && s.getContent() != null) {
            refresh(s.getContent());
        } else if (root instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(Words::refresh);
        }
    }

    /** What is on screen in {@code root} and has no translation; to find what is missing. */
    public static java.util.Set<String> untranslated(Node root) {
        java.util.Set<String> out = new java.util.TreeSet<>();
        if (root.isVisible() && root instanceof Labeled l && l.getProperties().get(KEY) instanceof String en
                && en.matches("(?s).*[A-Za-z]{2}.*") && t(en).equals(en)) {
            out.add(en);
        }
        if (root.isVisible() && root instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(n -> out.addAll(untranslated(n)));
        }
        return out;
    }

    static javafx.scene.control.Tooltip tip(String en) {
        javafx.scene.control.Tooltip t = new javafx.scene.control.Tooltip(t(en));
        t.getProperties().put(KEY, en);
        return t;
    }
}
