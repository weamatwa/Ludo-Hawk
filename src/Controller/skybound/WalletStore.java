package Controller.skybound;

import Analysis.store.Wallet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Keeps everyone's coins and items between runs, in {@link #FILE} next to the history. The file before the last change
 * stays as a backup, and a damaged file is copied before anything replaces it.
 */
final class WalletStore {

    static final String FILE = "skybound_coins.txt";

    private final Path file;
    private final Path backup;
    /** The file was there but couldn't be opened when the game started: whatever it holds isn't in the wallet. */
    private boolean missed;
    /** The last save failed: the wallet in memory knows more than the file. */
    private boolean behind;

    WalletStore(Path file) {
        this.file = file;
        String name = file.getFileName().toString();
        this.backup = file.resolveSibling(name.replaceFirst("\\.[^.]*$", "") + ".bak");
    }

    /** The saved coins; the backup's when the file is missing, empty or unreadable, or an empty wallet. */
    Wallet load() {
        missed = false;
        Wallet w = null;
        try {
            w = patiently(() -> read(file));
        } catch (IOException | RuntimeException e) {
            missed = true;
        }
        if (w == null) {
            try {
                w = read(backup);
            } catch (IOException | RuntimeException e) {
                // no backup either; save() keeps a copy before it replaces anything
            }
        }
        if (w != null && w.damaged() > 0) {
            try {
                w.fillFrom(read(backup));
            } catch (IOException | RuntimeException e) {
                // then the rest has to do
            }
        }
        return w == null ? new Wallet() : w;
    }

    /**
     * Writes a new file first and then swaps it in, so a crash can't leave half a file.
     *
     * @return false when it couldn't be saved: the old file is still there, and the player should be told
     */
    boolean save(Wallet wallet) {
        try {
            keepOld();
            write(file, bytes(wallet));
            missed = false;
            behind = false;
            return true;
        } catch (IOException | RuntimeException e) {
            behind = true;
            return false;
        }
    }

    /** Whether the file was there but couldn't be read by the last {@link #load}. */
    boolean missed() {
        return missed;
    }

    /** Whether the last {@link #save} failed: what is in memory must not be replaced by the file. */
    boolean isBehind() {
        return behind;
    }

    private interface Work<T> {
        T run() throws IOException;
    }

    /** Another program, like a cloud drive or a virus scanner, may hold a file for a moment: tries for 1/4 second. */
    private static <T> T patiently(Work<T> work) throws IOException {
        for (int i = 0; ; i++) {
            try {
                return work.run();
            } catch (IOException e) {
                if (i == 5) {
                    throw e;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    /** Makes the present file the backup if it is in order, or else puts a copy of it aside. */
    private void keepOld() throws IOException {
        if (!Files.exists(file) || Files.size(file) == 0) {
            return;
        }
        Wallet old = patiently(() -> read(file));
        if (missed || old == null || old.damaged() > 0) {
            putAside(file);
        }
        if (old != null && old.damaged() == 0) {
            if (Files.exists(backup) && Files.size(backup) > 0 && read(backup) == null) {
                putAside(backup);
            }
            write(backup, Files.readAllBytes(file));
        }
    }

    /** Copies a file under a name that is still free: "skybound_coins.txt.damaged1". */
    private static void putAside(Path from) throws IOException {
        int n = 1;
        while (Files.exists(aside(from, n))) {
            n++;
        }
        Files.copy(from, aside(from, n));
    }

    private static Path aside(Path from, int n) {
        return from.resolveSibling(from.getFileName() + ".damaged" + n);
    }

    /** The wallet in this file, or null when there is no file or nothing in it can be understood. */
    private static Wallet read(Path from) throws IOException {
        if (!Files.exists(from)) {
            return null;
        }
        // not readAllLines: one damaged letter would make it refuse the whole file
        String text = new String(Files.readAllBytes(from), StandardCharsets.UTF_8);
        Wallet w = Wallet.fromLines(text.lines().toList());
        return text.isBlank() || w.names().isEmpty() && w.damaged() > 0 ? null : w;
    }

    private static byte[] bytes(Wallet wallet) {
        return (String.join("\n", wallet.toLines()) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static void write(Path to, byte[] bytes) throws IOException {
        Path next = to.resolveSibling(to.getFileName() + ".new");
        Files.write(next, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        patiently(() -> Files.move(next, to, StandardCopyOption.REPLACE_EXISTING));
    }
}
