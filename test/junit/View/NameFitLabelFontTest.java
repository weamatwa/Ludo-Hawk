package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The line with a name fits also where the font is wider than ours, for example on Linux (NFR-07, NFR-09). */
class NameFitLabelFontTest {

    private static final Font FONT = new Font(Font.DIALOG, Font.PLAIN, 14);
    private static final String RESULT = " answered wrong, 2 squares back";

    private static NameFitLabel line(double partOfShortest) {
        NameFitLabel l = new NameFitLabel();
        l.setFont(FONT);
        l.setSize((int) (l.getFontMetrics(FONT).stringWidth("W..." + RESULT) * partOfShortest), 20);
        l.show(new String[] {"W".repeat(30), RESULT}, new boolean[] {true, false});
        return l;
    }

    @Test
    @DisplayName("when one letter of the name is still too wide, the line gets smaller and the result stays whole")
    void smaller() {
        NameFitLabel l = line(.8);
        assertTrue(l.getFontMetrics(l.getFont()).stringWidth(l.getText()) <= l.getWidth(), l.getText());
        assertTrue(l.getText().endsWith(RESULT), l.getText());
        assertTrue(l.getFont().getSize() < 14 && l.getFont().getSize() >= NameFitLabel.SMALLEST);
    }

    @Test
    @DisplayName("a line that fits keeps its size, and gets it back after a narrow one")
    void fullSizeAgain() {
        NameFitLabel l = line(.8);
        int height = l.getPreferredSize().height;
        l.show(new String[] {"Mor"}, new boolean[] {true});
        assertEquals(14, l.getFont().getSize());
        assertEquals(height, l.getPreferredSize().height, "the card doesn't change its height");
        assertEquals(14, line(1.5).getFont().getSize());
    }
}
