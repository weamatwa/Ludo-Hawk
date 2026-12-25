package Controller.skybound;

import Analysis.progress.Logbook;

import java.io.IOException;
import java.nio.file.Path;

/** Keeps everyone's answers by topic and trophies between runs, in a small text file next to the history. */
final class LogbookStore {

    private final KeptFile file;

    LogbookStore(Path file) {
        this.file = new KeptFile(file);
    }

    Logbook load() {
        try {
            return Logbook.fromLines(file.read());
        } catch (RuntimeException e) {
            return new Logbook(); // progress is an extra: a damaged file never stops the game
        }
    }

    /** The file before the last save stays as a backup. */
    void save(Logbook logbook) {
        try {
            file.write(logbook.toLines());
        } catch (IOException ignored) {
            // the progress stays in memory until the game closes
        }
    }
}
