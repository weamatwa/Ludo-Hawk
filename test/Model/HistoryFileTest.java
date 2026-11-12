package Model;

import static Model.TestKit.check;
import static Model.TestKit.section;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** FR-40 and DATA-01 to DATA-03: the history CSV. Everything here runs in a temporary folder. */
public final class HistoryFileTest {

    /** The course template, byte for byte: CRLF after the header, a space before the comma, no newline at the end. */
    public static final String TEMPLATE = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,"
            + "3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)\r\n"
            + "1,hard,19/10/2026;12:01:00 ,Mor,Noy,Safa,Muhammed,01:05:04";

    private static final String HEADER_LINE = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,"
            + "2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)";
    private static final ZoneId UTC = ZoneOffset.UTC;

    private static Path dir;

    private HistoryFileTest() {
    }

    public static void run() {
        try {
            dir = Files.createTempDirectory("ludo-history-test");
            section("writing the history (FR-40, DATA-01, DATA-02)");
            firstGameCreatesTheFile();
            gamesAreAddedNotOverwritten();
            twoAndThreePlayerGames();
            namesWithCommasAndQuotes();
            hebrewNamesStayUtf8();
            longGamesAndTimes();
            idsSkipGapsAndBrokenRows();
            emptyFileGetsTheHeader();
            backupKeepsThePreviousFile();

            section("the course template");
            readsTheTemplateRow();
            appendsAfterTheTemplateRow();

            section("reading and bad files (DATA-03, NFR-04)");
            missingFileIsJustEmpty();
            brokenRowsAreSkipped();
            wrongHeaderIsNeverTouched();
            extraColumnsAreAllowed();
            readAndWriteErrorsDontCrash();
            unfinishedGamesAreNotSaved();
            roundTripKeepsEveryField();
        } catch (IOException e) {
            check(false, "temporary folder: " + e.getMessage());
        } finally {
            deleteAll(dir);
        }
    }

    private static void firstGameCreatesTheFile() throws IOException {
        Path file = dir.resolve("first.csv");
        HistoryRecord r = save(file, result(Instant.parse("2026-11-12T18:30:05Z"), 754, "Mor", "Noy", "Safa", "Muhammed"));
        String text = Files.readString(file, StandardCharsets.UTF_8);
        check(r.gameId() == 1, "the first game is game 1");
        check(text.startsWith(HEADER_LINE + "\r\n"), "the file starts with the template header, as is");
        check(text.equals(HEADER_LINE + "\r\n" + "1,easy,12/11/2026;18:30:05,Mor,Noy,Safa,Muhammed,00:12:34\r\n"),
                "the row is id, level, DD/MM/YYYY;HH:MM:SS, four names, HH:MM:SS");
        byte[] bytes = Files.readAllBytes(file);
        check(bytes.length > 2 && !(bytes[0] == (byte) 0xEF && bytes[1] == (byte) 0xBB), "UTF-8 without a BOM, like the template");
    }

