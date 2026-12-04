package Model;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * admin.txt next to the jar: the one admin account, kept apart from the history and the questions (DATA-04). It holds
 * the username and a salted hash of the password, never the password (NFR-05); see {@link AdminCredential}. Lines
 * starting with {@code #} are comments.
 * <p>
 * A copy of the game without the file gets the predefined admin, written to a new file the first time someone tries to
 * log in. A file that is there but can't be read, or doesn't hold exactly one valid account, is never replaced or
 * worked around: logging in is refused until the file is fixed (NFR-04).
 */
public class AdminAccountFile {

    public static final String FILE_NAME = "admin.txt";

    /** The real file is about 250 bytes; a much bigger one isn't read into memory at all (NFR-04). */
    static final long MAX_BYTES = 64 * 1024;

    static final String HEADER = "# Ludo admin account. Only a salted PBKDF2-HMAC-SHA256 hash of the password is kept.\r\n"
            + "# username:" + AdminCredential.SCHEME + ":iterations:salt:hash\r\n";

    /**
     * The account read from the file, or why there isn't one. {@code created} if the file was just written.
     * {@code warning} is set when the account can be used but something about the file needs the admin's attention,
     * like a predefined account that couldn't be written to the file; otherwise null.
     */
    public record Loaded(AdminCredential credential, String error, boolean created, String warning) {

        public Loaded(AdminCredential credential, String error, boolean created) {
            this(credential, error, created, null);
        }

        public boolean ok() {
            return credential != null;
        }
    }

    private final Path path;

    public AdminAccountFile(Path path) {
        this.path = path;
    }

    /** admin.txt next to the jar, or in the working folder when running from the classes (NFR-09). */
    public static Path defaultPath() {
        return CsvFileStore.besideTheJar(FILE_NAME);
    }

    public Path getPath() {
        return path;
    }

    /** Reads the account. A missing file is created with the predefined admin; any other problem is an error. */
    public Loaded load() {
        if (Files.notExists(path)) {
            return createPredefined();
        }
        String text;
        try {
            if (Files.size(path) > MAX_BYTES) {
                return failed("is too large to be the admin file");
            }
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Files.readAllBytes(path))).toString();
        } catch (CharacterCodingException e) {
            return failed("isn't UTF-8 text");
        } catch (IOException | SecurityException e) {
            return failed("can't be read");
        }
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        List<String> accounts = new ArrayList<>();
        for (String line : text.split("\r\n|\n|\r", -1)) {
            if (!line.isBlank() && !line.stripLeading().startsWith("#")) {
                accounts.add(line);
            }
        }
        if (accounts.size() != 1) {
            return failed(accounts.isEmpty() ? "has no account in it" : "has more than one account in it");
        }
        try {
            return new Loaded(AdminCredential.parse(accounts.get(0)), null, false);
        } catch (IllegalArgumentException e) {
            return failed("doesn't hold a valid account");
        }
    }

    /**
     * Writes the predefined admin to a new file: to a temp file first, then renamed into place, so a half-written file
     * is never left behind and an existing file is never overwritten. If the folder can't be written to, the
     * predefined admin is still used for this run, and the result's warning says that the file wasn't written and why.
     */
    private Loaded createPredefined() {
        Path temp = null;
        Path folder = path.toAbsolutePath().getParent();
        try {
            temp = Files.createTempFile(folder, "admin", ".tmp");
            Files.writeString(temp, HEADER + AdminCredential.PREDEFINED.toLine() + "\r\n", StandardCharsets.UTF_8);
            try {
                // a rename in the same folder; without REPLACE_EXISTING it never overwrites a file made meanwhile
                Files.move(temp, path);
            } catch (FileAlreadyExistsException e) {
                Files.deleteIfExists(temp);
                return load();
            }
            return new Loaded(AdminCredential.PREDEFINED, null, true);
        } catch (IOException | SecurityException | UnsupportedOperationException e) {
            try {
                if (temp != null) {
                    Files.deleteIfExists(temp);
                }
            } catch (IOException | SecurityException ignored) {
                // nothing more to clean up
            }
            String why = e instanceof IOException io ? CsvFileStore.whyNotCreated(io, folder) : e.getMessage();
            return new Loaded(AdminCredential.PREDEFINED, null, false, path.getFileName() + " couldn't be created: "
                    + why + ". The predefined admin account works until the game is closed, but it isn't saved.");
        }
    }

    private Loaded failed(String why) {
        return new Loaded(null, path.getFileName() + " " + why, false);
    }
}
