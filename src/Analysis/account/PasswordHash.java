package Analysis.account;

import Model.AdminCredential;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * A salted PBKDF2-HMAC-SHA256 hash of a player's password, made like the admin's ({@link AdminCredential}, whose
 * factory belongs to the model). The password can't be read back from it.
 */
final class PasswordHash {

    /** The same figure as the admin's: about 0.2 s for each check. */
    static final int ROUNDS = AdminCredential.ITERATIONS;

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String SCHEME = "pbkdf2-sha256";
    private static final int LEAST_ROUNDS = 1_000;
    private static final int MOST_ROUNDS = 10_000_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final int rounds;
    private final byte[] salt;
    private final byte[] hash;

    private PasswordHash(int rounds, byte[] salt, byte[] hash) {
        this.rounds = rounds;
        this.salt = salt;
        this.hash = hash;
    }

    /** The hash of this password with a new salt. The array isn't changed: the caller clears it. */
    static PasswordHash of(char[] password, int rounds) {
        byte[] salt = random(SALT_BYTES);
        return new PasswordHash(rounds, salt, derive(password, salt, rounds));
    }

    /** A hash no password is known for: checking against it takes as long as checking a real one. */
    static PasswordHash nobody(int rounds) {
        return new PasswordHash(rounds, random(SALT_BYTES), random(HASH_BYTES));
    }

    /** Whether it is this password. Compares in constant time and doesn't change the array. */
    boolean matches(char[] password) {
        byte[] tried = derive(password, salt, rounds);
        boolean same = MessageDigest.isEqual(tried, hash);
        Arrays.fill(tried, (byte) 0);
        return same;
    }

    /** {@code scheme:rounds:salt:hash}, for the accounts file only. */
    String toText() {
        Base64.Encoder b64 = Base64.getEncoder();
        return SCHEME + ":" + rounds + ":" + b64.encodeToString(salt) + ":" + b64.encodeToString(hash);
    }

    /** Reads {@link #toText()} back; null when it isn't one. */
    static PasswordHash parse(String text) {
        String[] f = text.split(":", -1);
        if (f.length != 4 || !f[0].equals(SCHEME) || !f[1].matches("[0-9]{4,8}")) {
            return null;
        }
        int rounds = Integer.parseInt(f[1]);
        try {
            byte[] salt = Base64.getDecoder().decode(f[2]);
            byte[] hash = Base64.getDecoder().decode(f[3]);
            boolean good = rounds >= LEAST_ROUNDS && rounds <= MOST_ROUNDS
                    && salt.length == SALT_BYTES && hash.length == HASH_BYTES;
            return good ? new PasswordHash(rounds, salt, hash) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static byte[] random(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return b;
    }

    private static byte[] derive(char[] password, byte[] salt, int rounds) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, rounds, HASH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " isn't available in this Java", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Never shows the salt or the hash. */
    @Override
    public String toString() {
        return "password hash";
    }
}
