package com.projecterp.ponto.model;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/*
 * The rules and limits of the PPE module that do not depend on HTTP or the database (were helpers and loose numbers of
 * the legacy PpeController: txt, whole, caOnly, PREF, RE_DATE, whenOffline...). Pure Java.
 */
public final class PpeRules {
    private PpeRules() {}

    /** the warehouse used when none is given (created by the migration db/base/V5) */
    public static final String DEFAULT_WAREHOUSE = "1";

    /* text limits (the legacy screen values are cut, not refused) */
    public static final int CODE_MAX = 40;
    public static final int DESCRIPTION_MAX = 200;
    public static final int WAREHOUSE_CODE_MAX = 30;
    public static final int WAREHOUSE_NAME_MAX = 120;
    public static final int SEARCH_MAX = 60;
    public static final int NOTES_MAX = 300;
    public static final int MOVEMENT_NOTES_MAX = 500;
    public static final int OFFLINE_ID_MAX = 60;
    public static final int LOGIN_MAX = 80;
    public static final int TERM_TEXT_MAX = 4000;
    public static final int STATUS_FILTER_MAX = 20;
    public static final int CA_MAX = 10;

    /* list limits */
    public static final int EMPLOYEES_LIMIT = 40;
    public static final int HISTORY_LIMIT = 40;
    public static final int APP_REQUESTS_LIMIT = 30;
    public static final int MOVEMENTS_LIMIT = 500;
    public static final int TRANSACTIONS_LIMIT = 60;
    public static final int INVENTORY_HISTORY_LIMIT = 30;
    public static final int MONTHLY_MONTHS_BACK = 5;

    /* business limits */
    public static final int MAX_TERMS_PER_DOWNLOAD = 300;
    public static final int MAX_PENDING_APP_REQUESTS = 5;
    public static final int MAX_APP_REQUEST_QUANTITY = 99;
    public static final int MIN_FACE_PHOTO_BYTES = 2000;
    public static final int MAX_PHOTO_BYTES = 4_000_000;
    public static final int MAX_SIGNATURE_BYTES = 1_500_000;
    public static final int MIN_MATERIAL_PHOTO_BYTES = 500;
    public static final int MAX_REPORT_PHOTOS_PER_ROW = 4;

    /* settings: defaults when the row is missing and the accepted ranges */
    public static final int DEFAULT_CA_ALERT_DAYS = 30;
    public static final int DEFAULT_REPLACEMENT_ALERT_DAYS = 7;
    public static final int CA_ALERT_DAYS_MIN = 1;
    public static final int CA_ALERT_DAYS_MAX = 365;
    public static final int REPLACEMENT_ALERT_DAYS_MAX = 90;

    /** an operation made offline in the app keeps its real time when it is at most this old (and not in the future) */
    public static final Duration OFFLINE_MAX_AGE = Duration.ofDays(30);

    public static final Duration OFFLINE_CLOCK_SKEW = Duration.ofMinutes(5);

    /** code of a movement or inventory: prefix + 6 digits (ENT-000123, INV-000045, REQ-000007) */
    public static final String INVENTORY_PREFIX = "INV";

    public static final String APP_REQUEST_PREFIX = "REQ";

    /** trimmed of every Unicode space (PlainText.trimSpaces) and cut to max characters; null = "" */
    public static String clip(String value, int max) {
        return PlainText.truncate(PlainText.trimSpacesOrEmpty(value), max);
    }

    /** clip, and null when empty */
    public static String clipOrNull(String value, int max) {
        String s = clip(value, max);
        return s.isEmpty() ? null : s;
    }

    /** upper case (pt-BR screen texts) */
    public static String upper(String value) {
        return value.toUpperCase(Locale.ROOT);
    }

    /** the CA number: digits only, without leading zeros, at most 10 digits; null when empty */
    public static String caNumber(String value) {
        if (value == null) return null;
        String s = value.replaceAll("[^0-9]", "").replaceFirst("^0+", "");
        if (s.length() > CA_MAX) s = s.substring(0, CA_MAX);
        return s.isEmpty() ? null : s;
    }

    /** prefix-000123 */
    public static String code(String prefix, int id) {
        return prefix + "-" + String.format(Locale.ROOT, "%06d", id);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** a quantity as the screen shows it (5, -2) */
    public static String quantity(long n) {
        return Long.toString(n);
    }

    /**
     * The real time of an operation made in the app WITHOUT internet: only for devices, at most 30 days in the past and
     * never more than 5 minutes in the future; null = use the server time.
     */
    public static Instant offlineMoment(String happenedAt, boolean device, Instant now, ZoneId zone) {
        if (!device || happenedAt == null || happenedAt.isBlank()) return null;
        Instant t = parseMoment(happenedAt.strip(), zone);
        if (t == null || t.isAfter(now.plus(OFFLINE_CLOCK_SKEW)) || t.isBefore(now.minus(OFFLINE_MAX_AGE))) return null;
        return t;
    }

    static Instant parseMoment(String s, ZoneId zone) {
        try {
            return OffsetDateTime.parse(s).toInstant();
        } catch (DateTimeParseException e) {
            // without an offset: local time of the business zone (as the app's Date did)
        }
        try {
            return LocalDateTime.parse(s).atZone(zone).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** "{EMPRESA}", "{ORIGEM}" and "{DESTINO}" of a term text replaced */
    public static String termText(String template, String company, String origin, String destination) {
        return (template == null ? "" : template)
                .replace("{EMPRESA}", company)
                .replace("{ORIGEM}", origin)
                .replace("{DESTINO}", destination);
    }

    /** the face similarity shown: (1 - distance) as a percentage with one decimal, never negative */
    public static double similarityPercent(double distance) {
        return Math.max(0, Math.round((1 - distance) * 1000) / 10.0);
    }

    /**
     * A completion/inventory time cut to whole milliseconds, so the time stored is exactly the one inside the hash
     * (LegacyHashFormat.isoMillis); null stays null.
     */
    public static OffsetDateTime millis(OffsetDateTime t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MILLIS);
    }

    /** "lat, lng" of the term with 5 decimals (stored with the movement; see PlainText.fixedDecimals) */
    public static String geolocation(double lat, double lng) {
        return PlainText.fixedDecimals(lat, 5) + ", " + PlainText.fixedDecimals(lng, 5);
    }

    /** "12.5" / "80" (the percentage as the legacy screen wrote it) */
    public static String percent(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }
}
