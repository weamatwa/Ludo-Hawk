package Controller.skybound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * A small text file of the game that must not get lost: the file before the last change stays as a backup, and a file
 * that can't be read is copied aside before anything replaces it. {@link WalletStore} does the same for coins, where
 * single damaged lines matter too.
 */
final class KeptFile {

    private final Path file;
    private final Path backup;
    /** The file was there but couldn't be read by the last {@link #read}: what it holds isn't in memory. */
    private boolean missed;

    KeptFile(Path file) {
        this.file = file;
        this.backup = file.resolveSibling(file.getFileName().toString().replaceFirst("\\.[^.]*$", "") + ".bak");
    }

    /** The lines of the file; those of the backup when it is missing, empty or unreadable; or none. */
    List<String> read() {
        missed = false;
        List<String> lines = List.of();
        try {
            lines = HeldFile.patiently(() -> lines(file));
        } catch (IOException e) {
            missed = true;
        }
        if (lines.isEmpty()) {
            try {
                lines = lines(backup);
            } catch (IOException e) {
                // no usable backup either; write() keeps a copy of what is there
            }
        }
        return lines;
    }

    /** Writes a new file first and then swaps it in, so a crash can't leave half a file. */
    void write(List<String> lines) throws IOException {
        keepOld();
        swapIn(file, String.join("\n", lines) + "\n");
        missed = false;
    }

    /** Makes the present file the backup if it can be read, and puts a copy aside if it couldn't be. */
    private void keepOld() throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) == 0) {
            return;
        }
        List<String> old = null;
        try {
            old = HeldFile.patiently(() -> lines(file));
        } catch (IOException e) {
            missed = true;
        }
        if (missed) {
            putAside();
        }
        if (old != null && !old.isEmpty()) {
            swapIn(backup, String.join("\n", old) + "\n");
        }
    }

    /** Copies the file under a name that is still free, like "skybound_leagues.txt.damaged1". */
    private void putAside() throws IOException {
        int n = 1;
        while (Files.exists(aside(n))) {
            n++;
        }
        Files.copy(file, aside(n));
    }

    private Path aside(int n) {
        return file.resolveSibling(file.getFileName() + ".damaged" + n);
    }

    /** Refuses a file with letters that aren't UTF-8. */
    private static List<String> lines(Path from) throws IOException {
        if (!Files.isRegularFile(from)) {
            return List.of();
        }
        List<String> lines = Files.readAllLines(from, StandardCharsets.UTF_8);
        return lines.stream().allMatch(String::isBlank) ? List.of() : lines;
    }

    private static void swapIn(Path to, String text) throws IOException {
        Path next = to.resolveSibling(to.getFileName() + ".new");
        Files.writeString(next, text, StandardCharsets.UTF_8);
        Files.move(next, to, StandardCopyOption.REPLACE_EXISTING);
    }
}
