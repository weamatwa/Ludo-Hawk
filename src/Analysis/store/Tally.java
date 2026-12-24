package Analysis.store;

import java.util.List;

/**
 * What a player has done for coins in a game so far; a knockout adds up its rounds.
 *
 * @param captures opponents captured, partners not counted
 * @param answered keys of the questions answered correctly ({@link #key}), each once
 * @param helped whether a computer player played for them at any time
 */
public record Tally(int captures, List<String> answered, boolean helped) {

    public static final Tally NONE = new Tally(0, List.of(), false);

    public Tally {
        captures = Math.max(0, captures);
        answered = answered.stream().distinct().toList();
    }

    public Tally plus(Tally o) {
        List<String> all = new java.util.ArrayList<>(answered);
        all.addAll(o.answered);
        return new Tally(captures + o.captures, all, helped || o.helped);
    }

    /** A short key of a question's text (12 hex digits): the same question under another number is the same question. */
    public static String key(String questionText) {
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(questionText.strip()
                    .replaceAll("\\s+", " ").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(h, 0, 6);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
