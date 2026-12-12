package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11: writing and reading one CSV line with {@link Csv}. Reading whole files with {@code Csv.rows} is tested in
 * {@code CsvFileStoreTest}. The methods are static and use no files, so there is nothing to set up.
 */
class CsvTest {

    @Test
    @DisplayName("JU-F01: plain fields are joined with commas")
    void testJoinPlainFields() {
        assertEquals("1,easy,Mor", Csv.join(List.of("1", "easy", "Mor")));
    }

    @Test
    @DisplayName("JU-F02: only the field with a comma is quoted")
    void testJoinQuotesFieldWithComma() {
        assertEquals("1,\"red, blue\",x", Csv.join(List.of("1", "red, blue", "x")));
    }

    @Test
    @DisplayName("JU-F03: quotes inside a field are doubled")
    void testJoinDoublesQuotes() {
        assertEquals("\"say \"\"hi\"\"\"", Csv.join(List.of("say \"hi\"")));
    }

    @Test
    @DisplayName("JU-F04: a null field is written as an empty one")
    void testJoinNullBecomesEmpty() {
        assertEquals("a,,c", Csv.join(Arrays.asList("a", null, "c")));
    }

    @Test
    @DisplayName("JU-F05: joinAllQuoted quotes plain fields too")
    void testJoinAllQuotedQuotesEveryField() {
        assertEquals("\"1\",\"easy\"", Csv.joinAllQuoted(List.of("1", "easy")));
    }

    @Test
    @DisplayName("JU-F06: a plain line is split at its commas")
    void testSplitPlainLine() {
        assertEquals(List.of("1", "easy", "Mor"), Csv.split("1,easy,Mor"));
    }

    @Test
    @DisplayName("JU-F07: a comma inside quotes stays in its field")
    void testSplitKeepsQuotedComma() {
        assertEquals(List.of("1", "red, blue", "x"), Csv.split("1,\"red, blue\",x"));
    }

    @Test
    @DisplayName("JU-F08: an empty field in the middle is kept")
    void testSplitKeepsEmptyMiddleField() {
        assertEquals(List.of("a", "", "c"), Csv.split("a,,c"));
    }

    @Test
    @DisplayName("JU-F09: a doubled quote is read as one")
    void testSplitReadsDoubledQuoteAsOne() {
        assertEquals(List.of("say \"hi\""), Csv.split("\"say \"\"hi\"\"\""));
    }

    @Test
    @DisplayName("JU-F10: a quote that is never closed gives null")
    void testSplitUnclosedQuoteReturnsNull() {
        assertNull(Csv.split("1,\"easy"));
    }

    @Test
    @DisplayName("JU-F11: an empty line has one empty field")
    void testSplitEmptyLineGivesOneField() {
        assertEquals(List.of(""), Csv.split(""));
    }

    @Test
    @DisplayName("JU-F12: all three line breaks split a row's text")
    void testLinesSplitsAllLineBreaks() {
        assertArrayEquals(new String[] {"a", "b", "c", "d"}, Csv.lines("a\r\nb\rc\nd"));
    }
}
