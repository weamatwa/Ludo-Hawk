package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PieceCounts;
import Model.Player;
import Model.PlayerColor;

import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The piece counts of a player's row: every piece is told, and places with no piece are left out. */
class CountTextTest {

    @Test
    @DisplayName("only the places that have pieces are named, and the numbers add up to four")
    void counts() {
        Board board = BoardFactory.create(Difficulty.EASY, new Random(1));
        Player p = new Player("Noa", PlayerColor.GREEN);
        assertEquals("4 castle", GameScreen.countText(PieceCounts.of(p, board)));
        p.getPieces().get(0).enterBoard();
        p.getPieces().get(1).enterBoard();
        p.getPieces().get(1).moveTo(board.stepsToArrow(PlayerColor.GREEN) + 1);
        p.getPieces().get(2).enterBoard();
        p.getPieces().get(2).reachHome();
        assertEquals("1 castle  ·  1 track  ·  1 lane  ·  1 home",
                GameScreen.countText(PieceCounts.of(p, board)));
    }
}
