package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** T2.3: the dice rule of each level (FR-09) and what a roll is worth. */
@DisplayName("Dice by level (FR-09)")
class DiceRulesTest {

    /** A die that shows the values it was given, in order. */
    static Die fixed(int faces, int... values) {
        Deque<Integer> left = new ArrayDeque<>();
        for (int v : values) {
            left.add(v);
        }
        return new Die() {
            @Override
            public int roll() {
                return left.remove();
            }

            @Override
            public int faces() {
                return faces;
            }
        };
    }

    @Test
    @DisplayName("each level gets its own dice rule")
    void eachLevelHasItsOwnRule() {
        Die step = new StepDie(new Random(1));
        assertInstanceOf(StepOnlyDice.class, DiceStrategy.forDifficulty(Difficulty.EASY, step, new Random(1)));
        assertInstanceOf(BoostDice.class, DiceStrategy.forDifficulty(Difficulty.MEDIUM, step, new Random(1)));
        assertInstanceOf(UltraBoostDice.class, DiceStrategy.forDifficulty(Difficulty.HARD, step, new Random(1)));
    }

    @Test
    @DisplayName("Easy has no multiplier die, Medium a 3-sided and Hard a 6-sided one")
    void multiplierFacesPerLevel() {
        Die step = new StepDie(new Random(1));
        assertEquals(0, DiceStrategy.forDifficulty(Difficulty.EASY, step, new Random(1)).multiplierFaces());
        assertEquals(3, DiceStrategy.forDifficulty(Difficulty.MEDIUM, step, new Random(1)).multiplierFaces());
        assertEquals(6, DiceStrategy.forDifficulty(Difficulty.HARD, step, new Random(1)).multiplierFaces());
    }

    @Test
    @DisplayName("each dice rule says itself whether it has a multiplier die and what it is called (FR-09)")
    void multiplierDiePerStrategy() {
        Die step = new StepDie(new Random(1));
        DiceStrategy easy = new StepOnlyDice(step);
        assertFalse(easy.hasMultiplier(), "Easy rolls the step die only");
        assertEquals("", easy.multiplierName());

        DiceStrategy medium = new BoostDice(step, new FairDie(BoostDice.FACES, new Random(1)));
        assertTrue(medium.hasMultiplier());
        assertEquals("Boost", medium.multiplierName());

        DiceStrategy hard = new UltraBoostDice(step, new FairDie(UltraBoostDice.FACES, new Random(1)));
        assertTrue(hard.hasMultiplier());
        assertEquals("UltraBoost", hard.multiplierName());
    }

    @Test
    @DisplayName("Easy: the piece moves what the step die shows")
    void easyMovesTheStepDie() {
        DiceStrategy easy = new StepOnlyDice(fixed(6, 1, 4, 6));
        for (int expected : new int[] {1, 4, 6}) {
            DiceRoll r = easy.roll();
            assertFalse(r.hasMultiplier());
            assertEquals(expected, r.step());
            assertEquals(expected, r.steps());
        }
    }

    @Test
    @DisplayName("Boost: steps are the step die times (Boost - 1), for every pair of faces")
    void boostFormula() {
        for (int step = 1; step <= 6; step++) {
            for (int boost = 1; boost <= 3; boost++) {
                DiceRoll r = new BoostDice(fixed(6, step), fixed(3, boost)).roll();
                assertEquals(step, r.step());
                assertEquals(boost, r.multiplier());
                assertEquals(step * (boost - 1), r.steps(), "step " + step + ", Boost " + boost);
            }
        }
    }

    @Test
    @DisplayName("UltraBoost: steps are the step die times (UltraBoost - 1), for every pair of faces")
    void ultraBoostFormula() {
        for (int step = 1; step <= 6; step++) {
            for (int ultra = 1; ultra <= 6; ultra++) {
                DiceRoll r = new UltraBoostDice(fixed(6, step), fixed(6, ultra)).roll();
                assertEquals(step * (ultra - 1), r.steps(), "step " + step + ", UltraBoost " + ultra);
            }
        }
    }

    @Test
    @DisplayName("the example from the SRS: step 4 and Boost 3 give 8 steps, a multiplier of 1 gives 0")
    void srsExample() {
        assertEquals(8, new DiceRoll(4, 3).steps());
        assertEquals(0, new DiceRoll(4, 1).steps());
        assertEquals(30, new DiceRoll(6, 6).steps(), "the most a Hard roll can give");
    }

    @Test
    @DisplayName("only the step die decides a 6, whatever the multiplier shows (answers 45, 97)")
    void sixComesFromTheStepDie() {
        assertTrue(new DiceRoll(6, 1).isSix(), "6 with multiplier 1 is still a 6, even with 0 steps");
        assertTrue(new DiceRoll(6, 3).isSix());
        assertFalse(new DiceRoll(3, 6).isSix(), "a 6 on the multiplier die is not a 6");
        assertFalse(new DiceRoll(2, 3).isSix(), "6 steps from 2 x (3 - 1) is not a 6 either");
    }

