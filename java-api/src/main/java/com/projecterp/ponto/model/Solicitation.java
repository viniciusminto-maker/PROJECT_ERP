package com.projecterp.ponto.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/*
 * Domain of the app solicitations (forgotten punch, allowance, medical certificate with a photo). Business rules only:
 * no HTTP, database or framework (the architecture test checks it). The caller passes "today" so the rules are testable
 * without a clock. The API speaks the English names; the database keeps the values stored today (Type.db(), Status.db()).
 */
public final class Solicitation {
    private Solicitation() {}

    /** what the employee asks; the API speaks the English name, the column keeps the value stored today (db) */
    public enum Type {
        MISSING_PUNCH("MARCACAO"),
        ALLOWANCE("ABONO"),
        MEDICAL_CERTIFICATE("ATESTADO");

        private final String db;

        Type(String db) {
            this.db = db;
        }

        /** the value written to solicitacoes_api.ds_tipo (unchanged since the first version) */
        public String db() {
            return db;
        }

        /** the type of a value sent to the API (English names only); null when unknown */
        public static Type from(String s) {
            if (s == null) return null;
            String v = s.trim().toUpperCase(java.util.Locale.ROOT);
            return Arrays.stream(values())
                    .filter(t -> t.name().equals(v))
                    .findFirst()
                    .orElse(null);
        }

        /** the type of a stored value; null when unknown (never applied as something else) */
        public static Type fromDb(String s) {
            if (s == null) return null;
            String v = s.trim().toUpperCase(java.util.Locale.ROOT);
            return Arrays.stream(values())
                    .filter(t -> t.db.equals(v) || t.name().equals(v))
                    .findFirst()
                    .orElse(null);
        }
    }

    /** PENDING -> APPLYING -> APPROVED; PENDING -> REJECTED | CANCELLED; APPLYING goes back to PENDING if nothing applied */
    public enum Status {
        PENDING("PENDENTE"),
        APPLYING("APLICANDO"),
        APPROVED("APROVADA"),
        REJECTED("RECUSADA"),
        CANCELLED("CANCELADA");

        private final String db;

        Status(String db) {
            this.db = db;
        }

        /** the value written to solicitacoes_api.ds_status (unchanged since the first version) */
        public String db() {
            return db;
        }

        /** the status of a value sent to the API (English names only); null when unknown */
        public static Status from(String s) {
            if (s == null) return null;
            String v = s.trim().toUpperCase(java.util.Locale.ROOT);
            return Arrays.stream(values())
                    .filter(t -> t.name().equals(v))
                    .findFirst()
                    .orElse(null);
        }

        /** the status of a stored value; null when unknown */
        public static Status fromDb(String s) {
            if (s == null) return null;
            String v = s.trim().toUpperCase(java.util.Locale.ROOT);
            return Arrays.stream(values())
                    .filter(t -> t.db.equals(v) || t.name().equals(v))
                    .findFirst()
                    .orElse(null);
        }
    }

    /** a business rule refused the request: the message goes to whoever asked */
    public static class Invalid extends RuntimeException {
        public Invalid(String m) {
            super(m);
        }
    }

    /** the same request is already waiting for HR (conflict) */
    public static final class Duplicate extends Invalid {
        public Duplicate() {
            super("Já existe um pedido igual para esse dia esperando o RH.");
        }
    }

    public record Photo(byte[] bytes, String type) {}

    /** a validated request, ready to be stored */
    public record NewSolicitation(
            long person,
            Type type,
            LocalDate day,
            LocalDate until,
            List<String> hours,
            String reason,
            Photo photo,
            Long event) {}

    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    public static final int MAX_PHOTO = 4 * 1024 * 1024;
    public static final int MAX_TEXT = 500;
    public static final int MIN_TEXT = 3;
    public static final int MAX_HOURS = 4;
    public static final int MAX_DAYS_SPAN = 30;
    public static final int MAX_DAYS_BACK = 120;
    public static final int MAX_DAYS_AHEAD = 60;
    public static final Set<Status> ANSWERED = Set.of(Status.APPROVED, Status.REJECTED, Status.CANCELLED);

