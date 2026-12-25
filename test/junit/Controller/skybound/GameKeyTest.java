package Controller.skybound;

import javafx.scene.input.KeyCode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The keys of a game do what the help says. */
class GameKeyTest {

    @Test
    @DisplayName("every key the help and the README name does what they say")
    void asWritten() {
        Map<KeyCode, GameKey> written = Map.ofEntries(Map.entry(KeyCode.SPACE, GameKey.CONFIRM),
                Map.entry(KeyCode.TAB, GameKey.NEXT_PIECE), Map.entry(KeyCode.V, GameKey.VISION),
                Map.entry(KeyCode.H, GameKey.HELP), Map.entry(KeyCode.T, GameKey.CHAT),
                Map.entry(KeyCode.S, GameKey.SKIP), Map.entry(KeyCode.F, GameKey.SPEED),
                Map.entry(KeyCode.ESCAPE, GameKey.PAUSE), Map.entry(KeyCode.B, GameKey.FLAT_BOARD),
                Map.entry(KeyCode.C, GameKey.FIRST_VIEW));
        written.forEach((key, does) -> assertEquals(does, GameKey.of(key), key.getName()));
    }

    @Test
    @DisplayName("1 to 4 choose the four answers, on both number rows; 0, 5 and the others choose none")
    void answers() {
        List<List<KeyCode>> rows = List.of(
                List.of(KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4),
                List.of(KeyCode.NUMPAD1, KeyCode.NUMPAD2, KeyCode.NUMPAD3, KeyCode.NUMPAD4));
        for (List<KeyCode> row : rows) {
            for (int i = 0; i < 4; i++) {
                assertEquals(GameKey.ANSWER, GameKey.of(row.get(i)));
                assertEquals(i, GameKey.answer(row.get(i)));
            }
        }
        assertEquals(8, Arrays.stream(KeyCode.values()).filter(k -> GameKey.of(k) == GameKey.ANSWER).count());
    }

    @Test
    @DisplayName("nothing in a game is without a key, and the keys that work everywhere do nothing more here")
    void complete() {
        Set<GameKey> reached = EnumSet.noneOf(GameKey.class);
        for (KeyCode k : KeyCode.values()) {
            reached.add(GameKey.of(k));
        }
        assertEquals(EnumSet.allOf(GameKey.class), reached);
        assertEquals(GameKey.NONE, GameKey.of(KeyCode.F3));
        assertEquals(GameKey.NONE, GameKey.of(KeyCode.F11));
        assertEquals(GameKey.NONE, GameKey.of(KeyCode.D));
    }
}
