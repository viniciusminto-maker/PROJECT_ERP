package com.projecterp.ponto.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

/*
 * Time of a punch sent by a device, pure Java:
 *   - with an offset (UTC "Z" or +hh:mm) it becomes the local time of the business zone (the column has no zone);
 *   - accepted window: up to 10 min ahead of the server and up to 31 days back (offline queue);
 *   - an app punch older than the offline limit is marked offline in the ARP.
 */
public final class PunchTimeRules {
    private PunchTimeRules() {}

    /** a device clock may be at most this much ahead */
    public static final Duration MAX_AHEAD = Duration.ofMinutes(10);

    /** an offline punch may be at most this old (older: post it in the timesheet) */
    public static final Duration MAX_AGE = Duration.ofDays(31);

    private static final Pattern WITH_OFFSET = Pattern.compile("(Z|[+-]\\d\\d:?\\d\\d)\\z");

    /** the local time of the text (with or without offset), to the second; null when it is not a date-time */
    public static LocalDateTime parse(String text, ZoneId zone) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        try {
            if (WITH_OFFSET.matcher(t).find()) {
                String iso = t.replace(' ', 'T').replaceFirst("([+-]\\d\\d)(\\d\\d)\\z", "$1:$2");
                return OffsetDateTime.parse(iso)
                        .atZoneSameInstant(zone)
                        .toLocalDateTime()
                        .truncatedTo(ChronoUnit.SECONDS);
            }
            return LocalDateTime.parse(t.replace(' ', 'T')).truncatedTo(ChronoUnit.SECONDS);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** the reason the punch time is refused, or null when it is inside the window */
    public static String outsideWindow(LocalDateTime punch, LocalDateTime now) {
        if (punch == null) return "hora da batida inválida";
        if (Duration.between(now, punch).compareTo(MAX_AHEAD) > 0)
            return "hora da batida no futuro (confira a data e a hora do aparelho)";
        if (Duration.between(punch, now).compareTo(MAX_AGE) > 0)
            return "batida com mais de 31 dias: lance pelo tratamento de ponto";
        return null;
    }

    /** offline flag of an app punch: sent as offline, or (not told) older than the limit */
    public static boolean offline(Boolean sent, LocalDateTime punch, LocalDateTime now, long limitMillis) {
        if (Boolean.TRUE.equals(sent)) return true;
        if (sent == null && punch != null) return Duration.between(punch, now).toMillis() > limitMillis;
        return false;
    }
}
