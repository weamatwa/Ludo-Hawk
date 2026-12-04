package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.Player;
import Model.PlayerColor;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The window fits the usable screen area at any Windows scaling (PK-3, staff answer 60). The usable area is the screen
 * without the taskbar, in scaled pixels: 1920x1080 with a 60 px taskbar leaves 1280x680 at 150 % and 1097x583 at
 * 175 %; 1366x768 with a 40 px taskbar leaves 1093x582 at 125 %.
 */
@DisplayName("The window fits the screen at 150 % and 175 % scaling (PK-3)")
class WindowFitTest {

    @Test
    @DisplayName("a screen with room keeps the 1000x700 window")
    void roomyScreen() {
        assertEquals(new Dimension(1000, 700), MainFrame.fitTo(new Rectangle(0, 0, 1920, 1020)));
        assertEquals(new Dimension(1000, 700), MainFrame.fitTo(new Rectangle(0, 0, 1366, 728)));
    }

    @Test
    @DisplayName("150 %, 175 % and 1366x768 at 125 %: the window is no larger than the usable area")
    void scaledScreens() {
        assertEquals(new Dimension(1000, 680), MainFrame.fitTo(new Rectangle(0, 0, 1280, 680)));
        assertEquals(new Dimension(1000, 583), MainFrame.fitTo(new Rectangle(0, 0, 1097, 583)));
        assertEquals(new Dimension(1000, 582), MainFrame.fitTo(new Rectangle(0, 0, 1093, 582)));
        assertEquals(new Dimension(900, 560), MainFrame.fitTo(new Rectangle(40, 0, 900, 560)), "narrow screens too");
    }

    @Test
    @DisplayName("the real window: size, minimum size and position all inside this screen's usable area")
    void realWindowFits() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        Rectangle work = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        MainFrame frame = new MainFrame();
        try {
            assertTrue(work.contains(frame.getBounds()), frame.getBounds() + " inside " + work);
            Dimension min = frame.getMinimumSize();
            assertTrue(min.width <= work.width && min.height <= work.height, "the user can shrink it to fit: " + min);
            assertEquals(MainFrame.fitTo(work), frame.getSize());
            frame.setSize(1000, 700);
            if (work.width >= 1000 && work.height >= 700) {
                assertEquals(new Dimension(1000, 700), frame.getSize(), "a size set by a test still applies");
            }
        } finally {
            frame.dispose();
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    @DisplayName("game screen in the smallest of those windows: the whole board shows next to the side panel")
    void boardShowsInTheSmallerWindow(Difficulty level) {
        // a 1000x582 window leaves about 984x543 inside the Windows frame and title bar
        int[][] contents = {{984, 543}, {984, 641}};
        for (int[] c : contents) {
            GamePanel panel = new GamePanel();
            Board board = BoardFactory.create(level, new Random(3));
            panel.showGame(board, players(), level);
            panel.setSize(c[0], c[1]);
            layoutAll(panel);
            String size = level + " " + c[0] + "x" + c[1];
            Rectangle boardRect = panel.getBoardView().getBounds();
            Rectangle sideRect = panel.getSidePanel().getBounds();
            Rectangle window = new Rectangle(0, 0, c[0], c[1]);
            assertTrue(window.contains(boardRect) && window.contains(sideRect), size + ": fits in the window");
            assertFalse(boardRect.intersects(sideRect), size + ": board and panel don't overlap");
            assertTrue(boardRect.width > 400 && boardRect.width == boardRect.height, size + ": square board " + boardRect);
            assertTrue(panel.getBoardView().cellSize() >= 20, size + ": squares at least 20 px");
        }
    }

    private static List<Player> players() {
        String[] names = {"Mor", "Noy", "Safa", "Muhammed"};
        List<Player> ps = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            ps.add(new Player(names[i], PlayerColor.values()[i]));
        }
        return ps;
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }
}
