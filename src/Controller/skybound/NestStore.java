package Controller.skybound;

import Analysis.academy.Nest;

import java.io.IOException;
import java.nio.file.Path;

/** Keeps the missed questions between runs, in a small text file next to the history. */
final class NestStore {

    private final KeptFile file;

    NestStore(Path file) {
        this.file = new KeptFile(file);
    }

    Nest load() {
        try {
            return Nest.fromLines(file.read());
        } catch (RuntimeException e) {
            return new Nest(); // practice is an extra: a damaged file never stops the game
        }
    }

    /** The file before the last save stays as a backup. */
    void save(Nest nest) {
        try {
            file.write(nest.toLines());
        } catch (IOException ignored) {
            // the questions stay in memory until the game closes
        }
    }
}
