package shop.account;

import static shop.ui.Language.msg;

import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Verifies passwords using PBKDF2 and generates a separate salt for each new password record. */
public final class PasswordHasher {
    /** Number of PBKDF2 iterations. */
    private static final int ITERATIONS = 600000;
    /** Prevents instantiation of this utility class. */
    private PasswordHasher() {}

    /** Derives a key and clears the temporary password copy.
     * @param password Password to verify or use for key derivation.
     * @param salt Random bytes used as the salt for this password record.
     * @param iterations PBKDF2 iteration count.
     * @return the derived key bytes
     */
    private static byte[] derive(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException(msg("JDK parola algoritmasını açamadı.", "The JDK could not initialize password hashing."), error);
        } finally {
            spec.clearPassword();
        }
    }

    /** Encodes the iteration count, salt and hash in a single string for storage.
     * @param password Password to verify or use for key derivation.
     * @return Encodes the iteration count, salt and hash in a single string for storage.
     */
    public static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return ITERATIONS + ":" + encoder.encodeToString(salt) + ":" + encoder.encodeToString(derive(password, salt, ITERATIONS));
    }

    /** Derives a key using the stored salt and compares it with the stored key.
     * @param password Password to verify or use for key derivation.
     * @param encoded Stored password verification record.
     * @return true if the derived key matches the stored key
     */
    public static boolean matches(String password, String encoded) {
        if (encoded == null || encoded.length() > 160) return false;
        String[] parts = encoded.split(":", -1);
        if (parts.length != 3) return false;
        try {
            int rounds = Integer.parseInt(parts[0]);
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] stored = Base64.getDecoder().decode(parts[2]);
            return rounds > 0 && rounds <= ITERATIONS && salt.length == 16 && stored.length == 32
                    && MessageDigest.isEqual(stored, derive(password, salt, rounds));
        } catch (IllegalArgumentException invalidRecord) {
            return false;
        }
    }
}
