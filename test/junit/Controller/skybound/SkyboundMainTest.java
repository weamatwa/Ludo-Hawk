package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which screens open on a computer without what the 3D ones need. */
class SkyboundMainTest {

    @Test
    @DisplayName("with Java 21 and JavaFX the 3D screens open")
    void opens() {
        assertNull(SkyboundMain.whyNotSkybound(21, true));
        assertNull(SkyboundMain.whyNotSkybound(23, true));
    }

    @Test
    @DisplayName("on Java 19, or without JavaFX, the player is told why and gets the classic screens")
    void fallsBack() {
        assertTrue(SkyboundMain.whyNotSkybound(19, true).contains("Java 21"));
        assertTrue(SkyboundMain.whyNotSkybound(20, false).contains("Java 21"));
        assertTrue(SkyboundMain.whyNotSkybound(23, false).contains("javafx-sdk"));
    }
}
