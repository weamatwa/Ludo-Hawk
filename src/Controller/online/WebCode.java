package Controller.online;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * The code of a room on the game server: six letters and digits, a billion possible ones, so nobody gets into a room by
 * guessing. A room on the same Wi-Fi has a {@link RoomCode} of nine.
 */
public final class WebCode {

    private static final String LETTERS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final int LENGTH = 6;

    private WebCode() {
    }

    public static String random() {
        SecureRandom r = new SecureRandom();
        StringBuilder s = new StringBuilder();
        while (s.length() < LENGTH) {
            s.append(LETTERS.charAt(r.nextInt(LETTERS.length())));
        }
        return s.toString();
    }

    /** The code in {@code text}, however it was typed (small letters, a dash, O for 0), or null if it isn't one. */
    public static String parse(String text) {
        String t = text == null ? "" : text.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "").replace('O', '0')
                .replace('I', '1').replace('L', '1');
        return t.length() == LENGTH && t.chars().allMatch(c -> LETTERS.indexOf(c) >= 0) ? t : null;
    }

    /** For example "K7M-3QX". */
    public static String show(String code) {
        return code.substring(0, 3) + "-" + code.substring(3);
    }
}
