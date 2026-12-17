package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AnswerResult;
import Model.Difficulty;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T2.10 / FR-30: the result window after a question. It says whether the answer was right, marks the player's answer
 * and the correct one, says what happens to the piece, and closes with Enter (Continue is the default button) or Esc.
 * The band colors are checked in {@link PostAuditGuiTest}.
 * <p>
 * The window is modal, so it is opened with invokeLater and the test thread reads it and presses the key; whatever
 * happens, every window left open is disposed after the test.
 * <p>
 * CR-1: a very long question on a small screen. Both windows stay inside the screen, the question and answers scroll,
 * and Confirm or Continue stays visible outside the scrolling part.
 */
@DisplayName("Question result window (FR-30)")
class QuestionWindowTest {

    private static final Question PLANET = new Question(1, "Which planet is red?", Difficulty.MEDIUM,
            List.of("Venus", "Earth", "Mars", "Jupiter"), 2);

    private final Piece piece = new Player("Mor", PlayerColor.GREEN).getPiece(1);

    @BeforeEach
    void needsAScreen() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
    }

    @AfterEach
    void closeEverything() throws Exception {
        QuestionWindow.screenForTests = null;
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        SwingUtilities.invokeAndWait(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof QuestionWindow) {
                    w.dispose();
                }
            }
        });
    }

    /** What the window showed before the key closed it. */
    private record Shown(String title, List<String> lines, boolean closed) { }

    @Test
    @DisplayName("a right answer: \"Correct\", the picked answer marked as your answer and correct, the movement line; Enter closes it")
    void rightAnswerClosedWithEnter() throws Exception {
        AnswerResult right = new AnswerResult(PLANET, 2, true, 2, new Move(piece, 10, 12));
        Shown s = showAndPress(() -> QuestionWindow.showResult(null, "Mor", right, "The piece moves 2 squares forward."),
                KeyEvent.VK_ENTER);
        assertEquals("Correct", s.title());
        assertTrue(has(s, "Correct, Mor!"), s.lines().toString());
        assertTrue(has(s, "3. Mars  (your answer, correct)"), s.lines().toString());
        assertFalse(has(s, "(correct answer)"), "no separate correct line when the player picked it");
        assertEquals(1, count(s, "(your answer"), "only the picked answer is marked");
        assertTrue(has(s, "The piece moves 2 squares forward."), "the movement line");
        assertTrue(s.closed(), "Enter presses Continue and closes the window");
    }

    @Test
    @DisplayName("a wrong answer: \"(your answer)\" on the pick, \"(correct answer)\" on the right one, the movement line; Esc closes it")
    void wrongAnswerClosedWithEsc() throws Exception {
        AnswerResult wrong = new AnswerResult(PLANET, 0, false, 2, new Move(piece, 10, 8));
        Shown s = showAndPress(() -> QuestionWindow.showResult(null, "Mor", wrong, "The piece moves 2 squares back."),
                KeyEvent.VK_ESCAPE);
        assertEquals("Wrong answer", s.title());
        assertTrue(has(s, "Wrong answer, Mor"), s.lines().toString());
        assertTrue(has(s, "1. Venus  (your answer)"), s.lines().toString());
        assertTrue(has(s, "3. Mars  (correct answer)"), s.lines().toString());
        assertEquals(1, count(s, "(your answer)"));
        assertEquals(1, count(s, "(correct answer)"));
        assertTrue(has(s, "The piece moves 2 squares back."), "the movement line");
        assertTrue(s.closed(), "Esc closes the window");
    }

    @Test
    @DisplayName("through the game screen: a wrong answer that can't move back says the piece stays; Enter closes it")
    void movementLineFromTheGameScreen() throws Exception {
        AnswerResult stuck = new AnswerResult(PLANET, 1, false, 2, null);
        GamePanel panel = new GamePanel();
        Shown s = showAndPress(() -> panel.showAnswer("Mor", stuck), KeyEvent.VK_ENTER);
        assertTrue(has(s, "2. Earth  (your answer)"), s.lines().toString());
        assertTrue(has(s, "3. Mars  (correct answer)"), s.lines().toString());
        assertTrue(has(s, "The piece can't move back, so it stays where it is."), s.lines().toString());
        assertTrue(s.closed());
    }

    // ---------------------------------------------------------------- long questions on a small screen (CR-1)

    /** The usable part of a 1366x768 screen at 150 % scaling with the taskbar at the bottom, in Swing's pixels. */
    private static final Rectangle SMALL_SCREEN = new Rectangle(0, 0, 910, 470);

    /** Words repeated to {@code length} characters. */
    private static String longText(String start, int length) {
        StringBuilder b = new StringBuilder(start);
        while (b.length() < length) {
            b.append(" and a few more words");
        }
        return b.substring(0, length);
    }

    /** A question of 3,000 characters with four answers of 600 characters each; the bank sets no length limit. */
    private static final Question LONG = new Question(2, longText("Which of these long answers is right", 3000),
            Difficulty.HARD, List.of(longText("First", 600), longText("Second", 600), longText("Third", 600),
                    longText("Fourth", 600)), 3);

    @Test
    @DisplayName("a 3,000-character question on a small screen: the window fits, the answers scroll, Confirm stays visible and works (CR-1)")
    void longQuestionFitsTheScreen() throws Exception {
        QuestionWindow.screenForTests = SMALL_SCREEN;
        int[] chosen = {-1};
        CountDownLatch answered = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            chosen[0] = QuestionWindow.ask(null, "Mor", LONG);
            answered.countDown();
        });
        JDialog d = dialog();
        SwingUtilities.invokeAndWait(() -> {
            assertFits(d, "Confirm");
            List<JRadioButton> options = new ArrayList<>();
            collect(d.getContentPane(), JRadioButton.class, options);
            assertEquals(4, options.size());
            JRadioButton last = options.get(3);
            assertNotNull(SwingUtilities.getAncestorOfClass(JScrollPane.class, last),
                    "the answers are in the scrolling part");
            last.scrollRectToVisible(new Rectangle(last.getSize()));
            last.setSelected(true);
            button(d, "Confirm").doClick();
        });
        assertTrue(answered.await(5, TimeUnit.SECONDS), "Confirm closed the window");
        assertEquals(3, chosen[0], "the answer picked after scrolling down counts");
    }

    @Test
    @DisplayName("the result of a 3,000-character question on a small screen: the window fits and Continue stays visible and closes it (CR-1)")
    void longResultFitsTheScreen() throws Exception {
        QuestionWindow.screenForTests = SMALL_SCREEN;
        AnswerResult wrong = new AnswerResult(LONG, 0, false, 4, new Move(piece, 10, 6));
        CountDownLatch closed = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            QuestionWindow.showResult(null, "Mor", wrong, "The piece moves 4 squares back.");
            closed.countDown();
        });
        JDialog d = dialog();
        SwingUtilities.invokeAndWait(() -> {
            assertFits(d, "Continue");
            button(d, "Continue").doClick();
        });
        assertTrue(closed.await(5, TimeUnit.SECONDS), "Continue closed the window");
    }

    @Test
    @DisplayName("an answer that is one 1,500-letter word, wider than the screen: the window still fits and Continue stays visible (CR-1)")
    void unbrokenWordFitsTheScreen() throws Exception {
        QuestionWindow.screenForTests = SMALL_SCREEN;
        Question wide = new Question(3, "Which word?", Difficulty.EASY,
                List.of("x".repeat(1500), "short", "other", "last"), 1);
        AnswerResult right = new AnswerResult(wide, 1, true, 1, new Move(piece, 10, 11));
        CountDownLatch closed = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            QuestionWindow.showResult(null, "Mor", right, "The piece moves 1 square forward.");
            closed.countDown();
        });
        JDialog d = dialog();
        SwingUtilities.invokeAndWait(() -> {
            assertFits(d, "Continue");
            button(d, "Continue").doClick();
        });
        assertTrue(closed.await(5, TimeUnit.SECONDS), "Continue closed the window");
    }

    /** The window is inside the small screen, scrolls, and its button is whole, visible and not in the scrolling part. */
    private static void assertFits(JDialog d, String buttonText) {
        assertTrue(SMALL_SCREEN.contains(d.getBounds()), "the window " + d.getBounds() + " fits " + SMALL_SCREEN);
        List<JScrollPane> scrolls = new ArrayList<>();
        collect(d.getContentPane(), JScrollPane.class, scrolls);
        assertEquals(1, scrolls.size(), "the question and answers are in a scroll pane");
        JScrollPane scroll = scrolls.get(0);
        assertTrue(scroll.getVerticalScrollBar().isVisible() || scroll.getHorizontalScrollBar().isVisible(),
                "the text is longer than the window, so it scrolls");
        AbstractButton b = button(d, buttonText);
        assertTrue(b.isShowing(), buttonText + " is showing");
        assertNull(SwingUtilities.getAncestorOfClass(JScrollPane.class, b),
                buttonText + " is outside the scrolling part, so it never scrolls away");
        Rectangle onRoot = SwingUtilities.convertRectangle(b.getParent(), b.getBounds(), d.getRootPane());
        assertTrue(new Rectangle(d.getRootPane().getSize()).contains(onRoot),
                buttonText + " " + onRoot + " is whole inside the window " + d.getRootPane().getSize());
    }

    private static AbstractButton button(JDialog d, String text) {
        List<AbstractButton> buttons = new ArrayList<>();
        collect(d.getContentPane(), AbstractButton.class, buttons);
        return buttons.stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    /**
     * Opens the window on the event thread, reads it, and presses the key in it. The key goes through the window's key
     * bindings as a real key press would, without depending on which window has the focus.
     */
    private static Shown showAndPress(Runnable show, int key) throws Exception {
        CountDownLatch closed = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            try {
                show.run();
            } finally {
                closed.countDown();
            }
        });
        JDialog d = dialog();
        String[] title = new String[1];
        List<String> lines = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            title[0] = d.getTitle();
            List<JLabel> labels = new ArrayList<>();
            collect(d.getContentPane(), JLabel.class, labels);
            labels.forEach(l -> lines.add(plain(l.getText())));
        });
        SwingUtilities.invokeAndWait(() -> {
            List<AbstractButton> buttons = new ArrayList<>();
            collect(d.getContentPane(), AbstractButton.class, buttons);
            Component target = buttons.stream().filter(b -> "Continue".equals(b.getText())).findFirst().orElseThrow();
            char c = key == KeyEvent.VK_ENTER ? '\n' : KeyEvent.CHAR_UNDEFINED;
            long now = System.currentTimeMillis();
            SwingUtilities.processKeyBindings(new KeyEvent(target, KeyEvent.KEY_PRESSED, now, 0, key, c));
            SwingUtilities.processKeyBindings(new KeyEvent(target, KeyEvent.KEY_RELEASED, now, 0, key, c));
        });
        boolean done = closed.await(5, TimeUnit.SECONDS);
        boolean[] gone = new boolean[1];
        SwingUtilities.invokeAndWait(() -> gone[0] = !d.isDisplayable());
        return new Shown(title[0], lines, done && gone[0]);
    }

    /** Waits for the result window to show up. */
    private static JDialog dialog() throws Exception {
        long end = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < end) {
            JDialog[] found = new JDialog[1];
            SwingUtilities.invokeAndWait(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof QuestionWindow q && q.isShowing()) {
                        found[0] = q;
                    }
                }
            });
            if (found[0] != null) {
                return found[0];
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no result window showed up");
    }

    /** A label's text without the HTML used to wrap it. */
    private static String plain(String html) {
        return html == null ? "" : html.replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&");
    }

    private static boolean has(Shown s, String text) {
        return s.lines().stream().anyMatch(l -> l.contains(text));
    }

    private static long count(Shown s, String text) {
        return s.lines().stream().filter(l -> l.contains(text)).count();
    }

    private static <T> void collect(Container c, Class<T> type, List<T> out) {
        for (Component k : c.getComponents()) {
            if (type.isInstance(k)) {
                out.add(type.cast(k));
            }
            if (k instanceof Container cc) {
                collect(cc, type, out);
            }
        }
    }
}
