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

    @Test
    @DisplayName("a multiplier die showing a value outside its own faces is refused (FR-09 range)")
    void multiplierOutsideItsFacesIsRefused() {
        // each roll is checked against the die's own faces: Boost 1 to 3, UltraBoost 1 to 6
        for (int boost = 4; boost <= 7; boost++) {
            DiceStrategy medium = new BoostDice(fixed(6, 4), fixed(3, boost));
            assertThrows(IllegalArgumentException.class, medium::roll, "a 3-sided Boost die showing " + boost);
        }
        assertThrows(IllegalArgumentException.class, () -> new BoostDice(fixed(6, 4), fixed(3, 0)).roll());
        assertThrows(IllegalArgumentException.class, () -> new UltraBoostDice(fixed(6, 4), fixed(6, 7)).roll());
        assertThrows(IllegalArgumentException.class, () -> new UltraBoostDice(fixed(6, 4), fixed(6, 0)).roll());
        DiceStrategy medium = new BoostDice(fixed(6, 4, 4, 4), fixed(3, 1, 2, 3));
        DiceStrategy hard = new UltraBoostDice(fixed(6, 4, 4, 4, 4, 4, 4), fixed(6, 1, 2, 3, 4, 5, 6));
        for (int face = 1; face <= 3; face++) {
            assertEquals(face, medium.roll().multiplier(), "Boost " + face + " is one of its faces");
        }
        for (int face = 1; face <= 6; face++) {
            assertEquals(face, hard.roll().multiplier(), "UltraBoost " + face + " is one of its faces");
        }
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
