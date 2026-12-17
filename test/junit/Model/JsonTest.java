package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The small JSON reader and writer used for Supabase's answers (17.12.2026). */
class JsonTest {

    @Test
    @DisplayName("SB-J01: objects, arrays, numbers, true, false and null are read")
    void reads() {
        Object v = Json.parse("[{\"id\":7,\"x\":1.5,\"ok\":true,\"no\":false,\"n\":null,\"s\":\"a\\\"b\\u00e9\\n\"}]");
        Map<?, ?> row = (Map<?, ?>) ((List<?>) v).get(0);
        assertEquals(7L, row.get("id"));
        assertEquals(1.5, row.get("x"));
        assertEquals(true, row.get("ok"));
        assertEquals(false, row.get("no"));
        assertEquals(null, row.get("n"));
        assertEquals("a\"bé\n", row.get("s"));
    }

    @Test
    @DisplayName("SB-J02: a quoted string reads back the same, with quotes, backslashes, commas and new lines")
    void roundTrip() {
        String s = "Line 1, \"quoted\"\\ path\nline\t2 שלום";
        assertEquals(s, Json.parse(Json.quote(s)));
    }

    @Test
    @DisplayName("SB-J03: text that isn't JSON is refused")
    void refuses() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[1,2] x"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("<html>"));
    }
}
