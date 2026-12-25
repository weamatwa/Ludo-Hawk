package View.skybound.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrawRollsTest {

    @Test
    @DisplayName("the starter always has the only highest die, and every die shows 1 to 6")
    void starterIsHighest() {
        for (int players = 2; players <= 4; players++) {
            for (int starter = 0; starter < players; starter++) {
                for (long seed = 0; seed < 5000; seed++) {
                    int[] v = DrawRolls.of(players, starter, seed);
                    assertEquals(players, v.length);
                    for (int i = 0; i < players; i++) {
                        assertTrue(v[i] >= 1 && v[i] <= 6);
                        assertTrue(i == starter || v[i] < v[starter], "seed " + seed);
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("the same seed gives the same dice")
    void repeatable() {
        for (long seed = -50; seed < 50; seed++) {
            assertArrayEquals(DrawRolls.of(4, 2, seed), DrawRolls.of(4, 2, seed));
        }
    }

    @Test
    @DisplayName("other seeds give other dice: every value a winner or a loser can have turns up")
    void varied() {
        Set<Integer> won = new HashSet<>();
        Set<Integer> lost = new HashSet<>();
        for (long seed = 0; seed < 2000; seed++) {
            int[] v = DrawRolls.of(2, 1, seed);
            won.add(v[1]);
            lost.add(v[0]);
        }
        assertEquals(Set.of(2, 3, 4, 5, 6), won);
        assertEquals(Set.of(1, 2, 3, 4, 5), lost);
    }

    @Test
    @DisplayName("a starter who doesn't play is refused")
    void wrongStarter() {
        assertThrows(IllegalArgumentException.class, () -> DrawRolls.of(3, 3, 1));
        assertThrows(IllegalArgumentException.class, () -> DrawRolls.of(3, -1, 1));
    }
}
