package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11: the chances of the six surprises (FR-33) and half a step die roll (FR-35). Every test passes in the drawn
 * number itself, so nothing here is random.
 */
class SurpriseTest {

    @Test
    @DisplayName("JU-M01: the six chances add up to 100")
    void testChancesAddUpTo100() {
        assertEquals(100, Arrays.stream(Surprise.values()).mapToInt(Surprise::chance).sum());
    }

    @Test
    @DisplayName("JU-M02: the first draw, 0, is the finish")
    void testFirstDrawGivesFinish() {
        assertSame(Surprise.GO_TO_FINISH, Surprise.forDraw(0));
    }

    @Test
    @DisplayName("JU-M03: 9 is the finish, 10 moves an opponent")
    void testBoundaryFinishToMoveOpponent() {
        assertSame(Surprise.GO_TO_FINISH, Surprise.forDraw(9));
        assertSame(Surprise.MOVE_OPPONENT_BACK, Surprise.forDraw(10));
    }

    @Test
    @DisplayName("JU-M04: 19 moves an opponent, 20 is the castle")
    void testBoundaryMoveOpponentToCastle() {
        assertSame(Surprise.MOVE_OPPONENT_BACK, Surprise.forDraw(19));
        assertSame(Surprise.BACK_TO_CASTLE, Surprise.forDraw(20));
    }

    @Test
    @DisplayName("JU-M05: 29 is the castle, 30 is back 3")
    void testBoundaryCastleToBackThree() {
        assertSame(Surprise.BACK_TO_CASTLE, Surprise.forDraw(29));
        assertSame(Surprise.BACK_THREE, Surprise.forDraw(30));
    }

    @Test
    @DisplayName("JU-M06: 59 is back 3, 60 loses a turn")
    void testBoundaryBackThreeToLoseTurn() {
        assertSame(Surprise.BACK_THREE, Surprise.forDraw(59));
        assertSame(Surprise.LOSE_TURN, Surprise.forDraw(60));
    }

    @Test
    @DisplayName("JU-M07: 89 loses a turn, 90 is the UltraBoost roll")
    void testBoundaryLoseTurnToUltraBoost() {
        assertSame(Surprise.LOSE_TURN, Surprise.forDraw(89));
        assertSame(Surprise.ULTRA_BOOST_ROLL, Surprise.forDraw(90));
    }

    @Test
    @DisplayName("JU-M08: the last draw, 99, is the UltraBoost roll")
    void testLastDrawGivesUltraBoost() {
        assertSame(Surprise.ULTRA_BOOST_ROLL, Surprise.forDraw(99));
    }

    @Test
    @DisplayName("JU-M09: a draw of -1 is refused")
    void testNegativeDrawIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> Surprise.forDraw(-1));
    }

    @Test
    @DisplayName("JU-M10: a draw of 100 is refused")
    void testDrawOf100IsRefused() {
        assertThrows(IllegalArgumentException.class, () -> Surprise.forDraw(100));
    }

    @Test
    @DisplayName("JU-M11: half of 5 is rounded up to 3")
    void testHalfOfOddRollRoundsUp() {
        assertEquals(3, Surprise.halfOf(5));
    }

    @Test
    @DisplayName("JU-M12: half of 4 is 2")
    void testHalfOfEvenRoll() {
        assertEquals(2, Surprise.halfOf(4));
    }

    @Test
    @DisplayName("JU-M13: half of 1 is rounded up to 1")
    void testHalfOfSmallestRoll() {
        assertEquals(1, Surprise.halfOf(1));
    }

    @Test
    @DisplayName("JU-M14: a roll of 7 is refused")
    void testHalfRefusesRollOfSeven() {
        assertThrows(IllegalArgumentException.class, () -> Surprise.halfOf(7));
    }

    @Test
    @DisplayName("JU-M15: the game's random source picks one of 100 numbers")
    void testRandomSourceDrawsFrom100Numbers() {
        Random always29 = new Random() {
            @Override
            public int nextInt(int bound) {
                assertEquals(100, bound);
                return 29;
            }
        };
        assertSame(Surprise.BACK_TO_CASTLE, SurpriseSource.random(always29).draw());
    }
}
