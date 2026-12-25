package Controller.skybound;

import Analysis.league.Careers;

import java.io.IOException;
import java.nio.file.Path;

/** Keeps everyone's experience between runs, in a small text file next to the history. */
final class CareerStore {

    private final KeptFile file;

    CareerStore(Path file) {
        this.file = new KeptFile(file);
    }

    Careers load() {
        try {
            return Careers.fromLines(file.read());
        } catch (RuntimeException e) {
            return new Careers(); // ranks are an extra: a damaged file never stops the game
        }
    }

    /** The file before the last save stays as a backup. */
    void save(Careers careers) {
        try {
            file.write(careers.toLines());
        } catch (IOException ignored) {
            // the ranks stay in memory until the game closes
        }
    }
}
