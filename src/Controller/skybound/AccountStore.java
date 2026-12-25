package Controller.skybound;

import Analysis.account.Accounts;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Keeps the accounts between runs, in {@link #FILE} next to the history, as carefully as {@link WalletStore} keeps the
 * coins: the file before the last change stays as a backup, and a damaged file is copied before anything replaces it.
 * Who is signed in is in a small file of its own, {@link #LAST}, so remembering somebody never touches the accounts.
 */
final class AccountStore {

    static final String FILE = "skybound_accounts.txt";
    static final String LAST = "skybound_accounts_last.txt";

    private final Path file;
    private final Path backup;
    private final Path last;
    /** The accounts of the last load or save: only one of them can be remembered. */
    private Accounts known = new Accounts();
    /** The file was there but couldn't be opened when the game started. */
    private boolean missed;

    AccountStore(Path folder) {
        file = folder.resolve(FILE);
        backup = folder.resolve("skybound_accounts.bak");
        last = folder.resolve(LAST);
    }

    /** The saved accounts; the backup's when the file is missing, empty or unreadable, or none. */
    synchronized Accounts load() {
        missed = false;
        Accounts a = null;
        try {
            a = HeldFile.patiently(() -> read(file));
        } catch (IOException | RuntimeException e) {
            missed = true;
        }
        if (a == null) {
            try {
                a = read(backup);
            } catch (IOException | RuntimeException e) {
                // no backup either; save() keeps a copy before it replaces anything
            }
        }
        if (a != null && a.damaged() > 0) { // or anybody could sign up with a damaged name
            fillFromBackup(a);
        }
        known = a == null ? new Accounts() : a;
        return known;
    }

    private void fillFromBackup(Accounts a) {
        try {
            Accounts older = read(backup);
            if (older != null) {
                a.fillFrom(older);
            }
        } catch (IOException | RuntimeException e) {
            // no backup to help
        }
    }

    /** Brings in what another window of the game has saved since. */
    synchronized void refresh(Accounts accounts) {
        try {
            Accounts now = HeldFile.patiently(() -> read(file));
            if (now != null) {
                accounts.take(now);
            }
        } catch (IOException | RuntimeException e) {
            // the accounts of this window go on
        }
    }

    /**
     * Writes a new file first and then swaps it in, so a crash can't leave half a file.
     *
     * @return false when it couldn't be saved: the old file is still there, and the player should be told
     */
    synchronized boolean save(Accounts accounts) {
        known = accounts;
        try {
            keepOld();
            write(file, String.join("\n", accounts.toLines()) + "\n");
            missed = false;
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** The player to sign in when the game starts, as written, or null. Only somebody who still has an account. */
    synchronized String remembered() {
        try {
            return Files.exists(last) ? known.written(text(last)) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Remembers this player for the next start; null forgets. A name without an account, like the admin's, isn't
     * remembered: then nobody is.
     *
     * @return false when it couldn't be done
     */
    synchronized boolean remember(String name) {
        try {
            String written = name == null ? null : known.written(name);
            if (written == null) {
                Files.deleteIfExists(last);
                return name == null;
            }
            write(last, written + "\n");
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Makes the present file the backup if it is in order, or else puts a copy of it aside. */
    private void keepOld() throws IOException {
        if (!Files.exists(file) || Files.size(file) == 0) {
            return;
        }
        Accounts old = HeldFile.patiently(() -> read(file));
        if (missed || old == null || old.damaged() > 0) {
            putAside(file);
        }
        if (old != null && old.damaged() == 0) {
            if (Files.exists(backup) && Files.size(backup) > 0 && read(backup) == null) {
                putAside(backup);
            }
            write(backup, text(file));
        }
    }

    /** Copies a file under a name that is still free: "skybound_accounts.txt.damaged1". */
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

    /** The accounts in this file, or null when there is no file or nothing in it can be understood. */
    private static Accounts read(Path from) throws IOException {
        if (!Files.exists(from)) {
            return null;
        }
        String text = text(from);
        Accounts a = Accounts.fromLines(text.lines().toList());
        return text.isBlank() || a.names().isEmpty() && a.damaged() > 0 ? null : a;
    }

    /** Not readString: one damaged letter would make it refuse the whole file. */
    private static String text(Path from) throws IOException {
        return new String(Files.readAllBytes(from), StandardCharsets.UTF_8);
    }

    private static void write(Path to, String text) throws IOException {
        Path next = to.resolveSibling(to.getFileName() + ".new");
        Files.write(next, text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        Files.move(next, to, StandardCopyOption.REPLACE_EXISTING);
    }
}
