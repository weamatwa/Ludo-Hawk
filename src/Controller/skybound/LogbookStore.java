package Controller.skybound;

import Analysis.progress.Logbook;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Keeps everyone's answers by topic and trophies between runs, in a small text file next to the history. */
final class LogbookStore {

    private final Path file;

    LogbookStore(Path file) {
        this.file = file;
    }

    Logbook load() {
        try {
            return Files.isRegularFile(file) ? Logbook.fromLines(Files.readAllLines(file, StandardCharsets.UTF_8))
                    : new Logbook();
        } catch (IOException | RuntimeException e) {
            return new Logbook(); // progress is an extra: a damaged file never stops the game
        }
    }

    /** Writes a new file first and then swaps it in, so a crash can't leave half a file. */
    void save(Logbook logbook) {
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try {
            Files.write(next, logbook.toLines(), StandardCharsets.UTF_8);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // the progress stays in memory until the game closes
        }
    }
}
