package com.projecterp.ponto.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

/*
 * Field formatting of the AFD (Portaria MTP 671/2021, Annex IX, layout 004), pure Java:
 *   - pad: NFC, cut at n, completed with spaces;  num: only digits, the last n, zeros on the left;
 *   - doc: employer document (CNPJ, also alphanumeric, or CPF) with zeros on the left;
 *   - dh: "yyyy-MM-ddTHH:mm:00-0300" of a local date-time;  crc16: CRC-16/KERMIT of the latin1 bytes;
 *   - sha256Latin1: SHA-256 (hex) of the latin1 bytes (the chained hash of the type 7 record).
 * Texts go through "latin1" as before: each character becomes the byte (code & 0xFF).
 */
public final class AfdLayout {
    private AfdLayout() {}

    /** AFD layout version */
    public static final String LAYOUT = "004";

    /** developer of the PTRP (header of the AFD and the AEJ): type 1 (CNPJ) and the document */
    public static final String DEVELOPER_TYPE = "1";

    public static final String DEVELOPER_DOC = "03471492000191";

    /** last line of the AFD (the signature goes in the .p7s file) */
    public static final String SIGNATURE_LINE = "ASSINATURA_DIGITAL_EM_ARQUIVO_P7S";

    public static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    public static String pad(Object v, int n) {
        String x = Normalizer.normalize(text(v), Normalizer.Form.NFC);
        if (x.length() > n) x = x.substring(0, n);
        StringBuilder sb = new StringBuilder(x);
        while (sb.length() < n) sb.append(' ');
        return sb.toString();
    }

    /** only the digits */
    public static String digits(Object v) {
        return text(v).replaceAll("[^0-9]", "");
    }

    /** CNPJ (also alphanumeric) in upper case, only letters and digits */
    public static String cnpj(Object v) {
        return text(v).toUpperCase(Locale.ROOT).replaceAll("[^0-9A-Z]", "");
    }

    public static String num(Object v, int n) {
        return leftZeros(last(digits(v), n), n);
    }

    public static String doc(Object v, int n) {
        return leftZeros(last(cnpj(v), n), n);
    }

    public static String dh(LocalDateTime l) {
        return String.format(
                "%d-%02d-%02dT%02d:%02d:00-0300",
                l.getYear(), l.getMonthValue(), l.getDayOfMonth(), l.getHour(), l.getMinute());
    }

    private static byte[] latin1(String t) {
        byte[] b = new byte[t.length()];
        for (int i = 0; i < t.length(); i++) b[i] = (byte) (t.charAt(i) & 0xFF);
        return b;
    }

    /** CRC-16/KERMIT ("123456789" -> 2189), 4 hex digits in upper case */
    public static String crc16(String t) {
        int crc = 0;
        for (byte x : latin1(t)) {
            crc ^= x & 0xFF;
            for (int i = 0; i < 8; i++) crc = (crc & 1) != 0 ? (crc >>> 1) ^ 0x8408 : crc >>> 1;
        }
        return leftZeros(Integer.toHexString(crc).toUpperCase(Locale.ROOT), 4);
    }

    public static String sha256Latin1(String t) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(latin1(t)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** UTF-8 bytes (the AEJ is signed and saved in UTF-8) */
    public static byte[] utf8(String t) {
        return t.getBytes(StandardCharsets.UTF_8);
    }

    /** ISO-8859-1 bytes (the AFD is signed and saved in latin1, the encoding of its hashes and widths) */
    public static byte[] latin1Bytes(String t) {
        return t.getBytes(StandardCharsets.ISO_8859_1);
    }

    /** zeros on the left up to n characters */
    public static String leftZeros(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = s.length(); i < n; i++) sb.append('0');
        return sb.append(s).toString();
    }

    private static String last(String s, int n) {
        return s.length() > n ? s.substring(s.length() - n) : s;
    }

    /** the REP-P series of an establishment: "RP" + CNPJ (14) or CPF (11); null without a document */
    public static String companySerial(String cnpj, String cpf) {
        String c = cnpj(cnpj), p = digits(cpf);
        String d = c.length() == 14 ? c : p.length() == 11 ? p : "";
        return d.isEmpty() ? null : "RP" + d;
    }
}
