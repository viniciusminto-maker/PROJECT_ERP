package com.projecterp.ponto.security;

import com.projecterp.ponto.configuration.AppConfig;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/*
 * Segundo fator do login (revisão de conformidade de 15/10/2026, item 3): código de 6 dígitos do aplicativo autenticador
 * (TOTP, RFC 6238: HMAC-SHA1, 30 s — Google Authenticator, Microsoft Authenticator, Authy...).
 *   - o segredo fica CIFRADO no banco (AES-256-GCM); a chave vem de MFA_CHAVE (base64 de 32 bytes) ou do arquivo
 *     mfa.chave ao lado do .env (criado na 1ª vez, só o dono lê). Sem a chave os segredos não servem: ela entra no backup.
 *   - aceita o passo anterior e o seguinte (relógio do celular adiantado/atrasado) e nunca o mesmo passo duas vezes.
 *   - MFA_MASTER=1: o usuário master sem autenticador só consegue cadastrá-lo (o resto da API responde 403).
 */
public final class Mfa {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(Mfa.class);

    private Mfa() {}

    static final int STEP_S = 30, DIGITS = 6;
    private static final SecureRandom RND = new SecureRandom();
    private static final String B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static volatile byte[] key;

    public static boolean requiredForMaster() {
        return "1".equals(AppConfig.env("MFA_MASTER"));
    }

    /* ------------------------------ segredo ------------------------------ */
    public static String newSecret() {
        byte[] b = new byte[20];
        RND.nextBytes(b);
        return base32(b);
    }

    public static String uri(String issuer, String login, String secret) {
        String e = enc(issuer), l = enc(login);
        return "otpauth://totp/" + e + ":" + l + "?secret=" + secret + "&issuer=" + e + "&algorithm=SHA1&digits="
                + DIGITS + "&period=" + STEP_S;
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static String base32(byte[] b) {
        StringBuilder o = new StringBuilder();
        int buf = 0, bits = 0;
        for (byte x : b) {
            buf = (buf << 8) | (x & 0xff);
            bits += 8;
            while (bits >= 5) {
                o.append(B32.charAt((buf >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) o.append(B32.charAt((buf << (5 - bits)) & 31));
        return o.toString();
    }

    static byte[] fromBase32(String s) {
        s = s.replace("=", "").replace(" ", "").toUpperCase();
        ByteBuffer o = ByteBuffer.allocate(s.length() * 5 / 8);
        int buf = 0, bits = 0;
        for (char c : s.toCharArray()) {
            int v = B32.indexOf(c);
            if (v < 0) throw new IllegalArgumentException("base32");
            buf = (buf << 5) | v;
            bits += 5;
            if (bits >= 8) {
                o.put((byte) (buf >> (bits - 8)));
                bits -= 8;
            }
        }
        return java.util.Arrays.copyOf(o.array(), o.position());
    }

    /* ------------------------------ TOTP ------------------------------ */
    static String code(byte[] k, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(k, "HmacSHA1"));
            byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int o = h[h.length - 1] & 0xf;
            int n = ((h[o] & 0x7f) << 24) | ((h[o + 1] & 0xff) << 16) | ((h[o + 2] & 0xff) << 8) | (h[o + 3] & 0xff);
            return String.format("%0" + DIGITS + "d", n % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static long currentStep() {
        return Math.floorDiv(System.currentTimeMillis() / 1000, STEP_S);
    }

    /** o passo (contador) que bateu com o código, ou -1. ultimo = último passo já usado (não aceita repetir nem voltar). */
    public static long verify(String secretB32, String code, long lastStep) {
        String c = code == null ? "" : code.replaceAll("\\s", "");
        if (!c.matches("\\d{" + DIGITS + "}")) return -1;
        byte[] k;
        try {
            k = fromBase32(secretB32);
        } catch (IllegalArgumentException e) {
            return -1;
        }
        long now = currentStep();
        for (long p = now - 1; p <= now + 1; p++)
            if (p > lastStep
                    && java.security.MessageDigest.isEqual(
                            code(k, p).getBytes(StandardCharsets.US_ASCII), c.getBytes(StandardCharsets.US_ASCII)))
                return p;
        return -1;
    }

    /* ------------------------------ cifra do segredo no banco ------------------------------ */
    public static String encrypt(String secret) {
        try {
            byte[] iv = new byte[12];
            RND.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, iv));
            byte[] x = c.doFinal(secret.getBytes(StandardCharsets.US_ASCII));
            return "v1:"
                    + Base64.getEncoder()
                            .encodeToString(ByteBuffer.allocate(12 + x.length)
                                    .put(iv)
                                    .put(x)
                                    .array());
        } catch (Exception e) {
            throw new IllegalStateException("cifrar segredo do MFA: " + e.getMessage(), e);
        }
    }

    public static String decrypt(Object stored) {
        String g = stored == null ? "" : String.valueOf(stored);
        if (!g.startsWith("v1:")) return null;
        try {
            byte[] b = Base64.getDecoder().decode(g.substring(3));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, b, 0, 12));
            return new String(c.doFinal(b, 12, b.length - 12), StandardCharsets.US_ASCII);
        } catch (Exception e) {
            return null;
        } // chave trocada/perdida: o master desliga o MFA do usuário e ele cadastra de novo
    }

    /** código opaco (HMAC com a chave do servidor): quem só tem o aparelho não volta ao dado de origem (revisão N6) */
    public static String opaque(String data) {
        try {
            javax.crypto.Mac m = javax.crypto.Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key(), "HmacSHA256"));
            return java.util.HexFormat.of().formatHex(m.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] key() {
        if (key != null) return key;
        synchronized (Mfa.class) {
            if (key != null) return key;
            String env = AppConfig.env("MFA_KEY");
            if (env != null && !env.isBlank()) {
                key = validateKey(Base64.getDecoder().decode(env.trim()));
                return key;
            }
            Path f = AppConfig.root().resolve("mfa.chave");
            try {
                if (!Files.exists(f)) {
                    byte[] k = new byte[32];
                    RND.nextBytes(k);
                    Files.writeString(f, Base64.getEncoder().encodeToString(k) + "\n", StandardCharsets.US_ASCII);
                    try {
                        Files.setPosixFilePermissions(f, PosixFilePermissions.fromString("rw-------"));
                    } catch (UnsupportedOperationException ignored) {
                        /* Windows */
                    }
                    LOG.info("[mfa] chave nova criada em " + f + " (entra no backup)");
                }
                key = validateKey(Base64.getDecoder()
                        .decode(Files.readString(f, StandardCharsets.US_ASCII).trim()));
                return key;
            } catch (java.io.IOException e) {
                throw new IllegalStateException("chave do MFA: " + e.getMessage(), e);
            }
        }
    }

    private static byte[] validateKey(byte[] k) {
        if (k.length != 32) throw new IllegalStateException("MFA_CHAVE precisa ter 32 bytes (base64)");
        return k;
    }
}
