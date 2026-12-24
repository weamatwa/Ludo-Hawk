package Controller.skybound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Analysis.academy.Nest;
import Analysis.league.Careers;
import Analysis.progress.Logbook;
import Model.BuiltInQuestions;
import Model.Question;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The small files beside the game that keep ranks, answers by topic and missed questions. */
class ProgressStoresTest {

    @TempDir
    Path dir;

    private static final List<Question> BANK = BuiltInQuestions.all();

    @Test
    @DisplayName("ranks, answers by topic and missed questions come back after the game was closed")
    void comeBack() throws IOException {
        Careers careers = new Careers();
        careers.earn("נועה", 250);
        new CareerStore(dir.resolve("leagues")).save(careers);
        Logbook logbook = new Logbook();
        logbook.answered("נועה", BANK.get(0), true);
        logbook.answered("נועה", BANK.get(1), false);
        new LogbookStore(dir.resolve("progress")).save(logbook);
        Nest nest = new Nest();
        nest.answered(BANK.get(2), false);
        new NestStore(dir.resolve("nest")).save(nest);

        assertEquals(250, new CareerStore(dir.resolve("leagues")).load().experience("נועה"));
        assertEquals(new Logbook.Score(1, 2), new LogbookStore(dir.resolve("progress")).load().total("נועה"));
        assertEquals(List.of(BANK.get(2)), new NestStore(dir.resolve("nest")).load().waiting(BANK));
        try (var files = Files.list(dir)) {
            assertEquals(3, files.count(), "a file of a half-done save was left behind");
        }
    }

    @Test
    @DisplayName("a missing or unreadable file starts empty and never stops the game")
    void missingOrDamaged() throws IOException {
        Path file = dir.resolve("file");
        for (int round = 0; round < 2; round++) {
            assertEquals(0, new CareerStore(file).load().experience("Noa"));
            assertEquals(0, new LogbookStore(file).load().total("Noa").total());
            assertTrue(new NestStore(file).load().isEmpty());
            Files.write(file, new byte[]{(byte) 0xff, 0, (byte) 0xfe, '\n', 'x', '|', '|'}); // no text at all
        }
    }

    @Test
    @DisplayName("a save to a folder that is not there does not stop the game, and what is in memory stays")
    void cannotSave() {
        Path nowhere = dir.resolve("gone").resolve("file");
        Careers careers = new Careers();
        careers.earn("Noa", 40);
        new CareerStore(nowhere).save(careers);
        new LogbookStore(nowhere).save(new Logbook());
        new NestStore(nowhere).save(new Nest());
        assertEquals(40, careers.experience("Noa"));
        assertFalse(Files.exists(nowhere));
    }
}
