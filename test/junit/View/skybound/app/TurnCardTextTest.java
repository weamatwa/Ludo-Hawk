package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Controller.flow.Beat;
import Model.Player;
import Model.PlayerColor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The small lines on the turn card. */
@DisplayName("The turn card's lines")
class TurnCardTextTest {

    @Test
    @DisplayName("why a turn passed isn't kept for the next player, what a surprise did is")
    void whatIsKept() {
        Player p = new Player("Dana", PlayerColor.GREEN);
        assertTrue(new Beat.Notice(p, "No move, turn passes").passesTurn());
        assertTrue(new Beat.Notice(p, "Third 6 in a row, turn passes").passesTurn());
        assertFalse(new Beat.Notice(p, "Dana's piece returns to its castle").passesTurn());
    }
}
