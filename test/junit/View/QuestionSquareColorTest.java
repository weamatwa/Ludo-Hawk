package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Difficulty;
import java.awt.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The project file gives each question square its level's color: green for easy, yellow for medium, red for hard. The
 * board uses the question window's band colors, and the "?" and its dots stay readable on every fill (WCAG AA 4.5:1).
 */
@DisplayName("Question squares are colored by level (spec, FR-28)")
class QuestionSquareColorTest {

    @Test
    void easyMediumHardAreGreenYellowRed() {
        assertEquals(Theme.GREEN, BoardView.questionFill(Difficulty.EASY));
        assertEquals(Theme.YELLOW, BoardView.questionFill(Difficulty.MEDIUM));
        assertEquals(Theme.RED, BoardView.questionFill(Difficulty.HARD));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void sameColorAsTheQuestionWindow(Difficulty level) {
        assertEquals(QuestionWindow.levelColor(level), BoardView.questionFill(level));
    }

    @Test
    void theThreeLevelsLookDifferent() {
        Color e = BoardView.questionFill(Difficulty.EASY);
        Color m = BoardView.questionFill(Difficulty.MEDIUM);
        Color h = BoardView.questionFill(Difficulty.HARD);
        assertNotEquals(e, m);
        assertNotEquals(m, h);
        assertNotEquals(e, h);
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void questionMarkIsReadable(Difficulty level) {
        double ratio = GamePanel.contrast(BoardView.questionInk(level), BoardView.questionFill(level));
        assertTrue(ratio >= 4.5, level + " question square: contrast " + ratio);
    }
}
