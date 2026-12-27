package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.flow.Beat;
import Model.DiceRoll;
import Model.Player;
import Model.PlayerColor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The small lines on the turn card. */
@DisplayName("The turn card's lines")
class TurnCardTextTest {

    private static final DiceRoll ROLL_ONE = new DiceRoll(6, 1);
    private static final DiceRoll ROLL_TWO = new DiceRoll(6, 2);
    private static final DiceRoll ROLL_EASY = new DiceRoll(6);

    @AfterEach
    void english() {
        Words.use("en");
    }

    @Test
    @DisplayName("a 6 that can only bring a piece out never says 0 steps")
    void onlyFromCastle() {
        assertEquals("A 6 brings a piece out", GameScreen.castleText(ROLL_ONE, true));
    }

    @Test
    @DisplayName("a 6 that leaves a choice says both, with and without the second die")
    void bothChoices() {
        assertEquals("6 × (2 − 1) = 6 steps, or a piece out", GameScreen.castleText(ROLL_TWO, false));
        assertEquals("Step 6, or a piece out", GameScreen.castleText(ROLL_EASY, false));
    }

    @Test
    @DisplayName("the new lines are translated")
    void translated() {
        for (String language : new String[]{"he", "ar"}) {
            Words.use(language);
            for (String line : new String[]{"A 6 brings a piece out", "6 × (2 − 1) = 6 steps, or a piece out",
                    "Step 6, or a piece out", "Blocked by Dana, turn passes"}) {
                assertFalse(Words.t(line).matches(".*(steps|Step|brings|piece|Blocked|turn).*"), language + ": " + Words.t(line));
            }
        }
    }

    @Test
    @DisplayName("why a turn passed isn't kept for the next player, what a surprise did is")
    void whatIsKept() {
        Player p = new Player("Dana", PlayerColor.GREEN);
        assertTrue(new Beat.Notice(p, "No move, turn passes").passesTurn());
        assertTrue(new Beat.Notice(p, "Blocked by Omer, turn passes").passesTurn());
        assertTrue(new Beat.Notice(p, "Third 6 in a row, turn passes").passesTurn());
        assertFalse(new Beat.Notice(p, "Dana's piece returns to its castle").passesTurn());
    }
}
