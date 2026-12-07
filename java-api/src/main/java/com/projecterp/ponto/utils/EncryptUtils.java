package com.projecterp.ponto.utils;

import java.io.ByteArrayOutputStream;
import java.util.Base64;

/*
 * Base64 in one place (review #7, item 14). decodeLenient keeps what the app and the panel already send: both alphabets
 * (+/ and -_), characters outside base64 skipped (line breaks, spaces) and the end at the first '='.
 */
public final class EncryptUtils {
    private EncryptUtils() {}

    public static String encodeBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }

    /**
     * The base64 part of an upload that may come as a data URL (review item 26): what follows "base64," when present
     * ("data:image/png;base64,AAAA" -> "AAAA"), else what follows the "data:...," header, else the text itself; null as
     * "".
     */
    public static String base64Payload(String s) {
        String v = s == null ? "" : s;
        int mark = v.indexOf("base64,");
        if (mark >= 0) return v.substring(mark + "base64,".length());
        int comma = v.indexOf(',');
        return v.startsWith("data:") && comma >= 0 ? v.substring(comma + 1) : v;
    }

    /** base64Payload decoded with the strict decoder (IllegalArgumentException when it is not base64) */
    public static byte[] decodeBase64OrDataUrl(String s) {
        return Base64.getDecoder().decode(base64Payload(s));
    }

    public static byte[] decodeLenient(String s) {
        int[] v = new int[s.length()];
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            int x = sextet(s.charAt(i));
            if (x == -2) break;
            if (x >= 0) v[n++] = x;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(n * 3 / 4 + 3);
        int i = 0;
        for (; i + 3 < n; i += 4) {
            int k = v[i] << 18 | v[i + 1] << 12 | v[i + 2] << 6 | v[i + 3];
            out.write(k >> 16);
            out.write(k >> 8 & 255);
            out.write(k & 255);
        }
        int rest = n - i;
        if (rest >= 2) {
            int k = v[i] << 18 | v[i + 1] << 12 | (rest == 3 ? v[i + 2] << 6 : 0);
            out.write(k >> 16);
            if (rest == 3) out.write(k >> 8 & 255);
        }
        return out.toByteArray();
    }

    /** 0..63, -1 for a character to skip, -2 for '=' (end) */
    private static int sextet(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '+' || c == '-') return 62;
        if (c == '/' || c == '_') return 63;
        return c == '=' ? -2 : -1;
    }
}
