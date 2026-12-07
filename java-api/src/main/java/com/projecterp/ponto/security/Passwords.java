package com.projecterp.ponto.security;

import com.projecterp.ponto.utils.HashUtils;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

/*
 * User passwords (ds_senha):
 *   "$argon2id$v=19$m=19456,t=2,p=1$salt$hash": the ONLY format written (POL-CRIPTO-001 §7.3 accepts only bcrypt or
 *      Argon2id; OWASP minimum parameters, because the server has little RAM and each login must stay light).
 *   "pbkdf2_sha256$iter$salt$hash" and the unsalted sha256 hex: older formats, only VERIFIED, and rewritten in Argon2id
 *      at the next right login (AuthService.upgradeOldHash).
 *   ds_senha_off: RETIRED (review N6, 05/11/2026). Nothing about the password leaves the server; off() is always null.
 */
public final class Passwords {
    private Passwords() {}

    static final int A_MEM = 19456, A_ITER = 2, A_PAR = 1, A_SALT = 16, A_LEN = 32;
    private static final String ARGON_PREFIX = "$argon2id$";
    private static final String PBKDF2_PREFIX = "pbkdf2_sha256";
    private static final Argon2PasswordEncoder ARGON = new Argon2PasswordEncoder(A_SALT, A_LEN, A_PAR, A_MEM, A_ITER);

    /** needs rewriting? (anything that is not Argon2id) */
    public static boolean isLegacy(Object stored) {
        return !String.valueOf(stored == null ? "" : stored).startsWith(ARGON_PREFIX);
    }

    public static String hash(String password) {
        return ARGON.encode(password);
    }

    /** offline verifier: retired (review N6, 05/11/2026), always null: nothing about the password goes to the device */
    public static String off(String password) {
        return null;
    }

    public static boolean verify(String password, Object stored) {
        String saved = stored == null ? "" : String.valueOf(stored);
        if (saved.startsWith(ARGON_PREFIX)) {
            try {
                return ARGON.matches(password, saved);
            } catch (RuntimeException e) {
                return false;
            }
        }
        if (saved.startsWith(PBKDF2_PREFIX + "$")) return verifyPbkdf2(password, saved);
        return MessageDigest.isEqual(
                HashUtils.sha256Hex(password).getBytes(StandardCharsets.UTF_8), saved.getBytes(StandardCharsets.UTF_8));
    }

    /** legacy "pbkdf2_sha256$iter$salt$hash" (PBKDF2-HMAC-SHA256, 32 bytes, password in UTF-8) */
    private static boolean verifyPbkdf2(String password, String saved) {
        String[] parts = saved.split(Pattern.quote("$"), -1);
        if (parts.length != 4 || password.isEmpty()) return false;
        try {
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            return MessageDigest.isEqual(
                    expected,
                    pbkdf2(
                            password,
                            Base64.getDecoder().decode(parts[2]),
                            Integer.parseInt(parts[1]),
                            expected.length));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return false;
        }
    }

    static byte[] pbkdf2(String password, byte[] salt, int iterations, int length) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, length * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
