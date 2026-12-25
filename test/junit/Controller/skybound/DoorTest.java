package Controller.skybound;

import Controller.record.Mode;
import View.skybound.app.SetupScreen;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** From the Play screen into a room: the mode the lobby begins with, and how a code may be written. */
class DoorTest {

    @Test
    @DisplayName("a room begins with the mode chosen before it, and Ranked keeps Solo or Duo")
    void kinds() {
        for (Mode m : Mode.values()) {
            assertEquals(new OnlinePlay.Kind(m, false, false), OnlinePlay.Kind.of(m.name()));
        }
        assertEquals(new OnlinePlay.Kind(Mode.CLASSIC, true, false), OnlinePlay.Kind.of(SetupScreen.RANKED_SOLO));
        assertEquals(new OnlinePlay.Kind(Mode.CLASSIC, true, true), OnlinePlay.Kind.of(SetupScreen.RANKED_DUO));
    }

    @Test
    @DisplayName("every mode of the game can be chosen, and Ranked beside them")
    void modes() {
        assertEquals(Arrays.stream(Mode.values()).map(Mode::title).toList(),
                SkyboundApp.modes().stream().map(SetupScreen.ModeChoice::title).limit(Mode.values().length).toList());
        assertEquals(SetupScreen.RANKED, SkyboundApp.modes().get(Mode.values().length).id());
    }

    @Test
    @DisplayName("both kinds of code are taken however they are typed, and anything else is explained")
    void codes() {
        for (String good : new String[]{"K7M-3QX", "k7m3qx", " k7m 3qx ", "000-000-000"}) {
            assertEquals("", OnlinePlay.codeProblem(good), good);
        }
        for (String bad : new String[]{null, "", "K7M", "K7M-3Q!", "K7M-3QX-1"}) {
            assertTrue(OnlinePlay.codeProblem(bad).contains("K7M-3QX"), bad);
        }
    }
}
