package Model;

import java.util.Random;

/**
 * Strategy pattern: how a turn's dice are rolled. The rule depends on the level (FR-09):
 * Easy rolls the step die only, Medium adds the Boost die and Hard adds the UltraBoost die.
 * <p>
 * {@link Game} is the context. It holds the strategy for its level and calls {@link #roll()} without knowing which
 * one it has, so the turn rules (sixes, legal moves, passing the turn) are written once for every level. Tests give
 * the game a strategy with fixed dice (NFR-10), and the UltraBoost surprise in iteration 3 (FR-37) can hand the game
 * a different strategy for one roll.
 */
public interface DiceStrategy {

    /** Rolls every die this level uses. */
    DiceRoll roll();

    /** Faces of the multiplier die (3 for Boost, 6 for UltraBoost), or 0 when the level has none. The screen uses it. */
    int multiplierFaces();

    /** The dice rule for a level, rolling {@code stepDie} as the step die and a fair multiplier die from {@code random}. */
    static DiceStrategy forDifficulty(Difficulty difficulty, Die stepDie, Random random) {
        return switch (difficulty) {
            case EASY -> new StepOnlyDice(stepDie);
            case MEDIUM -> new BoostDice(stepDie, new FairDie(BoostDice.FACES, random));
            case HARD -> new UltraBoostDice(stepDie, new FairDie(UltraBoostDice.FACES, random));
        };
    }
}