    private static void gamesAreAddedNotOverwritten() throws IOException {
        Path file = dir.resolve("many.csv");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 60, "A", "B"));
        String before = Files.readString(file, StandardCharsets.UTF_8);
        HistoryRecord second = save(file, result(Instant.parse("2026-11-12T11:00:00Z"), 120, "C", "D", "E"));
        HistoryRecord third = save(file, result(Instant.parse("2026-11-12T12:00:00Z"), 180, "F", "G"));
        String after = Files.readString(file, StandardCharsets.UTF_8);
        check(second.gameId() == 2 && third.gameId() == 3, "each new game gets the next id");
        check(after.startsWith(before), "earlier rows stay exactly as they were");
        check(new HistoryFile(file, UTC).load().records().size() == 3, "all three games are read back");
    }

    private static void twoAndThreePlayerGames() throws IOException {
        Path file = dir.resolve("small.csv");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 61, "Noy", "Mor"));
        save(file, result(Instant.parse("2026-11-12T10:05:00Z"), 62, "Noy", "Mor", "Safa"));
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        check(lines.get(1).equals("1,easy,12/11/2026;10:00:00,Noy,Mor,,,00:01:01"), "2 players: 3rd and 4th place are empty");
        check(lines.get(2).equals("2,easy,12/11/2026;10:05:00,Noy,Mor,Safa,,00:01:02"), "3 players: 4th place is empty");
        List<HistoryRecord> read = new HistoryFile(file, UTC).load().records();
        check(read.get(0).playerCount() == 2 && read.get(1).playerCount() == 3, "and they read back with the right number of players");
    }

    private static void namesWithCommasAndQuotes() throws IOException {
        Path file = dir.resolve("names.csv");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 30, "Smith, Jr", "The \"Hawk\"", "a,\"b\""));
        String row = Files.readAllLines(file, StandardCharsets.UTF_8).get(1);
        check(row.contains(",\"Smith, Jr\",\"The \"\"Hawk\"\"\",\"a,\"\"b\"\"\","), "commas and quotes are wrapped in quotes (DATA-01)");
        HistoryRecord back = new HistoryFile(file, UTC).load().records().get(0);
        check(back.names().equals(List.of("Smith, Jr", "The \"Hawk\"", "a,\"b\"", "")), "and read back exactly");
    }

    private static void hebrewNamesStayUtf8() throws IOException {
        Path file = dir.resolve("hebrew.csv");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 30, "ויאם", "סאמר"));
        HistoryRecord back = new HistoryFile(file, UTC).load().records().get(0);
        check(back.names().get(0).equals("ויאם") && back.names().get(1).equals("סאמר"), "Hebrew names survive the round trip");
    }

    private static void longGamesAndTimes() throws IOException {
        Path file = dir.resolve("long.csv");
        save(file, result(Instant.parse("2026-02-01T00:00:00Z"), 90_061, "A", "B"));
        String row = Files.readAllLines(file, StandardCharsets.UTF_8).get(1);
        check(row.endsWith(",25:01:01"), "a game over 24 hours keeps counting hours");
        check(row.contains("01/02/2026;00:00:00"), "day and month have two digits");
        Path zoned = dir.resolve("zone.csv");
        saveIn(new HistoryFile(zoned, ZoneId.of("Asia/Jerusalem")), result(Instant.parse("2026-11-12T10:00:00Z"), 5, "A", "B"));
        check(Files.readAllLines(zoned, StandardCharsets.UTF_8).get(1).contains("12/11/2026;12:00:00"),
                "the time is written in the computer's local time");
    }

    private static void idsSkipGapsAndBrokenRows() throws IOException {
        Path file = dir.resolve("gaps.csv");
        Files.writeString(file, HEADER_LINE + "\r\n"
                + "3,easy,01/11/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "9,not-a-level,01/11/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "5,easy,01/11/2026;10:00:00,A,B,,,00:01:00\r\n", StandardCharsets.UTF_8);
        HistoryRecord r = save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 5, "C", "D"));
        check(r.gameId() == 10, "the new id is above every id in the file, broken rows too, so none repeats");
    }

    private static void emptyFileGetsTheHeader() throws IOException {
        Path file = dir.resolve("empty.csv");
        Files.writeString(file, "", StandardCharsets.UTF_8);
        check(new HistoryFile(file, UTC).load().ok() && new HistoryFile(file, UTC).load().records().isEmpty(), "an empty file reads as no games");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 5, "A", "B"));
        check(Files.readAllLines(file, StandardCharsets.UTF_8).get(0).equals(HEADER_LINE), "saving into an empty file writes the header first");
    }

    private static void backupKeepsThePreviousFile() throws IOException {
        Path file = dir.resolve("backup.csv");
        save(file, result(Instant.parse("2026-11-12T10:00:00Z"), 5, "A", "B"));
        String first = Files.readString(file, StandardCharsets.UTF_8);
        save(file, result(Instant.parse("2026-11-12T11:00:00Z"), 5, "C", "D"));
        Path bak = dir.resolve("backup.csv.bak");
        check(Files.exists(bak) && Files.readString(bak, StandardCharsets.UTF_8).equals(first), "the file before the last save is kept as .bak");
        try (Stream<Path> files = Files.list(dir)) {
            check(files.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")), "no temporary files are left behind");
        }
    }

    private static void readsTheTemplateRow() throws IOException {
        Path file = dir.resolve("template.csv");
        Files.writeString(file, TEMPLATE, StandardCharsets.UTF_8);
        HistoryFile.Loaded loaded = new HistoryFile(file, UTC).load();
        check(loaded.ok() && loaded.skippedRows() == 0 && loaded.records().size() == 1, "the course template file is read without errors");
        HistoryRecord r = loaded.records().get(0);
        check(r.gameId() == 1 && r.difficulty() == Difficulty.HARD, "game 1, hard");
        check(r.timestamp().equals(LocalDateTime.of(2026, 10, 19, 12, 1, 0)), "the time with the space after it is read as 19/10/2026 12:01:00");
        check(r.names().equals(List.of("Mor", "Noy", "Safa", "Muhammed")) && r.duration().equals(Duration.ofSeconds(3904)),
                "four names and 01:05:04");
    }

    private static void appendsAfterTheTemplateRow() throws IOException {
        Path file = dir.resolve("template2.csv");
        Files.writeString(file, TEMPLATE, StandardCharsets.UTF_8);
        HistoryRecord r = save(file, result(Instant.parse("2026-11-12T09:15:00Z"), 42, "Weam", "Fawzi"));
        String text = Files.readString(file, StandardCharsets.UTF_8);
        check(r.gameId() == 2, "the next game after the template's is game 2");
        check(text.equals(TEMPLATE + "\r\n" + "2,easy,12/11/2026;09:15:00,Weam,Fawzi,,,00:00:42\r\n"),
                "the template row is kept as is and the new row goes on its own line");
        check(new HistoryFile(file, UTC).load().records().size() == 2, "both games read back");
    }

    private static void missingFileIsJustEmpty() {
        HistoryFile.Loaded loaded = new HistoryFile(dir.resolve("nothing-here.csv"), UTC).load();
        check(loaded.ok() && loaded.records().isEmpty(), "a missing file means no games yet, not an error");
        check(!Files.exists(dir.resolve("nothing-here.csv")), "reading doesn't create the file");
    }

    private static void brokenRowsAreSkipped() throws IOException {
        Path file = dir.resolve("broken.csv");
        String text = HEADER_LINE + "\r\n"
                + "1,easy,01/11/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "x,easy,01/11/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "2,medium-ish,01/11/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "3,easy,31/02/2026;10:00:00,A,B,,,00:01:00\r\n"
                + "4,easy,01/11/2026;10:00:00,A,,C,,00:01:00\r\n"
                + "5,easy,01/11/2026;10:00:00,A,,,,00:01:00\r\n"
                + "6,easy,01/11/2026;10:00:00,A,B\r\n"
                + "7,easy,01/11/2026;10:00:00,A,B,,,1:99:00\r\n"
                + "8,easy,01/11/2026;10:00:00,\"A,B,,,00:01:00\r\n"
                + "\r\n"
                + "9,medium,02/11/2026;11:00:00,A,B,C,D,00:02:00\r\n";
        Files.writeString(file, text, StandardCharsets.UTF_8);
        HistoryFile.Loaded loaded = new HistoryFile(file, UTC).load();
        check(loaded.ok(), "a file with some broken rows still opens");
        check(loaded.records().size() == 2 && loaded.records().get(1).gameId() == 9, "the good rows are read");
        check(loaded.skippedRows() == 8, "bad id, level, date, place gap, too few names, too few fields, bad time and an open quote are all skipped");
        check(Files.readString(file, StandardCharsets.UTF_8).equals(text), "reading leaves the file unchanged");
    }

    private static void wrongHeaderIsNeverTouched() throws IOException {
        Path file = dir.resolve("other.csv");
        String text = "id,level,when\r\n1,easy,yesterday\r\n";
        Files.writeString(file, text, StandardCharsets.UTF_8);
        HistoryFile h = new HistoryFile(file, UTC);
        HistoryFile.Loaded loaded = h.load();
        check(!loaded.ok() && loaded.records().isEmpty(), "a file with another header is reported, not read");
        boolean refused = false;
        try {
            h.save(result(Instant.parse("2026-11-12T10:00:00Z"), 5, "A", "B"));
        } catch (HistoryException e) {
            refused = e.getMessage().contains("header");
        }
        check(refused, "saving into it is refused with a message about the header");
        check(Files.readString(file, StandardCharsets.UTF_8).equals(text), "and the file isn't changed (DATA-03)");
    }

    private static void extraColumnsAreAllowed() throws IOException {
        Path file = dir.resolve("extra.csv");
        Files.writeString(file, HEADER_LINE + ",notes\r\n1,easy,01/11/2026;10:00:00,A,B,,,00:01:00,fun\r\n", StandardCharsets.UTF_8);
        HistoryFile.Loaded loaded = new HistoryFile(file, UTC).load();
        check(loaded.ok() && loaded.records().size() == 1, "extra columns after the template's are allowed (CON-06)");
    }

    private static void readAndWriteErrorsDontCrash() throws IOException {
        Path folder = dir.resolve("a-folder.csv");
        Files.createDirectories(folder);
        HistoryFile h = new HistoryFile(folder, UTC);
        check(!h.load().ok(), "a path that can't be read gives an error, not a crash");
        boolean failed = false;
        try {
            h.save(result(Instant.parse("2026-11-12T10:00:00Z"), 5, "A", "B"));
        } catch (HistoryException e) {
            failed = !e.getMessage().isBlank();
        }
        check(failed, "a save that can't be written gives an error message, not a crash");
    }

    private static void unfinishedGamesAreNotSaved() {
        Game g = new Game(Difficulty.EASY, List.of(new Player("A", PlayerColor.RED), new Player("B", PlayerColor.BLUE)));
        g.start();
        g.stop();
        check(g.getResult() == null, "a game that was left has no result to save");
        boolean refused = false;
        try {
            new HistoryFile(dir.resolve("never.csv"), UTC).save(null);
        } catch (IllegalArgumentException | HistoryException e) {
            refused = true;
        }
        check(refused && !Files.exists(dir.resolve("never.csv")), "saving nothing is refused and no file is created");
    }

    private static void roundTripKeepsEveryField() throws IOException {
        Path file = dir.resolve("round.csv");
        GameResult result = result(Instant.parse("2026-11-12T22:59:59Z"), 3599, "Mor", "Safa", "Noy", "Muhammed");
        HistoryRecord written = save(file, result);
        HistoryRecord read = new HistoryFile(file, UTC).load().records().get(0);
        check(written.equals(read), "what is read back is exactly what was written");
        check(read.duration().equals(Duration.ofSeconds(3599)) && read.timestamp().equals(LocalDateTime.of(2026, 11, 12, 22, 59, 59)),
                "time and game length survive the trip");
    }

    private static HistoryRecord save(Path file, GameResult result) {
        return saveIn(new HistoryFile(file, UTC), result);
    }

    private static HistoryRecord saveIn(HistoryFile file, GameResult result) {
        try {
            return file.save(result);
        } catch (HistoryException e) {
            throw new IllegalStateException("save failed: " + e.getMessage(), e);
        }
    }

    private static GameResult result(Instant end, long seconds, String... names) {
        List<Player> standings = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            Player p = new Player(names[i], PlayerColor.values()[i]);
            p.setPlace(i + 1);
            standings.add(p);
        }
        return new GameResult(Difficulty.EASY, end, Duration.ofSeconds(seconds), standings);
    }

    private static void deleteAll(Path root) {
        if (root == null) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // temp folder, the OS will clean it
                }
            });
        } catch (IOException ignored) {
            // temp folder, the OS will clean it
        }
    }
}
