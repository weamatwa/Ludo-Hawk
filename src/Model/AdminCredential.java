package Model;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * The administrator's username and a salted hash of the password (NFR-05). The password itself is never kept: only
 * PBKDF2-HMAC-SHA256 of it, with a random salt and {@link #ITERATIONS} rounds, so reading the file doesn't give the
 * password away. Checking a password works it out again from the salt and compares the two hashes in constant time.
 * <p>
 * Stored as one line, {@code username:pbkdf2-sha256:iterations:salt:hash}, salt and hash in Base64.
 */
public final class AdminCredential {

    static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    static final String SCHEME = "pbkdf2-sha256";
    /** Rounds for a new hash: the OWASP figure for PBKDF2-HMAC-SHA256 (about 0.2 s per check on a normal PC). */
    public static final int ITERATIONS = 600_000;
    /** A stored hash with fewer or more rounds than this isn't accepted. */
    static final int MIN_ITERATIONS = 1_000;
    static final int MAX_ITERATIONS = 10_000_000;
    static final int SALT_BYTES = 16;
    static final int HASH_BYTES = 32;

    /**
     * The one predefined admin (team decision, answers 91 and 99): username {@code test}. Only the salt and hash of the
     * password are written here; they were made once with {@link #create}.
     */
    static final AdminCredential PREDEFINED = new AdminCredential("test", ITERATIONS,
            Base64.getDecoder().decode("s3Rs2gfNYA01nCbHdAyxHQ=="),
            Base64.getDecoder().decode("j5JDBzgDR/jySXgz4xRCMYYjTWd6ykxRGLNRNy026tE="));

    private final String username;
    private final int iterations;
    private final byte[] salt;
    private final byte[] hash;

    AdminCredential(String username, int iterations, byte[] salt, byte[] hash) {
        if (username == null || username.isBlank() || username.contains(":")
                || username.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("not a valid admin username");
        }
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException("iterations must be " + MIN_ITERATIONS + " to " + MAX_ITERATIONS);
        }
        if (salt == null || salt.length < SALT_BYTES) {
            throw new IllegalArgumentException("the salt must be at least " + SALT_BYTES + " bytes");
        }
        if (hash == null || hash.length != HASH_BYTES) {
            throw new IllegalArgumentException("the hash must be " + HASH_BYTES + " bytes");
        }
        this.username = username;
        this.iterations = iterations;
        this.salt = salt.clone();
        this.hash = hash.clone();
    }

    /** A new credential for this password, with a fresh random salt. The password array isn't changed. */
    static AdminCredential create(String username, char[] password, int iterations, SecureRandom random) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("the password can't be empty");
        }
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = derive(password, salt, iterations);
        try {
            return new AdminCredential(username, iterations, salt, hash);
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }

    public String getUsername() {
        return username;
    }

    int getIterations() {
        return iterations;
    }

    /**
     * Whether these are the admin's username and password. The username is case-sensitive and must match exactly.
     * The password is hashed even when the username is wrong, so both cases take the same time and the time doesn't
     * show whether a username exists. Don't return early on a wrong username. (No unit test checks this: it would
     * need a hook in this class or a test crypto provider, and Oracle's JDK ignores unsigned providers.) The password
     * array isn't changed: the caller clears it.
     */
    public boolean matches(String username, char[] password) {
        if (username == null || password == null || password.length == 0) {
            return false;
        }
        byte[] candidate = derive(password, salt, iterations);
        boolean passwordOk = MessageDigest.isEqual(candidate, hash);
        Arrays.fill(candidate, (byte) 0);
        boolean nameOk = MessageDigest.isEqual(username.getBytes(StandardCharsets.UTF_8),
                this.username.getBytes(StandardCharsets.UTF_8));
        return nameOk & passwordOk;
    }

    /** The line written to the admin file. */
    String toLine() {
        Base64.Encoder b64 = Base64.getEncoder();
        return String.join(":", username, SCHEME, Integer.toString(iterations), b64.encodeToString(salt),
                b64.encodeToString(hash));
    }

    /** Reads a line written by {@link #toLine()}. Anything else is refused with IllegalArgumentException. */
    static AdminCredential parse(String line) {
        List<String> parts = Arrays.asList(line.strip().split(":", -1));
        if (parts.size() != 5 || !SCHEME.equals(parts.get(1))) {
            throw new IllegalArgumentException("expected username:" + SCHEME + ":iterations:salt:hash");
        }
        int iterations;
        try {
            iterations = Integer.parseInt(parts.get(2));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("the iterations aren't a number");
        }
        Base64.Decoder b64 = Base64.getDecoder();
        return new AdminCredential(parts.get(0), iterations, b64.decode(parts.get(3)), b64.decode(parts.get(4)));
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " isn't available in this Java", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Never shows the salt or hash. */
    @Override
    public String toString() {
        return "admin " + username;
    }
}
