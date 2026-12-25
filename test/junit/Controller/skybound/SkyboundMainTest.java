package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which screens open on a computer without what the 3D ones need. */
class SkyboundMainTest {

    @Test
    @DisplayName("with JavaFX for this system the 3D screens open")
    void opens() {
        assertNull(SkyboundMain.whyNotSkybound(true, true));
    }

    @Test
    @DisplayName("without JavaFX, or on another system, the player is told why and gets the classic screens")
    void fallsBack() {
        assertTrue(SkyboundMain.whyNotSkybound(false, true).contains("JavaFX"));
        assertTrue(SkyboundMain.whyNotSkybound(true, false).contains("Windows"));
        assertTrue(SkyboundMain.whyNotSkybound(true, false).contains("classic screens"));
    }
}
