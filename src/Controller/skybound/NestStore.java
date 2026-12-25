package Controller.skybound;

import Analysis.academy.Nest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Keeps the missed questions between runs, in a small text file next to the history. */
final class NestStore {

    private final Path file;

    NestStore(Path file) {
        this.file = file;
    }

    Nest load() {
        try {
            return Files.isRegularFile(file) ? Nest.fromLines(Files.readAllLines(file, StandardCharsets.UTF_8))
                    : new Nest();
        } catch (IOException | RuntimeException e) {
            return new Nest(); // practice is an extra: a damaged file never stops the game
        }
    }

    /** Writes a new file first and then swaps it in, so a crash can't leave half a file. */
    void save(Nest nest) {
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try {
            Files.write(next, nest.toLines(), StandardCharsets.UTF_8);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // the questions stay in memory until the game closes
        }
    }
}
