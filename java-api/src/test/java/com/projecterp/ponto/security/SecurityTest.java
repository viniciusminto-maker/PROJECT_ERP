package com.projecterp.ponto.security;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** Senhas (Argon2id e os formatos antigos) e o código do autenticador (TOTP) — sem banco, roda no CI. */
class SecurityTest {

    @Test
    void argon2idIsTheOnlyFormatWritten() {
        String h = Passwords.hash("Ação€ senha1");
        assertTrue(h.startsWith(
                "$argon2id$v=19$m=" + Passwords.A_MEM + ",t=" + Passwords.A_ITER + ",p=" + Passwords.A_PAR + "$"));
        assertTrue(Passwords.verify("Ação€ senha1", h));
        assertFalse(Passwords.verify("Ação€ senha2", h));
        assertFalse(Passwords.verify(h, h));
        assertFalse(Passwords.isLegacy(h));
        assertNotEquals(h, Passwords.hash("Ação€ senha1"));
    }

    @Test
    void argon2idWrittenBeforeStillVerifies() {
        // written by the previous code (BouncyCastle by hand): same PHC format, base64 without padding
        String before = "$argon2id$v=19$m=19456,t=2,p=1$c2FsLWRlLXRlc3RlLTE2Yg$"
                + Base64.getEncoder().withoutPadding().encodeToString(argon2idRaw("Antiga123", "sal-de-teste-16b"));
        assertTrue(Passwords.verify("Antiga123", before));
        assertFalse(Passwords.verify("Antiga124", before));
    }

    private static byte[] argon2idRaw(String password, String salt) {
        org.bouncycastle.crypto.generators.Argon2BytesGenerator g =
                new org.bouncycastle.crypto.generators.Argon2BytesGenerator();
        g.init(new org.bouncycastle.crypto.params.Argon2Parameters.Builder(
                        org.bouncycastle.crypto.params.Argon2Parameters.ARGON2_id)
                .withVersion(org.bouncycastle.crypto.params.Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(19456)
                .withIterations(2)
                .withParallelism(1)
                .withSalt(salt.getBytes(StandardCharsets.US_ASCII))
                .build());
        byte[] out = new byte[32];
        g.generateBytes(password.getBytes(StandardCharsets.UTF_8), out);
        return out;
    }

    @Test
    void legacyFormatsStillWorkAndNeedRehash() throws Exception {
        String sha = com.projecterp.ponto.utils.HashUtils.sha256Hex("Antiga123");
        assertTrue(Passwords.verify("Antiga123", sha));
        assertFalse(Passwords.verify("Antiga124", sha));
        assertTrue(Passwords.isLegacy(sha));
        byte[] salt = "0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        String pb = "pbkdf2_sha256$1000$" + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(Passwords.pbkdf2("Antiga123", salt, 1000, 32));
        assertTrue(Passwords.verify("Antiga123", pb));
        assertFalse(Passwords.verify("Antiga124", pb));
        assertTrue(Passwords.isLegacy(pb));
        assertFalse(Passwords.verify("x", "lixo$que$nao$e$hash"));
        assertFalse(Passwords.verify("x", "$argon2id$lixo"));
    }

    @Test
    void pbkdf2MatchesRfc7914Vector() throws Exception {
        // RFC 7914 §11: PBKDF2-HMAC-SHA256 P="passwd", S="salt", c=1, dkLen=64 (first 32 bytes)
        assertEquals(
                "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc",
                java.util.HexFormat.of()
                        .formatHex(Passwords.pbkdf2("passwd", "salt".getBytes(StandardCharsets.US_ASCII), 1, 32)));
    }

    @Test
    void totpRfc6238Vectors() {
        // RFC 6238, apêndice B (SHA1, segredo "12345678901234567890"), 6 últimos dígitos
        byte[] k = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
        assertEquals("287082", Mfa.code(k, 59 / 30));
        assertEquals("081804", Mfa.code(k, 1111111109L / 30));
        assertEquals("050471", Mfa.code(k, 1111111111L / 30));
        assertEquals("005924", Mfa.code(k, 1234567890L / 30));
        assertEquals("279037", Mfa.code(k, 2000000000L / 30));
    }

    @Test
    void totpAcceptsOneStepEachSideAndNoReplay() {
        String secret = Mfa.newSecret();
        byte[] k = Mfa.fromBase32(secret);
        assertEquals(secret, Mfa.base32(k));
        long p = Mfa.currentStep();
        assertEquals(p, Mfa.verify(secret, Mfa.code(k, p), -1));
        assertEquals(p + 1, Mfa.verify(secret, Mfa.code(k, p + 1), p));
        assertEquals(-1, Mfa.verify(secret, Mfa.code(k, p), p)); // o mesmo passo não entra de novo
        assertEquals(-1, Mfa.verify(secret, Mfa.code(k, p + 3), -1)); // longe demais
        assertEquals(-1, Mfa.verify(secret, "12a456", -1));
        assertTrue(Mfa.uri("PROJECT_ERP", "joão", secret)
                .startsWith("otpauth://totp/PROJECT_ERP%20Lite:jo%C3%A3o?secret=" + secret));
    }
}
