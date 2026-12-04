package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T2.6: Template Method. Every data file is read and written by the same final steps of CsvFileStore. */
@DisplayName("CSV data files (Template Method)")
class CsvFileStoreTest {

    @TempDir
    Path dir;

    /** A tiny file of short notes, to watch the template call the steps a file fills in. */
    static final class NoteFile extends CsvFileStore<List<String>, DataFileException> {
        final List<String> calls = new ArrayList<>();
        private final boolean multiLine;

        NoteFile(Path path, boolean multiLine) {
            super(path, "note file", "note");
            this.multiLine = multiLine;
        }

        List<String> add(String note) throws DataFileException {
            return append(List.of("0", note));
        }

        @Override
        protected List<String> header() {
            return List.of("id", "note");
        }

        @Override
        protected List<String> parse(List<String> fields) {
            calls.add("parse");
            return fields.size() == 2 && !fields.get(1).isEmpty() ? List.copyOf(fields) : null;
        }

        @Override
        protected List<String> toFields(List<String> record) {
            calls.add("toFields");
            return record;
        }

        @Override
        protected String problemWith(List<String> record) {
            calls.add("problemWith");
            return record.get(1).length() > 20 ? "a note is at most 20 letters" : null;
        }

        @Override
        protected List<String> withId(List<String> record, int id) {
            calls.add("withId " + id);
            return List.of(String.valueOf(id), record.get(1));
        }

        @Override
        protected DataFileException failure(String message, Throwable cause) {
            return new DataFileException(message, cause);
        }

        @Override
        protected boolean fieldsMaySpanLines() {
            return multiLine;
        }
    }

    @Test
    @DisplayName("the template methods are final and the steps are left to each file")
    void templateShape() throws Exception {
        assertTrue(Modifier.isAbstract(CsvFileStore.class.getModifiers()));
        for (String template : List.of("read", "append", "replaceAll", "replaceAllDroppingUnreadableRows")) {
            Method m = method(template);
            assertTrue(Modifier.isFinal(m.getModifiers()), template + " is final");
        }
        for (String step : List.of("header", "parse", "toFields", "problemWith", "withId", "failure")) {
            assertTrue(Modifier.isAbstract(method(step).getModifiers()), step + " is filled in by each file");
        }
        for (String hook : List.of("fieldsMaySpanLines", "allowsExtraColumns", "allowsRewrite", "encodingAdvice", "conflict")) {
            Method m = method(hook);
            assertTrue(!Modifier.isAbstract(m.getModifiers()) && !Modifier.isFinal(m.getModifiers()), hook + " is a hook");
        }
        assertTrue(CsvFileStore.class.isAssignableFrom(HistoryFile.class));
        assertTrue(CsvFileStore.class.isAssignableFrom(QuestionBankFile.class));
    }

