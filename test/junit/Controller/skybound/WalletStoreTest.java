package Controller.skybound;

import Analysis.store.Tally;
import Analysis.store.Wallet;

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

/** Coins survive a restart, a damaged file and a failed save. */
class WalletStoreTest {

    @TempDir
    Path dir;
    private Path file;
    private Path backup;
    private WalletStore store;

    @BeforeEach
    void setUp() {
        file = dir.resolve(WalletStore.FILE);
        backup = dir.resolve("skybound_coins.bak");
        store = new WalletStore(file);
    }

    /** Saves twice: 100 coins in the backup, 200 in the file. */
    private void saveTwice() {
        Wallet w = new Wallet();
        w.pay("Noa", 1, Tally.NONE, false, false, false);
        assertTrue(store.save(w));
        w.pay("Noa", 2, Tally.NONE, false, false, false);
        assertTrue(store.save(w));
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
        Wallet w = new WalletStore(file).load();
        assertEquals(200, w.coins("Noa"));
        assertNull(w.pay("Noa", 2, Tally.NONE, true, false, false), "a reload doesn't pay again");
        assertEquals(100, Wallet.fromLines(Files.readAllLines(backup)).coins("Noa"));
        assertEquals(List.of("skybound_coins.bak", "skybound_coins.txt"), files());
    }

    @Test
    @DisplayName("a missing, empty or unreadable file: the backup is used and stays")
    void fromBackup() throws IOException {
        for (String bad : new String[] {null, "", " \n", "\0\0\0\0", "rubbish\nmore of it here"}) {
            Files.deleteIfExists(file);
            Files.deleteIfExists(backup);
            saveTwice();
            byte[] good = Files.readAllBytes(backup);
            if (bad == null) {
                Files.delete(file);
            } else {
                Files.writeString(file, bad);
            }
            Wallet w = store.load();
            assertEquals(100, w.coins("Noa"), "after " + bad);
            assertTrue(store.save(w));
            assertArrayEquals(good, Files.readAllBytes(backup));
            assertEquals(100, store.load().coins("Noa"));
        }
    }

    @Test
    @DisplayName("a damaged file is copied before it is replaced, and an older copy is kept too")
    void copyFirst() throws IOException {
        Files.writeString(file, "not a wallet at all");
        assertTrue(store.save(store.load()));
        assertEquals("not a wallet at all", Files.readString(dir.resolve("skybound_coins.txt.damaged1")));
        assertFalse(Files.exists(backup), "a bad file never becomes the backup");
        Files.writeString(file, "coins 70 noa\ncoins ?? omer\n");
        Wallet w = store.load();
        assertEquals(70, w.coins("Noa"), "one bad line doesn't lose the others");
        assertTrue(store.save(w));
        assertEquals("not a wallet at all", Files.readString(dir.resolve("skybound_coins.txt.damaged1")));
        assertEquals("coins 70 noa\ncoins ?? omer\n", Files.readString(dir.resolve("skybound_coins.txt.damaged2")));
        assertTrue(store.save(w));
        assertFalse(Files.exists(dir.resolve("skybound_coins.txt.damaged3")), "a good file needs no copy");
    }

    @Test
    @DisplayName("damaged coins come from the backup, and the others' stay")
    void damagedCoins() throws IOException {
        Files.writeString(backup, "coins 600 noa\npaid 4 noa\ncoins 1 omer\n");
        Files.writeString(file, "coins 12x0 noa\npaid 4 noa\ncoins 80 omer\n");
        Wallet w = store.load();
        assertEquals(600, w.coins("Noa"));
        assertEquals(80, w.coins("Omer"));
    }

    @Test
    @DisplayName("a file another program holds for a moment is waited for, and one held longer loses nothing")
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
            Wallet w = store.load();
            later.join();
            assertEquals(200, w.coins("Noa"));
            assertFalse(store.missed());
        }
        try (var channel = java.nio.channels.FileChannel.open(file, java.nio.file.StandardOpenOption.READ,
                java.nio.file.StandardOpenOption.WRITE); var lock = channel.lock()) {
            store.load();
            org.junit.jupiter.api.Assumptions.assumeTrue(store.missed(), "only Windows keeps others out");
            assertFalse(store.save(new Wallet()), "it isn't replaced unread");
            assertTrue(store.isBehind());
        }
        assertEquals(200, store.load().coins("Noa"));
    }

    @Test
    @DisplayName("letters that are damaged cost only their own line")
    void badLetters() throws IOException {
        byte[] bytes = "coins 5 noa\ncoins 6 ?\n".getBytes();
        bytes[bytes.length - 2] = (byte) 0xFF;
        Files.write(file, bytes);
        assertEquals(5, store.load().coins("Noa"));
    }

    @Test
    @DisplayName("a save that fails says so and leaves everything as it was")
    void failure() throws IOException {
        assertFalse(new WalletStore(dir.resolve("nowhere").resolve(WalletStore.FILE)).save(new Wallet()));
        saveTwice();
        byte[] before = Files.readAllBytes(file);
        Files.createDirectory(dir.resolve("skybound_coins.txt.new"));
        Wallet w = store.load();
        w.pay("Noa", 3, Tally.NONE, false, false, false);
        assertFalse(store.save(w));
        assertArrayEquals(before, Files.readAllBytes(file));
        Files.delete(dir.resolve("skybound_coins.txt.new"));
        assertTrue(store.save(w), "and it can be tried again");
        assertEquals(300, store.load().coins("Noa"));
    }

    @Test
    @DisplayName("names in any language, also with half a letter, never stop the save")
    void names() {
        Wallet w = new Wallet();
        w.pay("נועה בר", 1, Tally.NONE, false, false, false);
        w.pay("Bad\uD83D", 1, Tally.NONE, false, false, false);
        assertTrue(store.save(w));
        assertEquals(100, store.load().coins("נועה  בר"));
    }
}
