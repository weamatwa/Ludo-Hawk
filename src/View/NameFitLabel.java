package View;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JToolTip;

/**
 * A one-line label made of parts, some of them player names. When the line is wider than the label, the longest name
 * is shortened with "..." until it fits, so the rest of the line (how far a roll goes, who was captured) always shows.
 * Names may be 30 characters long (FR-02). On a computer whose font is wider, where even the first letter of the name
 * leaves too little room, the line is drawn a little smaller. The tooltip has the whole line. Names are shown as typed, never as HTML.
 */
class NameFitLabel extends JLabel {

    private static final String MORE = "...";
    /** The smallest size the line is drawn in. */
    static final int SMALLEST = 9;

    private String[] parts = {" "};
    private boolean[] names = {false};
    /** The font that was asked for; the line may be drawn in a smaller size of it. */
    private Font full;
    private boolean fitting;

    NameFitLabel() {
        Theme.plainText(this);
        setText(" ");
    }

    /** The tooltip holds the whole line, names included, so it never reads them as HTML either. */
    @Override
    public JToolTip createToolTip() {
        JToolTip tip = Theme.plainText(new JToolTip());
        tip.setComponent(this);
        return tip;
    }

    @Override
    public void setFont(Font font) {
        super.setFont(font);
        if (!fitting) {
            full = font;
        }
    }

    /** Shows the parts in order; {@code names[i]} says whether part {@code i} is a name that may be shortened. */
    void show(String[] parts, boolean[] names) {
        if (parts.length != names.length) {
            throw new IllegalArgumentException("one flag per part");
        }
        this.parts = parts.clone();
        this.names = names.clone();
        String whole = whole();
        setToolTipText(whole.isBlank() ? null : whole);
        fit();
    }

    /** Clears the line. */
    void clear() {
        show(new String[] {" "}, new boolean[] {false});
    }

    /** The whole line, names not shortened. */
    String whole() {
        return String.join("", parts);
    }

    /** As wide as its container allows, so the room for the line never depends on the previous line. */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
    }

    /** Asks for no width of its own: a long name must not make its card wider; the card's width is what it gets. */
    @Override
    public Dimension getPreferredSize() {
        Insets in = getInsets();
        int line = full == null ? super.getPreferredSize().height
                : getFontMetrics(full).getHeight() + in.top + in.bottom;
        return new Dimension(0, line);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void reshape(int x, int y, int w, int h) {
        super.reshape(x, y, w, h);
        fit();
    }

    private void fit() {
        Insets in = getInsets();
        int room = getWidth() - in.left - in.right;
        Font font = full == null ? getFont() : full;
        String text = shortened(getFontMetrics(font), room);
        while (room > 0 && font.getSize() > SMALLEST && getFontMetrics(font).stringWidth(text) > room) {
            font = font.deriveFont((float) font.getSize() - 1);
            text = shortened(getFontMetrics(font), room);
        }
        if (!font.equals(getFont())) {
            fitting = true;
            setFont(font);
            fitting = false;
        }
        if (!text.equals(getText())) {
            super.setText(text);
        }
    }

    /** The line in this font, its names cut as far as the room asks for, but never to less than one letter. */
    private String shortened(FontMetrics fm, int room) {
        String[] shown = parts.clone();
        if (room > 0) {
            while (fm.stringWidth(String.join("", shown)) > room) {
                int longest = -1;
                for (int i = 0; i < shown.length; i++) {
                    if (names[i] && core(shown[i]).length() > 1
                            && (longest < 0 || core(shown[i]).length() > core(shown[longest]).length())) {
                        longest = i;
                    }
                }
                if (longest < 0) {
                    break;
                }
                String c = core(shown[longest]);
                shown[longest] = c.substring(0, c.length() - 1).stripTrailing() + MORE;
            }
        }
        return String.join("", shown);
    }

    private static String core(String s) {
        return s.endsWith(MORE) ? s.substring(0, s.length() - MORE.length()) : s;
    }
}
