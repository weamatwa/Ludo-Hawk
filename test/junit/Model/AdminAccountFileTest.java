package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** T2.11: admin.txt, kept apart from history and questions (DATA-04), never trusted when damaged (NFR-04, NFR-05). */
@DisplayName("Admin account file (DATA-04, NFR-04, NFR-05)")
class AdminAccountFileTest {

    @TempDir
    Path dir;

    private static List<String> names(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    @DisplayName("missing: written with the predefined admin as a hash only, then read back; no temp file left")
    void missingFileGetsThePredefinedAdmin() throws IOException {
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        AdminAccountFile.Loaded first = new AdminAccountFile(file).load();
        assertTrue(first.ok() && first.created());
        assertSame(AdminCredential.PREDEFINED, first.credential());
        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertFalse(text.contains("test123"), "no plaintext password in the file");
        assertTrue(text.contains(AdminCredential.PREDEFINED.toLine()));
        assertEquals(List.of(AdminAccountFile.FILE_NAME), names(dir), "only admin.txt, no temp file");

        AdminAccountFile.Loaded again = new AdminAccountFile(file).load();
        assertTrue(again.ok() && !again.created());
        assertTrue(again.credential().matches("test", "test123".toCharArray()));
    }

    @Test
    @DisplayName("a folder that doesn't exist: the predefined admin for this run, nothing written")
    void unwritableFolder() {
        Path file = dir.resolve("no such folder").resolve(AdminAccountFile.FILE_NAME);
        AdminAccountFile.Loaded loaded = new AdminAccountFile(file).load();
        assertSame(AdminCredential.PREDEFINED, loaded.credential());
        assertFalse(loaded.created());
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("an admin file written by hand is used, with a BOM, comments and CRLF")
    void ownAccount() throws IOException {
        AdminCredential own = AdminCredentialTest.fast("boss", "s3cret!");
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        Files.writeString(file, "﻿# mine\r\n\r\n" + own.toLine() + "\r\n# end\r\n", StandardCharsets.UTF_8);
        AdminAccountFile.Loaded loaded = new AdminAccountFile(file).load();
        assertTrue(loaded.ok());
        assertTrue(loaded.credential().matches("boss", "s3cret!".toCharArray()));
        assertFalse(loaded.credential().matches("test", "test123".toCharArray()), "the file wins over the default");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "# only a comment\n",
        "test:test123\n",
        "test123\n",
        "garbage that is not an account\n",
        "test:pbkdf2-sha256:600000:AAAA:AAAA\n",
        "TWO\n"
    })
    @DisplayName("damaged: refused with a message, and the file is left exactly as it was")
    void damagedFile(String content) throws IOException {
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        String text = content.equals("TWO\n")
                ? AdminCredential.PREDEFINED.toLine() + "\n" + AdminCredentialTest.fast("boss", "x1").toLine() + "\n"
                : content;
        Files.writeString(file, text, StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file);
        AdminAccountFile.Loaded loaded = new AdminAccountFile(file).load();
        assertFalse(loaded.ok());
        assertNull(loaded.credential());
        assertTrue(loaded.error().startsWith(AdminAccountFile.FILE_NAME + " "), loaded.error());
        assertFalse(loaded.error().contains("test123"));
        assertArrayEquals(before, Files.readAllBytes(file), "never replaced or repaired");
    }

    @Test
    @DisplayName("a file over 64 KiB isn't read and is left alone; one of exactly 64 KiB still is")
    void sizeLimit() throws IOException {
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        String account = AdminCredentialTest.fast("boss", "s3cret!").toLine() + "\n";
        String atLimit = "#".repeat((int) AdminAccountFile.MAX_BYTES - account.length() - 1) + "\n" + account;
        Files.writeString(file, atLimit, StandardCharsets.UTF_8);
        assertEquals(AdminAccountFile.MAX_BYTES, Files.size(file));
        assertTrue(new AdminAccountFile(file).load().ok(), "exactly at the limit");

        Files.writeString(file, "#" + atLimit, StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file);
        AdminAccountFile.Loaded tooBig = new AdminAccountFile(file).load();
        assertFalse(tooBig.ok());
        assertEquals("admin.txt is too large to be the admin file", tooBig.error());
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    @Test
    @DisplayName("not UTF-8, or a folder in its place: refused, nothing changed")
    void unreadable() throws IOException {
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        Files.write(file, new byte[] {(byte) 0xFF, (byte) 0xFE, 'x', (byte) 0xC3});
        assertFalse(new AdminAccountFile(file).load().ok());
        Files.delete(file);
        Files.createDirectory(file);
        AdminAccountFile.Loaded folder = new AdminAccountFile(file).load();
        assertFalse(folder.ok());
        assertTrue(Files.isDirectory(file));
    }

    @Test
    @DisplayName("admin.txt is its own file, beside the history and question files")
    void ownFile() {
        assertEquals(AdminAccountFile.defaultPath().getParent(), HistoryFile.defaultPath().getParent());
        assertEquals(AdminAccountFile.defaultPath().getParent(), QuestionBankFile.defaultPath().getParent());
        assertFalse(AdminAccountFile.defaultPath().equals(HistoryFile.defaultPath()));
        assertFalse(AdminAccountFile.defaultPath().equals(QuestionBankFile.defaultPath()));
    }
}
