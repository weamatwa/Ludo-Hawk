package Controller.online;

/** What a chat message may be: one line of ordinary text, not too long. */
public final class ChatText {

    public static final int LONGEST = 160;

    private ChatText() {
    }

    /** {@code s} as one tidy line, without signs that nobody sees or that turn the text around; "" if nothing is left. */
    public static String clean(String s) {
        StringBuilder out = new StringBuilder();
        s.codePoints().map(c -> Character.isWhitespace(c) || Character.isSpaceChar(c) ? ' ' : c).filter(c -> {
            int kind = Character.getType(c);
            // the joiner is part of many emoji and Arabic words
            return c == 0x200D || c == 0x200C || kind != Character.CONTROL && kind != Character.FORMAT
                    && kind != Character.SURROGATE && kind != Character.UNASSIGNED && kind != Character.PRIVATE_USE;
        }).forEach(out::appendCodePoint);
        String line = out.toString().strip().replaceAll(" +", " ");
        if (line.length() > LONGEST) {
            boolean half = Character.isHighSurrogate(line.charAt(LONGEST - 1));
            line = line.substring(0, half ? LONGEST - 1 : LONGEST).strip();
        }
        return line;
    }
}
