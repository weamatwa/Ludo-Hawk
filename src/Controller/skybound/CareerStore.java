package Controller.skybound;

import Analysis.league.Careers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Keeps everyone's experience between runs, in a small text file next to the history. */
final class CareerStore {

    private final Path file;

    CareerStore(Path file) {
        this.file = file;
    }

    Careers load() {
        try {
            return Files.isRegularFile(file) ? Careers.fromLines(Files.readAllLines(file, StandardCharsets.UTF_8))
                    : new Careers();
        } catch (IOException | RuntimeException e) {
            return new Careers(); // ranks are an extra: a damaged file never stops the game
        }
    }

    /** Writes a new file first and then swaps it in, so a crash can't leave half a file. */
    void save(Careers careers) {
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try {
            Files.write(next, careers.toLines(), StandardCharsets.UTF_8);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // the ranks stay in memory until the game closes
        }
    }
}
