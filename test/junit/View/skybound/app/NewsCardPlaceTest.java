package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The card of a surprise stands beside the board and doesn't cover its near corner (NFR-07). */
class NewsCardPlaceTest {

    @Test
    @DisplayName("at 1366x768 the card starts to the right of the board's near corner")
    void besideTheBoard() {
        double side = 768 * .9;
        double boardRight = (1366 - side) / 2 + side * GameScreen.NEAR_CORNER;
        double width = GameScreen.newsWidth(1366, boardRight, 1366 * .21);
        assertTrue(1366 - GameScreen.NEWS_EDGE - width >= boardRight, "card is " + width + " wide");
        assertTrue(width > 230, "still wide enough to read: " + width);
    }

    @Test
    @DisplayName("on a big window it is as wide as the turn card, and it never gets too narrow to read")
    void limits() {
        assertEquals(290, GameScreen.newsWidth(1920, 1500, 290));
        assertEquals(290 * .8, GameScreen.newsWidth(1000, 950, 290), 1e-9);
    }

    @Test
    @DisplayName("a card with a long text moves up instead of being cut at the bottom of the window")
    void wholeText() {
        assertEquals(500, GameScreen.newsTop(768, 500, 180));
        assertEquals(768 - GameScreen.NEWS_EDGE - 220, GameScreen.newsTop(768, 600, 220));
        assertEquals(GameScreen.NEWS_EDGE, GameScreen.newsTop(300, 200, 400));
    }

    @Test
    @DisplayName("the list of players moves up only when the tip would cover its last player")
    void tipBelowTheList() {
        assertEquals(100, GameScreen.listTop(100, 300, 500));
        assertEquals(68, GameScreen.listTop(100, 350, 436));
        assertEquals(GameScreen.NEWS_EDGE, GameScreen.listTop(100, 500, 436));
    }
}
