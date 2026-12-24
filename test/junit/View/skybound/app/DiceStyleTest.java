package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.art.Look.Style;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** When the dice change into the next player's style. */
class DiceStyleTest {

    @Test
    @DisplayName("a throw on screen keeps its style; the next change brings the new one")
    void waitsForTheThrow() {
        DiceStage3D.Worn worn = new DiceStage3D.Worn();
        assertTrue(worn.ask(Style.ROYAL, false), "nothing on screen: at once");
        assertEquals(Style.ROYAL, worn.now());
        assertFalse(worn.ask(Style.SKYBORN, true));
        assertEquals(Style.ROYAL, worn.now(), "not in the middle of a throw");
        assertEquals(Style.SKYBORN, worn.change());
        assertFalse(worn.ask(Style.SKYBORN, false), "nothing to do for the same style");
    }

    @Test
    @DisplayName("a style that was taken back before the throw ended never shows")
    void takenBack() {
        DiceStage3D.Worn worn = new DiceStage3D.Worn();
        worn.ask(Style.ROYAL, true);
        worn.ask(Style.PLAIN, true);
        assertEquals(Style.PLAIN, worn.change());
    }
}
