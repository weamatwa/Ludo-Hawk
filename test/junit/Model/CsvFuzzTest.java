package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.6: a seeded fuzz of the two CSV readers, history.csv and questions.csv. Damaged files never crash the reader and
 * never change the file; a broken row is skipped and its line is reported, and the good rows around it are still read
 * (NFR-04, DATA-03). The seeds are fixed, so a failure names the file that caused it and happens again on every run.
 */
@DisplayName("CSV readers under random damage (NFR-04, DATA-03)")
class CsvFuzzTest {

    private static final long SEED = 20261204L;
    private static final int FILES = 3_000;
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final List<String> NAMES = List.of("Noa", "Omer", "Lior", "Dana", "נועה", "سارة", "A, \"B\"",
            "=1+2", "+SUM(A1)", "-3", "@x", "a;b", "  spaced  ");
    private static final List<String> TEXTS = List.of("What does MVC stand for?", "Which pattern, if any, fits?",
            "Is \"final\" a keyword?", "מה זה UML?", "ما هو الكائن؟", "Two\nlines", "a, b\nand \"c\"\nthree lines");
    private static final List<String> NOISE = List.of(",", "\"", "\"\"", "\r\n", "\n", "\r", "\uFEFF", ";", " ", "\t",
            "\u0000", "0", "9", "-", "x", "ש", "😀", "\uD800", ",,,,,,,", "\",\"");

    @TempDir
    Path dir;

    // ---- the rows the game itself would write ----

