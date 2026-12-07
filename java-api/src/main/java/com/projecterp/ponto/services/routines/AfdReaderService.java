package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.exceptions.BusinessException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/*
 * Reads an AFD file: Portaria 1510 (type 3 with PIS) or Portaria 671 (type 3 REP-C with CPF and type 7 REP-P).
 * Header (type 1): series of the clock (17 digits), CNPJ and company name. Punches without a valid date or without
 * PIS/CPF are counted as ignored.
 */
@Service
public class AfdReaderService {
    public static final String LAYOUT_671 = "Portaria 671";
    public static final String LAYOUT_1510 = "Portaria 1510";

    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}\\z"),
            SERIAL = Pattern.compile("^\\d{17}\\z"),
            NSR = Pattern.compile("^\\d{9}\\z"),
            ZEROS = Pattern.compile("^0+\\z"),
            R671 = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2})(?::(\\d{2}))?"),
            R1510 = Pattern.compile("^(\\d{2})(\\d{2})(\\d{4})(\\d{2})(\\d{2})(\\d{12})");

    private static final DateTimeFormatter PUNCH_TIME =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    /** a punch of the file: NSR (9 digits), date-time, PIS or CPF */
    public record Punch(String nsr, LocalDateTime dateTime, Long pis, String cpf) {}

    /** the file read */
    public record AfdFile(
            String serial, String cnpj, String companyName, String layout, List<Punch> punches, int ignored) {}

    public AfdFile read(String text) {
        List<String> rows = rows(text);
        if (rows.isEmpty()) throw new BusinessException("Arquivo vazio.");
        String head = rows.stream()
                .filter(l -> slice(l, 9, 10).equals("1"))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Não é um AFD: falta o cabeçalho (registro tipo 1)."));
        boolean p671 = DATE.matcher(slice(head, 206, 216)).find();
        String serial = (p671 ? slice(head, 189, 206) : slice(head, 187, 204)).strip();
        if (!SERIAL.matcher(serial).find())
            throw new BusinessException("Não achei o número do REP (17 dígitos) no cabeçalho do AFD.");
        String cnpj = slice(head, 11, 25).strip();
        String companyName = (p671 ? slice(head, 39, 189) : slice(head, 37, 187)).strip();
        List<Punch> punches = new ArrayList<>();
        int ignored = 0;
        for (String l : rows) {
            String type = slice(l, 9, 10), nsr = slice(l, 0, 9);
            if (!NSR.matcher(nsr).find() || !(type.equals("3") || type.equals("7"))) continue;
            Punch p = punch(l, type, nsr);
            if (p != null) punches.add(p);
            else ignored++;
        }
        return new AfdFile(serial, cnpj, companyName, p671 ? LAYOUT_671 : LAYOUT_1510, punches, ignored);
    }

    /** the non-empty lines, without the trailing spaces */
    private static List<String> rows(String text) {
        List<String> rows = new ArrayList<>();
        for (String l : (text == null ? "" : text).split("\\r?\\n", -1)) {
            String x = l.stripTrailing();
            if (!x.isEmpty()) rows.add(x);
        }
        return rows;
    }

    /** a type 3/7 line as a punch; null when the date or the PIS/CPF is not valid */
    private static Punch punch(String line, String type, String nsr) {
        String dt = null;
        Long pis = null;
        String cpf = null;
        Matcher x = R671.matcher(slice(line, 10, 34));
        if (x.find()) {
            dt = x.group(1) + " " + x.group(2) + ":" + (x.group(3) != null ? x.group(3) : "00");
            cpf = cpfOf(slice(line, 34, 46));
        } else if (type.equals("3") && (x = R1510.matcher(slice(line, 10, 34))).find()) {
            dt = x.group(3) + "-" + x.group(2) + "-" + x.group(1) + " " + x.group(4) + ":" + x.group(5) + ":00";
            long n = Long.parseLong(x.group(6));
            pis = n != 0 ? n : null;
        }
        if (dt == null || (pis == null && cpf == null)) return null;
        try {
            return new Punch(nsr, LocalDateTime.parse(dt, PUNCH_TIME), pis, cpf);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static String cpfOf(String s) {
        String d = s.replaceAll("[^0-9]", "");
        if (d.isEmpty() || ZEROS.matcher(d).find()) return null;
        return d.length() == 12 && d.charAt(0) == '0' ? d.substring(1) : d;
    }

    /** substring clamped to the text (the old slice) */
    private static String slice(String s, int begin, int end) {
        int b = Math.min(begin, s.length()), e = Math.min(end, s.length());
        return b >= e ? "" : s.substring(b, e);
    }
}
