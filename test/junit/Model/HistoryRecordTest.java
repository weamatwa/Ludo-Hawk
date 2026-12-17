package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T3.11 (Samir): one row of history.csv ({@link HistoryRecord}), in the course template's format (DATA-01): gameID,
 * difficulty, timestamp, the names of places 1 to 4, and the game time as HH:MM:SS. A row that isn't valid is never
 * written (DATA-02) and is skipped when read (DATA-03).
 */
@DisplayName("history.csv rows (DATA-01 to DATA-03)")
class HistoryRecordTest {

    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 17, 16, 44, 22);

    private static HistoryRecord row(int id, Difficulty level, LocalDateTime time, Duration duration, String... names) {
        return new HistoryRecord(id, level, time, Arrays.asList(names), duration);
    }

    private static HistoryRecord valid() {
        return row(3, Difficulty.HARD, TIME, Duration.ofMinutes(12), "Mor", "Noy", "", "");
    }

    /** The fields of a valid row, with one field replaced. */
    private static List<String> fieldsWith(int index, String value) {
        List<String> fields = new ArrayList<>(valid().toFields());
        fields.set(index, value);
        return fields;
    }

    // ---- writing: what a valid row is (DATA-02)

    @Test
    @DisplayName("HR-01: a valid row has no problem and is written in the template's order")
    void validRow() {
        assertNull(valid().problem());
        assertEquals(List.of("3", "hard", "17/12/2026;16:44:22", "Mor", "Noy", "", "", "00:12:00"), valid().toFields());
    }

    @ParameterizedTest(name = "game id {0}")
    @ValueSource(ints = {0, -1})
    @DisplayName("HR-02: a game id below 1 is a problem")
    void idBelowOne(int id) {
        assertEquals("game id must be 1 or more", row(id, Difficulty.EASY, TIME, Duration.ZERO, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-02b: game id 1, the lowest, is allowed")
    void idOne() {
        assertNull(row(1, Difficulty.EASY, TIME, Duration.ZERO, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-03: a row without a level is a problem")
    void noLevel() {
        assertEquals("level is missing", row(1, null, TIME, Duration.ZERO, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-04: a row without a date and time is a problem")
    void noTime() {
        assertEquals("date and time are missing", row(1, Difficulty.EASY, null, Duration.ZERO, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-05: a row without a game time is a problem")
    void noDuration() {
        assertEquals("game time is missing", row(1, Difficulty.EASY, TIME, null, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-05b: a game time of -1 second is a problem")
    void negativeDuration() {
        assertEquals("game time is missing", row(1, Difficulty.EASY, TIME, Duration.ofSeconds(-1), "A", "B").problem());
    }

    @Test
    @DisplayName("HR-06: a game time of 0 seconds, the lowest, is allowed")
    void zeroDuration() {
        assertNull(row(1, Difficulty.EASY, TIME, Duration.ZERO, "A", "B").problem());
    }

    @Test
    @DisplayName("HR-07: a row with one player is a problem; 2 is the lowest")
    void onePlayer() {
        assertEquals("a game needs at least 2 players", row(1, Difficulty.EASY, TIME, Duration.ZERO, "A").problem());
    }

    @Test
    @DisplayName("HR-08: an empty place before a later one is a problem")
    void gapInPlaces() {
        assertEquals("a place is empty before a later place",
                row(1, Difficulty.EASY, TIME, Duration.ZERO, "A", "", "C").problem());
    }

    @Test
    @DisplayName("HR-09: a row built without names still has 4 (empty) name columns")
    void noNamesFourColumns() {
        assertEquals(List.of("", "", "", ""), new HistoryRecord(1, Difficulty.EASY, TIME, null, Duration.ZERO).names());
    }

    @Test
    @DisplayName("HR-09b: a row built with 5 names keeps the first 4, the template's columns")
    void fiveNamesFourColumns() {
        assertEquals(List.of("A", "B", "C", "D"),
                row(1, Difficulty.EASY, TIME, Duration.ZERO, "A", "B", "C", "D", "E").names());
    }

    // ---- the game time, HH:MM:SS

    @ParameterizedTest(name = "{0} seconds is {1}")
    @CsvSource({"0, 00:00:00", "59, 00:00:59", "3599, 00:59:59", "86400, 24:00:00", "360000, 100:00:00"})
    @DisplayName("HR-10: the game time is written as HH:MM:SS, and hours go on past 24")
    void formatDuration(long seconds, String expected) {
        assertEquals(expected, HistoryRecord.formatDuration(Duration.ofSeconds(seconds)));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"00:59:59", "25:00:00", "100:00:00"})
    @DisplayName("HR-11: game times up to 59 minutes and 59 seconds, and past 24 hours, are read")
    void readsDuration(String text) {
        assertEquals(text, HistoryRecord.formatDuration(HistoryRecord.parseDuration(text)));
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @ValueSource(strings = {"00:60:00", "00:00:60", "-1:00:00", "00:-1:00", "12:00", "1:2:3:4", "aa:bb:cc", ""})
    @DisplayName("HR-12: a game time with 60 minutes or seconds, a negative part, or another shape is refused")
    void refusedDuration(String text) {
        assertThrows(NumberFormatException.class, () -> HistoryRecord.parseDuration(text));
    }

    // ---- reading: a row that isn't valid is skipped (DATA-03)

    @Test
    @DisplayName("HR-13: a written row reads back as the same row")
    void roundTrip() {
        assertEquals(valid(), HistoryRecord.parse(valid().toFields()));
    }

    @Test
    @DisplayName("HR-14: the template's sample spelling, with a space after the semicolon and around values, is read")
    void templateSpelling() {
        HistoryRecord r = HistoryRecord.parse(List.of(" 3", " Hard ", "17/12/2026; 16:44:22", "Mor", "Noy", "", "",
                " 00:12:00 "));
        assertNotNull(r);
        assertEquals(TIME, r.timestamp());
    }

    @ParameterizedTest(name = "date {0}")
    @ValueSource(strings = {"31/02/2026;10:00:00", "29/02/2026;10:00:00", "17/13/2026;10:00:00",
            "17/12/2026;24:00:00", "2026-12-17 10:00", "17/12/26;10:00:00"})
    @DisplayName("HR-15: a date that doesn't exist, or isn't written DD/MM/YYYY;HH:MM:SS, is skipped")
    void impossibleDate(String date) {
        assertNull(HistoryRecord.parse(fieldsWith(2, date)));
    }

    @Test
    @DisplayName("HR-16: 29 February of a leap year is a real date and is read")
    void leapDay() {
        assertNotNull(HistoryRecord.parse(fieldsWith(2, "29/02/2028;10:00:00")));
    }

    @ParameterizedTest(name = "game id \"{0}\"")
    @ValueSource(strings = {"x", "", "1.5", "0"})
    @DisplayName("HR-17: a game id that isn't a whole number of 1 or more is skipped")
    void badId(String id) {
        assertNull(HistoryRecord.parse(fieldsWith(0, id)));
    }

    @Test
    @DisplayName("HR-18: an unknown level is skipped")
    void unknownLevel() {
        assertNull(HistoryRecord.parse(fieldsWith(1, "expert")));
    }

    @Test
    @DisplayName("HR-19: a row with 7 columns, one fewer than the template's 8, is skipped")
    void sevenColumns() {
        assertNull(HistoryRecord.parse(valid().toFields().subList(0, 7)));
    }

    @Test
    @DisplayName("HR-19b: no row at all (null) is skipped, not a crash")
    void nullRow() {
        assertNull(HistoryRecord.parse(null));
    }

    @Test
    @DisplayName("HR-20: saving no game at all is a programming error, and the file isn't touched")
    void saveNull(@TempDir Path dir) {
        Path file = dir.resolve("history.csv");
        assertThrows(IllegalArgumentException.class, () -> new HistoryFile(file).save(null));
        assertFalse(Files.exists(file));
    }
}