    private static HistoryRecord game(Random random, int id) {
        int players = 2 + random.nextInt(3);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            names.add(NAMES.get(random.nextInt(NAMES.size())));
        }
        LocalDateTime time = LocalDateTime.of(2020 + random.nextInt(7), 1 + random.nextInt(12), 1 + random.nextInt(28),
                random.nextInt(24), random.nextInt(60), random.nextInt(60));
        HistoryRecord record = new HistoryRecord(id, level(random), time, names, Duration.ofSeconds(random.nextInt(200_000)));
        assertNull(record.problem(), "the generator makes valid games");
        return record;
    }

    private static Question question(Random random, int id) {
        List<String> answers = List.of("first " + id, "second, " + id, "\"third\" " + id,
                (random.nextBoolean() ? "fourth " : "fourth\n") + id);
        Question q = new Question(id, TEXTS.get(random.nextInt(TEXTS.size())), level(random), answers, random.nextInt(4));
        assertTrue(q.isValid(), "the generator makes valid questions");
        return q;
    }

    private static Difficulty level(Random random) {
        return Difficulty.values()[random.nextInt(Difficulty.values().length)];
    }

    private static String historyRow(HistoryRecord record) {
        return Csv.join(record.toFields());
    }

    /** As the question file writes a row: every field quoted when a field holds a line break. */
    private String questionRow(Question q) {
        List<String> fields = new QuestionBankFile(dir.resolve("unused.csv")).toFields(q);
        return fields.stream().anyMatch(f -> f.contains("\n")) ? Csv.joinAllQuoted(fields) : Csv.join(fields);
    }

    // ---- broken rows whose fate is known ----

    /** A history row that can't be a game: too few fields, or a field that can't be read. Never blank, never quoted. */
    private static String brokenHistoryRow(Random random, int id) {
        List<String> fields = new ArrayList<>(List.of(String.valueOf(id), "easy", "01/11/2026;12:00:00", "Noa", "Omer", "", "",
                "00:42:10"));
        switch (random.nextInt(8)) {
            case 0 -> fields = fields.subList(0, 1 + random.nextInt(fields.size() - 1));
            case 1 -> fields.set(0, random.nextBoolean() ? "x" : "0");
            case 2 -> fields.set(1, "extreme");
            case 3 -> fields.set(2, random.nextBoolean() ? "31/02/2026;12:00:00" : "2026-11-01 12:00");
            case 4 -> fields.set(7, "ab:cd:ef");
            case 5 -> fields.set(3, "");
            case 6 -> fields.set(4, "");
            default -> {
                return "junk " + random.nextInt(1000);
            }
        }
        return Csv.join(fields);
    }

    /** A question row that can't be kept: wrong field count, unreadable field, or an id already in the file. */
    private String brokenQuestionRow(Random random, int id, List<Question> kept) {
        List<String> fields = new ArrayList<>(List.of(String.valueOf(id), "easy", "Q?", "a", "b", "c", "d", "1"));
        switch (random.nextInt(9)) {
            case 0 -> fields = fields.subList(0, 1 + random.nextInt(fields.size() - 1));
            case 1 -> fields.add("extra");
            case 2 -> fields.set(0, random.nextBoolean() ? "x" : "-4");
            case 3 -> fields.set(1, "extreme");
            case 4 -> fields.set(7, random.nextBoolean() ? "5" : "0");
            case 5 -> fields.set(4, "A");
            case 6 -> fields.set(2, " ");
            case 7 -> {
                if (!kept.isEmpty()) {
                    return questionRow(kept.get(random.nextInt(kept.size())));
                }
                fields.set(3, "");
            }
            default -> {
                return "junk " + random.nextInt(1000);
            }
        }
        return Csv.join(fields);
    }

    // ---- reading the files ----

    private record Expected<R>(String text, List<R> records, List<Integer> skippedLines) {
    }

    @Test
    @DisplayName("good and broken history rows mixed: every good game is read in order, every broken row is skipped and its line reported")
    void historyRowsSkippedAndReported() throws Exception {
        Random random = new Random(SEED);
        Path file = dir.resolve(HistoryFile.FILE_NAME);
        for (int n = 0; n < 300; n++) {
            Expected<HistoryRecord> expected = history(random);
            byte[] bytes = withBom(random, expected.text());
            Files.write(file, bytes);
            HistoryFile.Loaded loaded = new HistoryFile(file).load();
            String where = "history file " + n;
            assertNull(loaded.error(), where);
            assertEquals(expected.records(), loaded.records(), where);
            assertEquals(expected.skippedLines(), new HistoryFile(file).read().skippedLines(), where);
            assertEquals(expected.skippedLines().size(), loaded.skippedRows(), where);
            assertArrayEquals(bytes, Files.readAllBytes(file), where + " is never changed by reading it");
        }
    }

    @Test
    @DisplayName("good and broken question rows mixed: every good question is read in order, every broken row is skipped and its line reported")
    void questionRowsSkippedAndReported() throws Exception {
        Random random = new Random(SEED + 1);
        Path file = dir.resolve(QuestionBankFile.FILE_NAME);
        for (int n = 0; n < 300; n++) {
            Expected<Question> expected = questions(random);
            byte[] bytes = withBom(random, expected.text());
            Files.write(file, bytes);
            CsvFileStore.Rows<Question> rows = new QuestionBankFile(file).load();
            String where = "question file " + n;
            assertNull(rows.error(), where);
            assertEquals(expected.records(), rows.records(), where);
            assertEquals(expected.skippedLines(), rows.skippedLines(), where);
            assertArrayEquals(bytes, Files.readAllBytes(file), where + " is never changed by reading it");
        }
    }

    @Test
    @DisplayName("a damaged or foreign first line: the file isn't read, nothing is shown from it, and it isn't changed")
    void wrongHeaderIsReported() throws Exception {
        Random random = new Random(SEED + 2);
        Path history = dir.resolve(HistoryFile.FILE_NAME);
        Path questions = dir.resolve(QuestionBankFile.FILE_NAME);
        for (int n = 0; n < 200; n++) {
            String historyText = history(random).text();
            String questionText = questions(random).text();
            byte[] h = withBom(random, damageFirstLine(random, historyText));
            byte[] q = withBom(random, damageFirstLine(random, questionText));
            Files.write(history, h);
            Files.write(questions, q);
            HistoryFile.Loaded loadedHistory = new HistoryFile(history).load();
            CsvFileStore.Rows<Question> loadedQuestions = new QuestionBankFile(questions).load();
            assertEquals("The history file's first line isn't the expected header, so it wasn't read.", loadedHistory.error(),
                    "history file " + n);
            assertEquals("The question file's first line isn't the expected header, so it wasn't read.", loadedQuestions.error(),
                    "question file " + n);
            assertTrue(loadedHistory.records().isEmpty() && loadedHistory.skippedRows() == 0);
            assertTrue(loadedQuestions.records().isEmpty() && loadedQuestions.skippedRows() == 0);
            assertArrayEquals(h, Files.readAllBytes(history));
            assertArrayEquals(q, Files.readAllBytes(questions));
        }
    }

    @Test
    @DisplayName("3,000 randomly damaged files, half of each kind (bytes, quotes, commas, line breaks, BOMs, cut rows): no crash, no change, a consistent report")
    void randomDamageNeverCrashes() throws Exception {
        Random random = new Random(SEED + 3);
        Path history = dir.resolve(HistoryFile.FILE_NAME);
        Path questions = dir.resolve(QuestionBankFile.FILE_NAME);
        int[] outcomes = new int[3];
        for (int n = 0; n < FILES / 2; n++) {
            byte[] h = damage(random, history(random).text());
            byte[] q = damage(random, questions(random).text());
            Files.write(history, h);
            Files.write(questions, q);
            String where = " (seed " + (SEED + 3) + ", file " + n + ")";
            CsvFileStore.Rows<HistoryRecord> historyRows = readSafely(() -> new HistoryFile(history).read(), "history" + where);
            CsvFileStore.Rows<Question> questionRows = readSafely(() -> new QuestionBankFile(questions).load(), "questions" + where);
            check(historyRows, h, false, "history" + where);
            check(questionRows, q, true, "questions" + where);
            for (HistoryRecord record : historyRows.records()) {
                assertNull(record.problem(), "history" + where + " shows only valid games");
            }
            Set<Integer> ids = new HashSet<>();
            for (Question question : questionRows.records()) {
                assertTrue(question.isValid() && ids.add(question.id()), "questions" + where + " shows only valid questions, ids unique");
            }
            if (n % 10 == 0) {
                assertEquals(historyRows, new HistoryFile(history).read(), "history" + where + " reads the same twice");
                assertEquals(questionRows, new QuestionBankFile(questions).load(), "questions" + where + " reads the same twice");
            }
            assertArrayEquals(h, Files.readAllBytes(history), "history" + where + " is never changed by reading it");
            assertArrayEquals(q, Files.readAllBytes(questions), "questions" + where + " is never changed by reading it");
            for (CsvFileStore.Rows<?> rows : List.of(historyRows, questionRows)) {
                outcomes[!rows.ok() ? 2 : rows.skippedRows() > 0 ? 1 : 0]++;
            }
        }
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(Set.of(history, questions), Set.copyOf(files.toList()), "reading never leaves another file behind");
        }
        assertTrue(outcomes[0] > 0 && outcomes[1] > 0 && outcomes[2] > 0,
                "the fuzz reaches clean files, files with skipped rows and refused files: " + List.of(outcomes[0], outcomes[1], outcomes[2]));
    }

    private interface Read<R> {
        CsvFileStore.Rows<R> get();
    }

    private static <R> CsvFileStore.Rows<R> readSafely(Read<R> read, String where) {
        try {
            return read.get();
        } catch (RuntimeException | Error e) {
            fail("reading crashed on " + where + ": " + e, e);
            return null;
        }
    }

    /** What every report must hold, whatever the file: refused means nothing shown; skipped lines are real, distinct rows. */
    private static void check(CsvFileStore.Rows<?> rows, byte[] bytes, boolean strict, String where) {
        if (!rows.ok()) {
            assertFalse(rows.error().isBlank(), where);
            assertTrue(rows.records().isEmpty(), where + ": a refused file shows nothing");
            assertTrue(rows.skippedLines().isEmpty(), where);
            return;
        }
        int lines = lineCount(new String(bytes, StandardCharsets.UTF_8), strict);
        int last = 1;
        for (int line : rows.skippedLines()) {
            assertTrue(line > last && line <= lines, where + ": skipped line " + line + " of " + lines + " in " + rows.skippedLines());
            last = line;
        }
        assertTrue(rows.records().size() + rows.skippedRows() <= lines - 1, where + ": more rows than lines");
    }

    private static int lineCount(String text, boolean strict) {
        int count = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || (strict && c == '\r' && (i + 1 >= text.length() || text.charAt(i + 1) != '\n'))) {
                count++;
            }
        }
        return count;
    }

    // ---- building the files ----

    private Expected<HistoryRecord> history(Random random) {
        return mix(random, String.join(",", HistoryRecord.HEADER), CsvFuzzTest::game, CsvFuzzTest::historyRow,
                (id, kept) -> brokenHistoryRow(random, id), List.of("\r\n", "\n"));
    }

    private Expected<Question> questions(Random random) {
        return mix(random, String.join(",", QuestionBankFile.HEADER), CsvFuzzTest::question, this::questionRow,
                (id, kept) -> brokenQuestionRow(random, id, kept), List.of("\r\n", "\n", "\r"));
    }

    private interface Maker<R> {
        R make(Random random, int id);
    }

    private interface Breaker<R> {
        String make(int id, List<R> kept);
    }

    /** A header, then good and broken rows in random order, each ended by a random line break, sometimes blank lines. */
    private static <R> Expected<R> mix(Random random, String header, Maker<R> maker, Function<R, String> writer,
            Breaker<R> breaker, List<String> breaks) {
        StringBuilder text = new StringBuilder(header);
        List<R> records = new ArrayList<>();
        List<Integer> skipped = new ArrayList<>();
        int line = 1;
        int rows = random.nextInt(15);
        for (int id = 1; id <= rows; id++) {
            String lineBreak = breaks.get(random.nextInt(breaks.size()));
            text.append(lineBreak);
            line++;
            if (random.nextInt(6) == 0) {
                text.append(lineBreak); // a blank line; the same break again, as "\r" then "\n" would be one break
                line++;
            }
            String row;
            if (random.nextInt(3) == 0) {
                row = breaker.make(id, records);
                skipped.add(line);
            } else {
                R record = maker.make(random, id);
                row = writer.apply(record);
                records.add(record);
            }
            text.append(row);
            line += lineCount(row, true) - 1;
        }
        if (random.nextBoolean()) {
            text.append(breaks.get(random.nextInt(breaks.size())));
        }
        return new Expected<>(text.toString(), records, skipped);
    }

    private static byte[] withBom(Random random, String text) {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        if (random.nextBoolean()) {
            return body;
        }
        byte[] bytes = new byte[BOM.length + body.length];
        System.arraycopy(BOM, 0, bytes, 0, BOM.length);
        System.arraycopy(body, 0, bytes, BOM.length, body.length);
        return bytes;
    }

    private static String damageFirstLine(Random random, String text) {
        int end = text.indexOf('\n') < 0 ? text.length() : text.indexOf('\n');
        if (end > 0 && text.charAt(end - 1) == '\r') {
            end--;
        }
        int cr = text.indexOf('\r');
        if (cr >= 0 && cr < end) {
            end = cr;
        }
        String header = text.substring(0, end);
        String damaged = switch (random.nextInt(5)) {
            case 0 -> header.substring(0, header.lastIndexOf(','));
            case 1 -> "x" + header;
            case 2 -> header.toUpperCase();
            case 3 -> "sep=,";
            default -> header.replaceFirst(",", ";");
        };
        return damaged + text.substring(end);
    }

    /** A file of good and broken rows, then hit at random: noise put in, pieces cut out or doubled, raw bytes, BOMs, cut short. */
    private static byte[] damage(Random random, String text) {
        StringBuilder s = new StringBuilder(text);
        int hits = random.nextInt(8);
        for (int i = 0; i < hits; i++) {
            int at = random.nextInt(s.length() + 1);
            switch (random.nextInt(4)) {
                case 0, 1 -> s.insert(at, NOISE.get(random.nextInt(NOISE.size())));
                case 2 -> s.delete(at, Math.min(s.length(), at + 1 + random.nextInt(20)));
                default -> {
                    int end = Math.min(s.length(), at + random.nextInt(40));
                    s.insert(at, s.substring(at, end));
                }
            }
        }
        if (random.nextInt(5) == 0) {
            s.setLength(random.nextInt(s.length() + 1));
        }
        if (random.nextInt(20) == 0) {
            s.setLength(0);
            for (int i = random.nextInt(200); i > 0; i--) {
                s.append(NOISE.get(random.nextInt(NOISE.size())));
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = random.nextInt(3) == 0 ? 1 + random.nextInt(2) : 0; i > 0; i--) {
            bytes.writeBytes(BOM);
        }
        byte[] body = s.toString().getBytes(StandardCharsets.UTF_8);
        if (random.nextInt(10) == 0) {
            if (body.length == 0) {
                body = new byte[] {(byte) 0xC3};
            } else {
                body[random.nextInt(body.length)] = (byte) (0x80 + random.nextInt(0x80));
            }
        }
        if (random.nextInt(25) == 0) {
            body = new byte[random.nextInt(300)];
            random.nextBytes(body);
        }
        bytes.writeBytes(body);
        return bytes.toByteArray();
    }
}
