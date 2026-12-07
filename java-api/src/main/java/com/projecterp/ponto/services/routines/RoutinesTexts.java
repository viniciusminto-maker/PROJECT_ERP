package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/** Small helpers shared by the routines: the operations log size, dates as the screen writes them and date bands. */
final class RoutinesTexts {
    private RoutinesTexts() {}

    /** hs_tb_01981.ds_obs: the observation is cut at this size */
    static final int AUDIT_MAX = 500;

    static String cut(String s) {
        return TextUtils.truncate(s, AUDIT_MAX);
    }

    /** loose dates -> continuous bands, without future days (today included) */
    static List<Period> bandsOf(Collection<LocalDate> dates, LocalDate today) {
        List<Period> out = new ArrayList<>();
        for (LocalDate d : new TreeSet<>(dates)) {
            if (d.isAfter(today)) continue;
            Period last = out.isEmpty() ? null : out.getLast();
            if (last != null && last.end().plusDays(1).equals(d)) out.set(out.size() - 1, new Period(last.start(), d));
            else out.add(new Period(d, d));
        }
        return out;
    }

    /** the valid "yyyy-mm-dd" dates of a list (others ignored, as before) */
    static List<LocalDate> validDates(Collection<String> values) {
        List<LocalDate> out = new ArrayList<>();
        if (values == null) return out;
        for (String v : values) {
            LocalDate d = parse(v);
            if (d != null) out.add(d);
        }
        return out;
    }

    /** a "yyyy-mm-dd" date or null */
    static LocalDate parse(String v) {
        if (v == null || !v.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        try {
            return LocalDate.parse(v);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
