package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
        assertNull(row.get("n"));
        assertTrue(row.containsKey("n"), "a null value is kept as a key with null");
        assertEquals("a\"bé\n", row.get("s"));
    }

    @Test
    @DisplayName("SB-J02: a quoted string reads back the same, with quotes, backslashes, commas and new lines")
    void roundTrip() {
        String s = "Line 1, \"quoted\"\\ path\nline\t2 שלום";
        assertEquals(s, Json.parse(Json.quote(s)));
    }

    // SB-J03 had three inputs in one test; each input is its own case now, with more of them (T3.11, Samir)
    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @ValueSource(strings = {"{\"a\":", "[1,2] x", "<html>", "", "   ", "\"abc", "\"abc\\", "\"\\u12\"",
            "\"\\u12zz\"", "\"\\q\"", "1.2.3", "-", "tru", "nul", "{\"a\" 1}", "[1 2]", "{a:1}",
            "99999999999999999999"})
    @DisplayName("SB-J03: text that isn't JSON is refused")
    void refuses(String text) {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(text));
    }

    @Test
    @DisplayName("SB-J04: the escapes \\b, \\f and \\/ are read")
    void shortEscapes() {
        assertEquals("\b\f/", Json.parse("\"\\b\\f\\/\""));
    }

    @ParameterizedTest(name = "{0} reads as {1}")
    @CsvSource({"\\u05d0\\u05d1, אב", "\\u0041\\u00e9, Aé"})
    @DisplayName("SB-J04b: \\u escapes are read, Hebrew letters included")
    void unicodeEscapes(String escaped, String expected) {
        assertEquals(expected, Json.parse("\"" + escaped + "\""));
    }

    @Test
    @DisplayName("SB-J05: control characters are written as escapes and read back the same")
    void controlCharacters() {
        String s = "a\rb\tc\u0001d";
        String quoted = Json.quote(s);
        assertEquals("\"a\\rb\\tc\\u0001d\"", quoted);
        assertEquals(s, Json.parse(quoted));
    }

    @Test
    @DisplayName("SB-J06: the largest long is read as a whole number; one more is refused")
    void longBoundary() {
        assertEquals(Long.MAX_VALUE, Json.parse(String.valueOf(Long.MAX_VALUE)));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("9223372036854775808"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"1e3", "2.5E-1", "-0.5"})
    @DisplayName("SB-J07: numbers with a point or an exponent are read as decimals")
    void decimals(String n) {
        assertEquals(Double.parseDouble(n), Json.parse(n));
    }

    @Test
    @DisplayName("SB-J08: empty objects and arrays, with spaces around, are read")
    void emptyContainers() {
        assertEquals(Map.of(), Json.parse(" { } "));
        assertEquals(List.of(), Json.parse("\n[ ]\t"));
    }

    @Test
    @DisplayName("SB-J09: objects keep the order of their keys, and a repeated key keeps its last value")
    void keyOrder() {
        Map<?, ?> m = (Map<?, ?>) Json.parse("{\"b\":1,\"a\":2,\"b\":3}");
        assertEquals(List.of("b", "a"), List.copyOf(m.keySet()));
        assertEquals(3L, m.get("b"));
    }
}
