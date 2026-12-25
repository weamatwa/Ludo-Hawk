package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import Analysis.academy.Nest;
import Analysis.league.Careers;
import Analysis.progress.Logbook;
import Model.BuiltInQuestions;
import Model.Question;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The ranks, progress and missed questions of the players survive a damaged file. */
class KeptFileTest {

    /** Not UTF-8, so the file can't be read as text. */
    private static final byte[] DAMAGED = {'a', (byte) 0xC3, (byte) 0x28, '\n'};

    @TempDir
    Path dir;
    private Path file;
    private Path backup;

    @BeforeEach
    void setUp() {
        file = dir.resolve("skybound_leagues.txt");
        backup = dir.resolve("skybound_leagues.bak");
    }

    private void saveTwice() throws IOException {
        KeptFile kept = new KeptFile(file);
        kept.write(List.of("first"));
        kept.write(List.of("second", "נועה"));
    }

    @Test
    @DisplayName("what is saved comes back, and the file before it is the backup")
    void backup() throws IOException {
        assertEquals(List.of(), new KeptFile(file).read());
        saveTwice();
        assertEquals(List.of("second", "נועה"), new KeptFile(file).read());
        assertEquals(List.of("first"), Files.readAllLines(backup));
    }

    @Test
    @DisplayName("a missing, empty or unreadable file: the backup is used")
    void fromBackup() throws IOException {
        saveTwice();
        Files.write(file, DAMAGED);
        assertEquals(List.of("first"), new KeptFile(file).read());
        Files.write(file, new byte[0]);
        assertEquals(List.of("first"), new KeptFile(file).read());
        Files.delete(file);
        assertEquals(List.of("first"), new KeptFile(file).read());
    }

    @Test
    @DisplayName("a file another program holds for a moment is waited for, so nothing older is used")
    void heldFile() throws Exception {
        saveTwice();
        try (var channel = java.nio.channels.FileChannel.open(file, java.nio.file.StandardOpenOption.READ,
                java.nio.file.StandardOpenOption.WRITE)) {
            var lock = channel.lock();
            Thread later = new Thread(() -> {
                try {
                    Thread.sleep(100);
                    lock.release();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            later.start();
            List<String> lines = new KeptFile(file).read();
            later.join();
            assertEquals(List.of("second", "נועה"), lines);
        }
    }

    @Test
    @DisplayName("an unreadable file is copied aside before it is replaced, and never becomes the backup")
    void copiedAside() throws IOException {
        saveTwice();
        Files.write(file, DAMAGED);
        KeptFile kept = new KeptFile(file);
        kept.read();
        kept.write(List.of("third"));
        assertArrayEquals(DAMAGED, Files.readAllBytes(dir.resolve("skybound_leagues.txt.damaged1")));
        assertEquals(List.of("first"), Files.readAllLines(backup));
        assertEquals(List.of("third"), kept.read());
        kept.write(List.of("fourth"));
        assertFalse(Files.exists(dir.resolve("skybound_leagues.txt.damaged2")), "only once");
        assertEquals(List.of("third"), Files.readAllLines(backup));
    }

    @Test
    @DisplayName("ranks come back from the backup when their file is damaged")
    void ranks() throws IOException {
        Careers careers = new Careers();
        CareerStore store = new CareerStore(file);
        careers.earn("Noa", 250);
        store.save(careers);
        careers.earn("Noa", 40);
        store.save(careers);
        assertEquals(290, new CareerStore(file).load().experience("Noa"));
        Files.write(file, DAMAGED);
        assertEquals(250, new CareerStore(file).load().experience("Noa"));
    }

    @Test
    @DisplayName("answers by topic come back from the backup when their file is damaged")
    void progress() throws IOException {
        Logbook logbook = new Logbook();
        LogbookStore store = new LogbookStore(file);
        logbook.answered("Noa", BuiltInQuestions.all().get(0), true);
        store.save(logbook);
        logbook.answered("Noa", BuiltInQuestions.all().get(1), false);
        store.save(logbook);
        assertEquals(new Logbook.Score(1, 2), new LogbookStore(file).load().total("Noa"));
        Files.write(file, DAMAGED);
        assertEquals(new Logbook.Score(1, 1), new LogbookStore(file).load().total("Noa"));
    }

    @Test
    @DisplayName("missed questions come back from the backup when their file is damaged")
    void missedQuestions() throws IOException {
        List<Question> bank = BuiltInQuestions.all();
        Nest nest = new Nest();
        NestStore store = new NestStore(file);
        nest.answered(bank.get(0), false);
        store.save(nest);
        nest.answered(bank.get(1), false);
        store.save(nest);
        assertEquals(2, new NestStore(file).load().waiting(bank).size());
        Files.write(file, DAMAGED);
        assertEquals(List.of(bank.get(0)), new NestStore(file).load().waiting(bank));
    }
}
