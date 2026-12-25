package Controller.skybound;

import Analysis.account.Accounts;
import Analysis.account.Accounts.Problem;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Accounts survive a restart, a damaged file and a failed save. */
class AccountStoreTest {

    @TempDir
    Path dir;
    private Path file;
    private Path backup;
    private AccountStore store;

    @BeforeEach
    void setUp() {
        file = dir.resolve(AccountStore.FILE);
        backup = dir.resolve("skybound_accounts.bak");
        store = new AccountStore(dir);
    }

    private static void add(Accounts a, String name) {
        assertEquals(Problem.NONE, a.signUp(name, "secret1".toCharArray(), n -> false));
    }

    /** Saves twice: Noa in the backup, Noa and Omer in the file. */
    private Accounts saveTwice() {
        Accounts a = new Accounts();
        add(a, "Noa");
        assertTrue(store.save(a));
        add(a, "Omer");
        assertTrue(store.save(a));
        return a;
    }

    private List<String> files() throws IOException {
        try (Stream<Path> all = Files.list(dir)) {
            return all.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    @DisplayName("what is saved comes back, and the file before it is the backup")
    void saveAndLoad() throws IOException {
        assertEquals(List.of(), store.load().names());
        saveTwice();
        Accounts a = new AccountStore(dir).load();
        assertEquals(List.of("Noa", "Omer"), a.names());
        assertEquals(Problem.NONE, a.signIn("omer", "secret1".toCharArray()));
        assertEquals(1, Files.readAllLines(backup).size());
        assertEquals(List.of("skybound_accounts.bak", "skybound_accounts.txt"), files());
        assertFalse(Files.readString(file).contains("secret1"));
    }

    @Test
    @DisplayName("a missing, empty or unreadable file: the backup is used and stays")
    void fromBackup() throws IOException {
        saveTwice();
        byte[] good = Files.readAllBytes(backup);
        for (String bad : new String[] {null, "", " \n", "\0\0\0\0", "rubbish\nmore of it here"}) {
            Files.deleteIfExists(file);
            if (bad != null) {
                Files.writeString(file, bad);
            }
            Accounts a = store.load();
            assertEquals(List.of("Noa"), a.names(), "after " + bad);
            assertTrue(store.save(a));
            assertArrayEquals(good, Files.readAllBytes(backup));
            assertEquals(List.of("Noa"), store.load().names());
        }
    }

    @Test
    @DisplayName("a file another program holds for a moment is waited for, so nothing older is used")
    void heldFile() throws Exception {
        saveTwice();
        try (var channel = java.nio.channels.FileChannel.open(file, java.nio.file.StandardOpenOption.READ,
                java.nio.file.StandardOpenOption.WRITE)) {
            var lock = channel.lock();
            Thread later = new Thread(() -> {
                try {
                    Thread.sleep(100);
                    lock.release();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            later.start();
            Accounts a = new AccountStore(dir).load();
            later.join();
            assertEquals(2, a.names().size(), "Omer is only in the held file");
        }
    }

    @Test
    @DisplayName("a damaged file is copied before it is replaced, and one bad line doesn't lose the others")
    void copyFirst() throws IOException {
        saveTwice();
        byte[] damaged = Files.readAllBytes(file);
        damaged[damaged.length - 2] = (byte) 0xFF; // in the name of the last one
        Files.write(file, damaged);
        Accounts a = store.load();
        assertEquals(List.of("Noa"), a.names());
        assertEquals(1, a.damaged());
        assertTrue(store.save(a));
        assertArrayEquals(damaged, Files.readAllBytes(dir.resolve("skybound_accounts.txt.damaged1")));
        assertTrue(store.save(a));
        assertFalse(Files.exists(dir.resolve("skybound_accounts.txt.damaged2")), "a good file needs no copy");
    }

    @Test
    @DisplayName("a save that fails says so and leaves everything as it was")
    void failure() throws IOException {
        assertFalse(new AccountStore(dir.resolve("nowhere")).save(new Accounts()));
        Accounts a = saveTwice();
        byte[] before = Files.readAllBytes(file);
        Files.createDirectory(dir.resolve("skybound_accounts.txt.new"));
        assertFalse(store.save(a));
        assertArrayEquals(before, Files.readAllBytes(file));
        Files.delete(dir.resolve("skybound_accounts.txt.new"));
        assertTrue(store.save(a), "and it can be tried again");
    }

    @Test
    @DisplayName("the signed-in player is remembered, and nobody who has no account")
    void remember() throws IOException {
        assertNull(store.remembered());
        saveTwice();
        assertTrue(store.remember("noa"));
        AccountStore next = new AccountStore(dir);
        assertNull(next.remembered(), "not before the accounts are loaded");
        next.load();
        assertEquals("Noa", next.remembered());
        assertFalse(next.remember("boss"), "like the admin");
        assertNull(next.remembered());
        assertTrue(next.remember("Omer"));
        assertTrue(next.remember(null));
        assertNull(next.remembered());
        for (String bad : List.of("", "Boss\n", "Noa\nOmer", "\0")) {
            Files.writeString(dir.resolve(AccountStore.LAST), bad);
            assertNull(next.remembered());
        }
        Files.delete(dir.resolve(AccountStore.LAST));
        Files.createDirectory(dir.resolve(AccountStore.LAST));
        assertNull(next.remembered());
    }
}