    @Test
    @DisplayName("adding a record runs the steps in the template's order: id, check, fields, then write")
    void appendCallsTheStepsInOrder() throws Exception {
        NoteFile notes = new NoteFile(dir.resolve("notes.csv"), false);
        assertEquals(List.of("1", "first"), notes.add("first"));
        assertEquals(List.of("withId 1", "problemWith", "toFields"), notes.calls);
        notes.calls.clear();
        notes.add("second");
        assertEquals(List.of("withId 2", "problemWith", "toFields"), notes.calls);
        assertEquals("id,note\r\n1,first\r\n2,second\r\n", Files.readString(dir.resolve("notes.csv"), StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("a record the file's own check refuses is never written, and the file's exception says why")
    void ownCheckStopsTheWrite() throws Exception {
        NoteFile notes = new NoteFile(dir.resolve("notes.csv"), false);
        notes.add("short");
        byte[] before = Files.readAllBytes(dir.resolve("notes.csv"));
        DataFileException e = assertThrows(DataFileException.class, () -> notes.add("this note is far too long"));
        assertEquals("The note wasn't saved: a note is at most 20 letters.", e.getMessage());
        assertArrayEquals(before, Files.readAllBytes(dir.resolve("notes.csv")));
    }

    @Test
    @DisplayName("the line-break hook: off, a quoted line break breaks the row; on, it stays inside the field")
    void lineBreakHook() throws Exception {
        Path file = dir.resolve("notes.csv");
        Files.writeString(file, "id,note\r\n\"1\",\"two\r\nlines\"\r\n2,plain\r\n", StandardCharsets.UTF_8);
        CsvFileStore.Rows<List<String>> lineByLine = new NoteFile(file, false).read();
        assertEquals(List.of(List.of("2", "plain")), lineByLine.records());
        assertEquals(2, lineByLine.skippedRows(), "both halves of the split row are broken");
        CsvFileStore.Rows<List<String>> quoted = new NoteFile(file, true).read();
        assertEquals(List.of(List.of("1", "two\r\nlines"), List.of("2", "plain")), quoted.records());
        assertEquals(0, quoted.skippedRows());
    }

    @Test
    @DisplayName("the strict rules only let a row span lines when every field is quoted, as the game writes such rows")
    void multiLineRowsMustBeFullyQuoted() throws Exception {
        Path file = dir.resolve("notes.csv");
        Files.writeString(file, "id,note\r\n1,\"two\r\nlines\"\r\n2,plain\r\n", StandardCharsets.UTF_8);
        CsvFileStore.Rows<List<String>> rows = new NoteFile(file, true).read();
        assertEquals(List.of(List.of("2", "plain")), rows.records(), "the half-quoted row is not read as one");
        assertEquals(List.of(2, 3), rows.skippedLines(), "both of its lines are reported, nothing is dropped silently");
        NoteFile notes = new NoteFile(dir.resolve("written.csv"), true);
        notes.add("one\nline more");
        assertEquals("id,note\r\n\"1\",\"one\nline more\"\r\n", Files.readString(dir.resolve("written.csv"), StandardCharsets.UTF_8));
        assertEquals(List.of(List.of("1", "one\nline more")), notes.read().records());
    }

    @Test
    @DisplayName("the history file keeps the template's exact header and line endings, through the shared steps")
    void historyStillUsesTheTemplate() throws Exception {
        Path file = dir.resolve(HistoryFile.FILE_NAME);
        HistoryFile history = new HistoryFile(file, ZoneOffset.UTC);
        GameResult result = new GameResult(Difficulty.HARD, Instant.parse("2026-11-27T10:00:00Z"), Duration.ofSeconds(3725),
                List.of(new Player("נועה, \"N\"", PlayerColor.GREEN), new Player("سارة", PlayerColor.YELLOW)));
        HistoryRecord row = history.save(result);
        assertEquals(1, row.gameId());
        assertEquals("gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,3rd_place_name,"
                + "4rd_place_name,game_duration(HH:MM:SS)\r\n1,hard,27/11/2026;10:00:00,\"נועה, \"\"N\"\"\",سارة,,,01:02:05\r\n",
                Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(List.of(row), history.load().records());
    }

    @Test
    @DisplayName("formula-like names are protected in CSV and read back exactly (DATA-02)")
    void formulaLikeNamesRoundTrip() throws Exception {
        Path file = dir.resolve(HistoryFile.FILE_NAME);
        HistoryFile history = new HistoryFile(file, ZoneOffset.UTC);
        Instant end = Instant.parse("2026-11-27T10:00:00Z");
        List<String> first = List.of("=1+2", "+SUM(A1:A9)", "-3", "@admin");
        List<String> second = List.of("=\"one,two\"", "\tTabbed", "\rReturn", "'=literal");
        List<List<String>> games = List.of(first, second);
        List<HistoryRecord> saved = new ArrayList<>();
        for (List<String> names : games) {
            List<Player> players = new ArrayList<>();
            for (int i = 0; i < names.size(); i++) {
                players.add(new Player(names.get(i), PlayerColor.values()[i]));
            }
            saved.add(history.save(new GameResult(Difficulty.HARD, end, Duration.ofSeconds(3725), players)));
        }
        assertEquals(first, saved.get(0).names());
        assertEquals(second, saved.get(1).names());
        assertEquals(String.join(",", HistoryRecord.HEADER) + "\r\n"
                + "1,hard,27/11/2026;10:00:00,'=1+2,'+SUM(A1:A9),'-3,'@admin,01:02:05\r\n"
                + "2,hard,27/11/2026;10:00:00,\"'=\"\"one,two\"\"\",'\tTabbed,\"'\rReturn\",''=literal,01:02:05\r\n",
                Files.readString(file, StandardCharsets.UTF_8), "formula-like fields have a protection prefix");
        HistoryFile.Loaded loaded = new HistoryFile(file, ZoneOffset.UTC).load();
        assertEquals(saved, loaded.records());
        assertEquals(0, loaded.skippedRows());
        assertNull(loaded.error());
    }

    @Test
    @DisplayName("question text and answers are protected on creation and append (FR-45)")
    void formulaLikeQuestionsRoundTrip() throws Exception {
        Path file = dir.resolve(QuestionBankFile.FILE_NAME);
        QuestionBankFile bank = new QuestionBankFile(file);
        Question first = new Question(1, "=Which?", Difficulty.EASY, List.of("+one", "-two", "@three", "'=four"), 1);
        assertTrue(bank.createIfMissing(List.of(first)));
        assertEquals(Csv.join(QuestionBankFile.HEADER) + "\r\n1,easy,'=Which?,'+one,'-two,'@three,''=four,2\r\n",
                Files.readString(file, StandardCharsets.UTF_8));
        Question draft = Question.draft("\tWhich?", Difficulty.HARD, List.of("\rReturn", "B", "C", "D"), 2);
        Question second = bank.add(draft);
        assertEquals("\tWhich?", second.text());
        assertEquals("\rReturn", second.answers().get(0));
        assertTrue(Files.readString(file).contains("\"'\tWhich?\",\"'\rReturn\""));
        assertEquals(List.of(first, second), bank.load().records());
    }

    @Test
    @DisplayName("a game whose players don't all fit the four name columns isn't saved, as before")
    void tooManyPlayersForTheTemplate() {
        Path file = dir.resolve(HistoryFile.FILE_NAME);
        List<Player> five = new ArrayList<>();
        for (PlayerColor c : PlayerColor.values()) {
            five.add(new Player("P" + c.ordinal(), c));
        }
        five.add(new Player("P5", PlayerColor.GREEN));
        HistoryException e = assertThrows(HistoryException.class, () -> new HistoryFile(file, ZoneOffset.UTC)
                .save(new GameResult(Difficulty.EASY, Instant.parse("2026-11-27T10:00:00Z"), Duration.ofMinutes(5), five)));
        assertEquals("The game wasn't saved: the number of names doesn't match the number of players.", e.getMessage());
        assertTrue(Files.notExists(file));
    }

    @Test
    @DisplayName("the history and the question bank are separate files, and saving one leaves the other alone (DATA-04)")
    void filesStaySeparate() throws Exception {
        HistoryFile history = new HistoryFile(dir.resolve(HistoryFile.FILE_NAME), ZoneOffset.UTC);
        QuestionBankFile questions = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
        questions.add(QuestionTest.question(0, Difficulty.EASY));
        history.save(new GameResult(Difficulty.EASY, Instant.parse("2026-11-27T10:00:00Z"), Duration.ofMinutes(5),
                List.of(new Player("A", PlayerColor.GREEN), new Player("B", PlayerColor.RED))));
        assertEquals(1, questions.load().records().size());
        assertEquals(1, history.load().records().size());
        assertTrue(Files.readString(dir.resolve("questions.csv"), StandardCharsets.UTF_8).startsWith("id,level,question"));
    }

    @Test
    @DisplayName("1,000 games of history are read well within 2 seconds (NFR-03)")
    void thousandGames() throws Exception {
        StringBuilder text = new StringBuilder(String.join(",", HistoryRecord.HEADER)).append("\r\n");
        for (int id = 1; id <= 1000; id++) {
            text.append(id).append(",medium,01/11/2026;12:00:00,Noa,Omer,Lior,Dana,00:42:10\r\n");
        }
        Path file = dir.resolve(HistoryFile.FILE_NAME);
        Files.writeString(file, text, StandardCharsets.UTF_8);
        HistoryFile.Loaded loaded = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> new HistoryFile(file).load());
        assertEquals(1000, loaded.records().size());
        assertNull(loaded.error());
    }

    @Test
    @DisplayName("Csv.rows: line by line it splits exactly as before; the strict mode keeps quoted line breaks and counts lines")
    void csvRows() {
        String text = "\"a\",\"b\nc\",\"d\"\r\ne,f\r\n";
        List<Csv.Row> lines = Csv.rows(text, false);
        assertEquals(List.of("\"a\",\"b", "c\",\"d\"", "e,f", ""), lines.stream().map(Csv.Row::text).toList());
        assertNull(lines.get(0).fields(), "an open quote on its own line is a broken row");
        List<Csv.Row> records = Csv.rows(text, true);
        assertEquals(List.of(List.of("a", "b\nc", "d"), List.of("e", "f"), List.of("")),
                records.stream().map(Csv.Row::fields).toList());
        assertEquals(List.of("a,\"b", "c\",d", "e,f", ""), Csv.rows("a,\"b\nc\",d\r\ne,f\r\n", true).stream().map(Csv.Row::text).toList(),
                "a half-quoted row doesn't span lines: each line is a row of its own");
        assertEquals(List.of(List.of("x", "y")), Csv.rows("x,y", true).stream().map(Csv.Row::fields).toList());
        assertEquals(List.of(1, 2, 3, 4), lines.stream().map(Csv.Row::line).toList(), "line by line, one row per line");
        assertEquals(List.of(1, 3, 4), records.stream().map(Csv.Row::line).toList(), "the first row takes lines 1 and 2");
    }

    private static Method method(String name) {
        for (Method m : CsvFileStore.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                return m;
            }
        }
        throw new AssertionError("no method " + name);
    }
}