    @Test
    @DisplayName("out of range dice values are refused")
    void badValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(7, 1));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, -1));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, 7));
        assertThrows(IllegalArgumentException.class, () -> new FairDie(0, new Random(1)));
    }

    // ---- the multiplier die's range (FR-09). These were one test, multiplierOutsideItsFacesIsRefused, with loops;
    // each value is its own reported case now (T3.11, Samir). Boost has faces 1 to 3, UltraBoost 1 to 6.

    @ParameterizedTest(name = "Boost die showing {0}")
    @ValueSource(ints = {0, 4, 5, 6, 7})
    @DisplayName("a Boost die showing a value outside 1 to 3 is refused")
    void boostOutsideItsFacesIsRefused(int shown) {
        DiceStrategy medium = new BoostDice(fixed(6, 4), fixed(3, shown));
        assertThrows(IllegalArgumentException.class, medium::roll);
    }

    @ParameterizedTest(name = "UltraBoost die showing {0}")
    @ValueSource(ints = {0, 7})
    @DisplayName("an UltraBoost die showing a value outside 1 to 6 is refused")
    void ultraBoostOutsideItsFacesIsRefused(int shown) {
        DiceStrategy hard = new UltraBoostDice(fixed(6, 4), fixed(6, shown));
        assertThrows(IllegalArgumentException.class, hard::roll);
    }

    @ParameterizedTest(name = "Boost {0}")
    @ValueSource(ints = {1, 2, 3})
    @DisplayName("every face of the Boost die is accepted as it is")
    void boostFacesAreAccepted(int face) {
        assertEquals(face, new BoostDice(fixed(6, 4), fixed(3, face)).roll().multiplier());
    }

    @ParameterizedTest(name = "UltraBoost {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5, 6})
    @DisplayName("every face of the UltraBoost die is accepted as it is")
    void ultraBoostFacesAreAccepted(int face) {
        assertEquals(face, new UltraBoostDice(fixed(6, 4), fixed(6, face)).roll().multiplier());
    }

    // ---- boundaries of one roll (T3.11, Samir): the step die is 1 to 6, the multiplier 0 (none, Easy) to 6

    @ParameterizedTest(name = "step die {0}")
    @ValueSource(ints = {0, 7, -1})
    @DisplayName("a roll with the step die outside 1 to 6 is refused")
    void stepOutsideTheDieIsRefused(int step) {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(step));
    }

    @ParameterizedTest(name = "step die {0}")
    @ValueSource(ints = {1, 6})
    @DisplayName("the lowest and highest step die values are a valid roll without a multiplier")
    void stepBoundariesAreAccepted(int step) {
        DiceRoll roll = new DiceRoll(step);
        assertEquals(step, roll.step());
        assertFalse(roll.hasMultiplier());
    }

    @ParameterizedTest(name = "multiplier {0}")
    @ValueSource(ints = {-1, 7})
    @DisplayName("a roll with a multiplier below 0 or above 6 is refused")
    void multiplierOutsideTheRangeIsRefused(int multiplier) {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, multiplier));
    }

    @ParameterizedTest(name = "multiplier {0}")
    @ValueSource(ints = {0, 1, 6})
    @DisplayName("multiplier 0 (Easy, none), 1 and 6 are accepted")
    void multiplierBoundariesAreAccepted(int multiplier) {
        DiceRoll roll = new DiceRoll(3, multiplier);
        assertEquals(multiplier, roll.multiplier());
        assertEquals(multiplier != DiceRoll.NO_MULTIPLIER, roll.hasMultiplier());
    }

    @Test
    @DisplayName("Boost and UltraBoost refuse a multiplier die with the wrong number of faces")
    void wrongMultiplierDieIsRefused() {
        Die step = new StepDie(new Random(1));
        assertThrows(IllegalArgumentException.class, () -> new BoostDice(step, new FairDie(6, new Random(1))));
        assertThrows(IllegalArgumentException.class, () -> new UltraBoostDice(step, new FairDie(3, new Random(1))));
    }

    @Test
    @DisplayName("the Boost die is fair: 1 to 3, each about a third of 30,000 rolls")
    void boostDieIsFair() {
        int[] seen = countMultipliers(new BoostDice(new StepDie(new Random(7)), new FairDie(3, new Random(8))), 3, 30_000);
        for (int face = 1; face <= 3; face++) {
            assertEquals(10_000, seen[face], 500, "Boost face " + face);
        }
        assertEquals(0, seen[0], "never 0");
    }

    @Test
    @DisplayName("the UltraBoost die is fair: 1 to 6, each about a sixth of 60,000 rolls")
    void ultraBoostDieIsFair() {
        int[] seen = countMultipliers(new UltraBoostDice(new StepDie(new Random(9)), new FairDie(6, new Random(10))), 6, 60_000);
        for (int face = 1; face <= 6; face++) {
            assertEquals(10_000, seen[face], 500, "UltraBoost face " + face);
        }
    }

    @Test
    @DisplayName("the step die keeps rolling 1 to 6 next to a multiplier die")
    void stepDieStaysFairOnMedium() {
        DiceStrategy medium = DiceStrategy.forDifficulty(Difficulty.MEDIUM, new StepDie(new Random(11)), new Random(12));
        int[] seen = new int[7];
        for (int i = 0; i < 60_000; i++) {
            seen[medium.roll().step()]++;
        }
        for (int face = 1; face <= 6; face++) {
            assertEquals(10_000, seen[face], 500, "step face " + face);
        }
    }

    private static int[] countMultipliers(DiceStrategy dice, int faces, int rolls) {
        int[] seen = new int[faces + 1];
        for (int i = 0; i < rolls; i++) {
            DiceRoll r = dice.roll();
            assertTrue(r.hasMultiplier());
            seen[r.multiplier()]++;
        }
        return seen;
    }
}
