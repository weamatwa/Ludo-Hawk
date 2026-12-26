package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which screens open on a computer without what the 3D ones need. */
class SkyboundMainTest {

    @Test
    @DisplayName("with JavaFX for this system the 3D screens open")
    void opens() {
        assertNull(SkyboundMain.whyNotSkybound(true, true));
    }

    private static boolean opensOn(String library, String processor, String... inJar) {
        Set<String> jar = Set.of(inJar);
        URL here = SkyboundMain.class.getResource("SkyboundMain.class");
        return SkyboundMain.hasPart(f -> jar.contains(f) ? here : null, library, processor);
    }

    @Test
    @DisplayName("the game's jar has the 3D screens for Windows, Linux, and Macs with either processor")
    void everySystem() {
        String[] all = {"/glass.dll", "/libglass.so", "/libglass.dylib"};
        assertTrue(opensOn("glass.dll", "amd64", all));
        assertTrue(opensOn("libglass.so", "amd64", all));
        assertTrue(opensOn("libglass.dylib", "x86_64", all));
        assertTrue(opensOn("libglass.dylib", "aarch64", all));
        assertFalse(opensOn("libglass.so", "aarch64", all), "Linux on an ARM processor has no part in the jar");
        assertFalse(opensOn("libglass.dylib", "aarch64", "/glass.dll"), "a jar with the Windows part only");
        assertTrue(opensOn("libglass.so", "aarch64"), "a JavaFX from elsewhere brings its own part");
    }

    @Test
    @DisplayName("without JavaFX, or on another system, the player is told why and gets the classic screens")
    void fallsBack() {
        assertTrue(SkyboundMain.whyNotSkybound(false, true).contains("JavaFX"));
        assertTrue(SkyboundMain.whyNotSkybound(true, false).contains("another kind"));
        assertTrue(SkyboundMain.whyNotSkybound(true, false).contains("classic screens"));
    }
}
