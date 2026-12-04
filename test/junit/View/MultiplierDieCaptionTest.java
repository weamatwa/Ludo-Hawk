package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BoardFactory;
import Model.BoostDice;
import Model.Difficulty;
import Model.FairDie;
import Model.Player;
import Model.PlayerColor;
import Model.StepDie;
import Model.StepOnlyDice;
import Model.UltraBoostDice;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** T2.15 (CR-14): the game screen asks the dice rule (Strategy) whether to show the multiplier die and its caption. */
@DisplayName("Multiplier die on the game screen comes from the dice rule (FR-09)")
class MultiplierDieCaptionTest {

    private final List<Player> players = List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW));

    private GamePanel shown(Difficulty level) {
        GamePanel panel = new GamePanel();
        panel.showGame(BoardFactory.create(level, new Random(1)), players, level);
        return panel;
    }

    @Test
    @DisplayName("each level still looks the same: no die on Easy, BOOST on Medium, ULTRABOOST on Hard")
    void sameScreenPerLevel() {
        assertFalse(shown(Difficulty.EASY).isMultiplierShown());
        GamePanel medium = shown(Difficulty.MEDIUM);
        assertTrue(medium.isMultiplierShown());
        assertEquals("BOOST", medium.getMultiplierName());
        GamePanel hard = shown(Difficulty.HARD);
        assertTrue(hard.isMultiplierShown());
        assertEquals("ULTRABOOST", hard.getMultiplierName());
    }

    @Test
    @DisplayName("the die and its caption follow the dice rule it is given, not the level")
    void followsTheStrategy() {
        Random random = new Random(1);
        GamePanel panel = new GamePanel();
        panel.showGame(BoardFactory.create(Difficulty.EASY, random), players, Difficulty.EASY,
                new UltraBoostDice(new StepDie(random), new FairDie(UltraBoostDice.FACES, random)));
        assertTrue(panel.isMultiplierShown());
        assertEquals("ULTRABOOST", panel.getMultiplierName());

        panel.showGame(BoardFactory.create(Difficulty.HARD, random), players, Difficulty.HARD,
                new BoostDice(new StepDie(random), new FairDie(BoostDice.FACES, random)));
        assertTrue(panel.isMultiplierShown());
        assertEquals("BOOST", panel.getMultiplierName());

        panel.showGame(BoardFactory.create(Difficulty.HARD, random), players, Difficulty.HARD,
                new StepOnlyDice(new StepDie(random)));
        assertFalse(panel.isMultiplierShown(), "a step-only rule has no multiplier die to show");
    }
}
