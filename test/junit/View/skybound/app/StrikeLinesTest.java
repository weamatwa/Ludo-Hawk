package View.skybound.app;

import Model.PlayerColor;
import View.skybound.art.rider.Rider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrikeLinesTest {

    @Test
    @DisplayName("every bird has six short whole sentences, and no two birds share one")
    void sixEach() {
        Set<String> seen = new HashSet<>();
        for (Rider r : Rider.values()) {
            List<String> lines = StrikeLines.all(r);
            assertEquals(6, lines.size());
            for (String s : lines) {
                assertTrue(s.length() <= StrikeLines.LONGEST, s);
                assertTrue(Character.isUpperCase(s.charAt(0)) && s.endsWith("."), s);
                assertTrue(seen.add(s), s);
            }
        }
    }

    @Test
    @DisplayName("a bird says all six before it repeats one, and never the same twice in a row")
    void noRepeats() {
        for (PlayerColor c : PlayerColor.values()) {
            for (long seed = -20; seed < 20; seed++) {
                Set<String> round = new HashSet<>();
                for (int n = 1; n <= 40; n++) {
                    assertNotEquals(StrikeLines.of(c, n, seed), StrikeLines.of(c, n + 1, seed));
                    if (n <= 6) {
                        round.add(StrikeLines.of(c, n, seed));
                    }
                }
                assertEquals(6, round.size());
            }
        }
    }

    @Test
    @DisplayName("the same capture of the same game always gets the same line; other games begin differently")
    void repeatable() {
        Set<String> first = new HashSet<>();
        for (long seed = 0; seed < 60; seed++) {
            assertEquals(StrikeLines.of(PlayerColor.BLUE, 1, seed), StrikeLines.of(PlayerColor.BLUE, 1, seed));
            first.add(StrikeLines.of(PlayerColor.BLUE, 1, seed));
        }
        assertTrue(first.size() >= 4);
    }

    @Test
    @DisplayName("each colour speaks with its own bird's words")
    void ownWords() {
        for (Rider r : Rider.values()) {
            assertTrue(StrikeLines.all(r).contains(StrikeLines.of(r.color(), 3, 9)));
        }
    }
}
