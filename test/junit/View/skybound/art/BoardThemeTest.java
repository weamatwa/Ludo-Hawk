package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.AmbientLight;
import javafx.scene.LightBase;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The board themes, without a screen: what they change, what they must not, and that the usual look comes back. */
@DisplayName("Board themes")
class BoardThemeTest {

    private final SkyboundArt art = new SkyboundArt();

    @ParameterizedTest
    @ValueSource(strings = {"", "sunrise", "SUNSET", " frost"})
    @DisplayName("an unknown theme is the usual look, also after a real one")
    void unknown(String name) {
        List<Color> usual = lights();
        art.setTheme("stars");
        assertNotEquals(usual, lights());
        art.setTheme(name);
        assertEquals("", art.theme());
        assertNull(art.scenery());
        assertEquals(usual, lights());
        assertTrue(art.isSkyReady(1366, 768), "the usual sky is there at once");
    }

    @Test
    @DisplayName("no theme at all (null) is the usual look")
    void none() {
        art.setTheme("frost");
        art.setTheme(null);
        assertEquals("", art.theme());
        assertNull(art.scenery());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sunset", "frost", "stars"})
    @DisplayName("day and night stay the player's setting: each theme has both, and follows a change at once")
    void dayAndNight(String name) {
        art.setMode(ArtKit.Mode.DAY);
        art.setTheme(name);
        Scenery day = art.scenery();
        assertEquals(name, art.theme());
        assertTrue(!day.night());
        art.setMode(ArtKit.Mode.NIGHT);
        assertTrue(art.scenery().night());
        assertEquals(name, art.scenery().theme());
        art.setMode(ArtKit.Mode.DAY);
        assertSame(day, art.scenery());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sunset", "frost", "stars"})
    @DisplayName("texts, gold and the players' colours are the same in every theme")
    void meaning(String name) {
        for (ArtKit.Mode mode : ArtKit.Mode.values()) {
            art.setTheme("");
            art.setMode(mode);
            List<Color> before = palette();
            art.setTheme(name);
            assertEquals(before, palette());
        }
    }

    @ParameterizedTest
    @EnumSource(ArtKit.Mode.class)
    @DisplayName("text on the sky reads well (4.5 to 1) on every sky and cloud of every theme, also in the evening")
    void contrast(ArtKit.Mode mode) {
        art.setMode(mode);
        for (String name : List.of("sunset", "frost", "stars")) {
            art.setTheme(name);
            Scenery.Sky sky = art.scenery().sky();
            for (List<Color> colors : List.of(sky.colors(), sky.evening(), sky.golden())) {
                for (Color c : colors) {
                    assertReadable(c, name);
                    assertReadable(c.interpolate(sky.cloudBase(), sky.cloudShare()), name + " under a dark cloud");
                }
            }
            assertReadable(sky.colors().get(1).interpolate(sky.cloudLight(), sky.cloudShare()), name + " in a cloud");
        }
    }

    private void assertReadable(Color sky, String what) {
        double a = light(art.palette().text());
        double b = light(sky);
        double contrast = (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
        assertTrue(contrast >= 4.5, what + " " + sky + ": " + contrast);
    }

    private static double light(Color c) {
        return .2126 * linear(c.getRed()) + .7152 * linear(c.getGreen()) + .0722 * linear(c.getBlue());
    }

    private static double linear(double v) {
        return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }

    private List<Color> palette() {
        ArtKit.Palette p = art.palette();
        List<Color> all = new ArrayList<>(List.of(p.text(), p.mutedText(), p.gold(), p.glass(), p.engraving()));
        for (PlayerColor c : PlayerColor.values()) {
            all.add(p.player(c));
        }
        return all;
    }

    private List<Color> lights() {
        List<LightBase> lights = art.islandLights(100, 100);
        assertTrue(lights.get(1) instanceof AmbientLight);
        return lights.stream().map(LightBase::getColor).toList();
    }
}