    /** validates the employee's request (the same messages the app always showed) */
    public static NewSolicitation validate(
            long person,
            String typeTxt,
            LocalDate day,
            LocalDate untilGiven,
            List<String> hoursTxt,
            String reasonTxt,
            Photo photo,
            Long event,
            LocalDate today) {
        if (person <= 0) throw new Invalid("Colaborador não informado.");
        Type type = Type.from(typeTxt);
        if (type == null) throw new Invalid("Escolha o que você quer pedir.");
        if (day == null) throw new Invalid("Informe o dia.");
        LocalDate until = type == Type.MEDICAL_CERTIFICATE && untilGiven != null ? untilGiven : day;
        validateDates(type, day, until, today);
        List<String> hours = type == Type.MISSING_PUNCH ? hours(hoursTxt) : List.of();
        String reason = cut(reasonTxt);
        if (reason.length() < MIN_TEXT)
            throw new Invalid("Escreva o motivo (ex.: esqueci de bater na volta do almoço).");
        if (type == Type.MEDICAL_CERTIFICATE && photo == null) throw new Invalid("Tire a foto do atestado.");
        return new NewSolicitation(
                person,
                type,
                day,
                until,
                hours,
                reason,
                photo,
                type == Type.MISSING_PUNCH || event == null || event <= 0 ? null : event);
    }

    private static void validateDates(Type type, LocalDate day, LocalDate until, LocalDate today) {
        if (until.isBefore(day)) throw new Invalid("O fim do atestado é antes do início.");
        if (until.toEpochDay() - day.toEpochDay() > MAX_DAYS_SPAN) throw new Invalid("Peça no máximo 31 dias por vez.");
        if (day.isBefore(today.minusDays(MAX_DAYS_BACK)))
            throw new Invalid("Esse dia é antigo demais para pedir pelo app: fale com o RH.");
        if (type != Type.MEDICAL_CERTIFICATE && day.isAfter(today))
            throw new Invalid("Só dá para pedir por dias que já passaram (ou hoje).");
        if (day.isAfter(today.plusDays(MAX_DAYS_AHEAD))) throw new Invalid("Data muito à frente.");
    }

    private static List<String> hours(List<String> hoursTxt) {
        List<String> hours = new ArrayList<>();
        if (hoursTxt != null)
            for (String h : hoursTxt) {
                String s = h == null ? "" : h.trim();
                if (!s.isEmpty()) hours.add(s);
            }
        if (hours.isEmpty()) throw new Invalid("Informe a hora que faltou (ex.: 12:00).");
        if (hours.size() > MAX_HOURS) throw new Invalid("No máximo 4 horas por pedido.");
        for (String h : hours) if (!TIME.matcher(h).find()) throw new Invalid("Hora inválida: " + h + " (use 08:00).");
        return hours;
    }

    /** the text trimmed and cut to 500 characters */
    public static String cut(String txt) {
        return PlainText.trimTo(txt, MAX_TEXT);
    }

    /** photo of the certificate: JPEG or PNG (by the bytes, not the name), up to 4 MB; null when none came */
    public static Photo photo(byte[] b) {
        if (b == null || b.length == 0) return null;
        if (b.length > MAX_PHOTO) throw new Invalid("Foto grande demais (máx. 4 MB).");
        String type = b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8
                ? "image/jpeg"
                : b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                        ? "image/png"
                        : null;
        if (type == null) throw new Invalid("A foto precisa ser JPG ou PNG.");
        return new Photo(b, type);
    }

    /** reason of the rejection: the employee sees it in the app */
    public static String rejectionReason(String txt) {
        String r = cut(txt);
        if (r.length() < MIN_TEXT) throw new Invalid("Escreva o motivo da recusa (o colaborador vê no app).");
        return r;
    }

    /** days an allowance/certificate covers (day..until) */
    public static List<LocalDate> days(LocalDate day, LocalDate until) {
        List<LocalDate> l = new ArrayList<>();
        for (LocalDate d = day, end = until == null ? day : until; !d.isAfter(end); d = d.plusDays(1)) l.add(d);
        return l;
    }
}
