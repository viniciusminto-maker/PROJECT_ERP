package com.projecterp.ponto.services.nr1;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.nr1.Nr1DAO;
import com.projecterp.ponto.dtos.nr1.Nr1BandDTO;
import com.projecterp.ponto.dtos.nr1.Nr1DayDTO;
import com.projecterp.ponto.dtos.nr1.Nr1MonitorDTO;
import com.projecterp.ponto.dtos.nr1.Nr1PersonDTO;
import com.projecterp.ponto.dtos.nr1.Nr1PersonHistoryDTO;
import com.projecterp.ponto.dtos.nr1.Nr1PersonRefDTO;
import com.projecterp.ponto.dtos.nr1.Nr1SeriesDayDTO;
import com.projecterp.ponto.dtos.nr1.Nr1SummaryDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TraitsDTO;
import com.projecterp.ponto.dtos.nr1.Nr1WindowDTO;
import com.projecterp.ponto.enums.Nr1TrendState;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * The NR-1 monitor (team by day) and the history of one employee. INV-CLASS-001: the emotional index is SENSITIVE
 * personal data (LGPD art. 11), classification RESTRICTED: only the master user sees it and every query is written in
 * the operations log (action "C", created by the migration db/base/V45). Only employees of companies with the NR-1
 * switched on are shown in the monitor. No transaction: the reads are single statements and the query log must be
 * written even when nothing is found.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Nr1PanelService {
    /** a period of the monitor is at most this many days */
    static final int MAX_PERIOD_DAYS = 400;

    /** the person history goes this many days back from its end when no start is given */
    static final int HISTORY_DAYS_BACK = 89;

    static final int DEFAULT_HOURS = 24;
    static final int MAX_HOURS = 240;

    static final String MODE_24H = "24h";
    static final String MODE_DAY = "day";

    /** a person without index sorts after everybody (indexes go up to 100) */
    private static final double NO_INDEX_ORDER = 101;

    /** the old toISOString format of the reading times (UTC with milliseconds) */
    static final DateTimeFormatter ISO_UTC =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final Nr1DAO nr1;
    private final AuditDAO audit;
    private final JsonMapper json;

    /* ---------------- monitor ---------------- */

    /** the team monitor of the period (from..to, "yyyy-mm-dd"), with the optional filters */
    public Nr1MonitorDTO monitor(
            String from,
            String to,
            String window,
            Integer hours,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            Integer personId,
            CredentialsDTO who) {
        checkSensitiveAccess(who, "MONITOR " + from + " A " + to);
        LocalDate begin = date(from), end = date(to);
        if (from.compareTo(to) > 0) throw new BusinessException("A data inicial não pode ser maior que a final.");
        if (ChronoUnit.DAYS.between(begin, end) > MAX_PERIOD_DAYS)
            throw new BusinessException("Escolha um período de até 13 meses.");
        boolean rolling = !MODE_DAY.equals(lower(window, MODE_24H));
        int h = hours(hours);
        List<Nr1Engine.StoredReading> readings =
                readPeriod(begin, end, rolling ? h : null, companyId, departmentId, jobTitleId, personId);
        Set<Integer> active = nr1.activePeople();
        readings.removeIf(l -> !active.contains(l.personId()));
        Map<Integer, Nr1Engine.PersonIndex> byPerson = Nr1Engine.consolidate(readings);
        Map<Integer, Nr1DAO.PersonRow> registered = new HashMap<>();
        if (!byPerson.isEmpty())
            for (Nr1DAO.PersonRow p : nr1.people(byPerson.keySet())) registered.put(p.personId(), p);

        List<Nr1SeriesDayDTO> series = series(byPerson, begin, end);
        List<Nr1PersonDTO> items = new ArrayList<>();
        for (Nr1Engine.PersonIndex l : byPerson.values()) items.add(personItem(l, registered.get(l.personId())));
        items.sort(Comparator.comparingDouble(i -> i.index() == null ? NO_INDEX_ORDER : i.index()));

        Instant now = Instant.now();
        Nr1WindowDTO w = rolling
                ? new Nr1WindowDTO(
                        MODE_24H,
                        h,
                        ISO_UTC.format(now.minus(h, ChronoUnit.HOURS)),
                        ISO_UTC.format(now),
                        readings.size())
                : new Nr1WindowDTO(MODE_DAY, null, from, to, readings.size());
        return new Nr1MonitorDTO(
                from,
                to,
                w,
                Nr1Engine.WARNING,
                Nr1Engine.PARAMETERS,
                Nr1Engine.BANDS,
                summary(items, series, readings.size()),
                series,
                items);
    }

    /** the daily team series over the calendar days of the period (days without readings are left out) */
    private static List<Nr1SeriesDayDTO> series(
            Map<Integer, Nr1Engine.PersonIndex> byPerson, LocalDate begin, LocalDate end) {
        Map<String, List<Nr1DayDTO>> byDay = new LinkedHashMap<>();
        for (Nr1Engine.PersonIndex l : byPerson.values())
            for (Nr1DayDTO d : l.days())
                byDay.computeIfAbsent(d.day(), k -> new ArrayList<>()).add(d);
        List<Nr1SeriesDayDTO> series = new ArrayList<>();
        for (LocalDate dt = begin; !dt.isAfter(end); dt = dt.plusDays(1)) {
            String day = DateUtils.iso(dt);
            List<Nr1DayDTO> l = byDay.getOrDefault(day, List.of());
            if (!l.isEmpty()) series.add(seriesDay(day, l));
        }
        return series;
    }

    private static Nr1SeriesDayDTO seriesDay(String day, List<Nr1DayDTO> l) {
        List<Double> idx = new ArrayList<>();
        for (Nr1DayDTO d : l) idx.add(d.index());
        idx.sort(Double::compare);
        double sum = 0;
        for (double x : idx) sum += x;
        int n = idx.size();
        double median = n % 2 == 1 ? idx.get((n - 1) / 2) : (idx.get(n / 2 - 1) + idx.get(n / 2)) / 2;
        double stability = 0;
        for (Nr1DayDTO d : l) stability += d.stability() == null ? d.index() : d.stability();
        int readings = 0;
        for (Nr1DayDTO d : l) readings += d.readings().size();
        return new Nr1SeriesDayDTO(
                day,
                l.size(),
                Nr1Engine.round(sum / n),
                Nr1Engine.round(median),
                Nr1Engine.round(idx.getFirst()),
                Nr1Engine.round(idx.getLast()),
                Nr1Engine.round(stability / l.size()),
                (int) l.stream().filter(d -> d.level() >= Nr1Engine.ALERT_LEVEL).count(),
                (int) l.stream().filter(d -> d.level() == 0).count(),
                readings);
    }

    private static Nr1PersonDTO personItem(Nr1Engine.PersonIndex l, Nr1DAO.PersonRow c) {
        List<Nr1DayDTO> days = l.days();
        Double lastStability = days.isEmpty() ? null : days.getLast().stability();
        return new Nr1PersonDTO(
                l.personId(),
                c != null && c.name() != null && !c.name().isEmpty() ? c.name() : "#" + l.personId(),
                c == null ? null : c.badge(),
                c == null ? null : c.companyId(),
                c == null ? null : c.companyName(),
                c == null ? null : c.departmentId(),
                c == null ? null : c.departmentName(),
                c == null ? null : c.jobTitleId(),
                c == null ? null : c.jobTitleName(),
                c != null && c.dismissed(),
                l.index(),
                l.band().label(),
                l.band().color(),
                l.band().level(),
                l.band().advice(),
                l.trend(),
                days,
                l.totalReadings(),
                l.lastDay(),
                lastStability,
                l.daysToObserve(),
                l.daysBelow80());
    }

    private static Nr1SummaryDTO summary(List<Nr1PersonDTO> items, List<Nr1SeriesDayDTO> series, int readings) {
        Nr1SeriesDayDTO lastDay = series.isEmpty() ? null : series.getLast();
        Double average = null;
        if (!items.isEmpty()) {
            double s = 0;
            for (Nr1PersonDTO i : items) s += i.index() == null ? 0 : i.index();
            average = s / items.size();
        }
        Nr1BandDTO f = average == null ? null : Nr1Engine.band(average);
        int cutoff = series.size() / 2;
        Double teamTrend = series.size() >= 4
                ? Nr1Engine.round(
                        averageOf(series.subList(cutoff, series.size())) - averageOf(series.subList(0, cutoff)))
                : null;
        return new Nr1SummaryDTO(
                items.size(),
                readings,
                Nr1Engine.round(average),
                f == null ? null : f.label(),
                f == null ? null : f.color(),
                f == null ? null : f.level(),
                f == null ? null : f.advice(),
                lastDay == null ? null : lastDay.stability(),
                (int) items.stream()
                        .filter(i -> i.level() >= Nr1Engine.ALERT_LEVEL)
                        .count(),
                (int) items.stream().filter(i -> i.level() == 0).count(),
                (int) items.stream()
                        .filter(i -> i.trend().state() == Nr1TrendState.WORSENING)
                        .count(),
                (int) items.stream()
                        .filter(i -> i.trend().state() == Nr1TrendState.IMPROVING)
                        .count(),
                teamTrend,
                lastDay == null ? null : lastDay.day());
    }

    private static double averageOf(List<Nr1SeriesDayDTO> a) {
        if (a.isEmpty()) return 0;
        double s = 0;
        for (Nr1SeriesDayDTO d : a) s += d.average();
        double m = s / a.size();
        return Double.isNaN(m) ? 0 : m;
    }

    /* ---------------- one employee ---------------- */

    /** the history of one employee: from..to ("yyyy-mm-dd"; to = today and from = 89 days before when not valid) */
    public Nr1PersonHistoryDTO person(
            int personId, String from, String to, String window, Integer hours, CredentialsDTO who) {
        checkSensitiveAccess(who, "COLABORADOR " + personId);
        if (!nr1.activeForPerson(personId))
            throw new ForbiddenException("O NR-1 está desligado para a empresa deste colaborador.", "NR1_OFF");
        LocalDate end = Objects.requireNonNullElse(DateUtils.parseIsoOrNull(to), DateUtils.todayDate());
        LocalDate begin = Objects.requireNonNullElse(DateUtils.parseIsoOrNull(from), end.minusDays(HISTORY_DAYS_BACK));
        boolean rolling = MODE_24H.equals(lower(window, MODE_DAY));
        int h = hours(hours);
        List<Nr1Engine.StoredReading> readings = readPeriod(begin, end, rolling ? h : null, null, null, null, personId);
        Nr1Engine.PersonIndex l = Nr1Engine.consolidate(readings).get(personId);
        Nr1DAO.PersonName p = nr1.person(personId);
        String fromText = DateUtils.iso(begin), toText = DateUtils.iso(end);
        return new Nr1PersonHistoryDTO(
                fromText,
                toText,
                Nr1Engine.WARNING,
                Nr1Engine.PARAMETERS,
                Nr1Engine.BANDS,
                rolling
                        ? new Nr1WindowDTO(MODE_24H, h, null, null, null)
                        : new Nr1WindowDTO(MODE_DAY, null, fromText, toText, null),
                new Nr1PersonRefDTO(
                        personId,
                        p != null && p.name() != null && !p.name().isEmpty() ? p.name() : "#" + personId,
                        p == null ? null : p.badge()),
                l == null ? null : l.index(),
                l == null ? null : l.band().label(),
                l == null ? null : l.band().color(),
                l == null ? null : l.band().level(),
                l == null ? null : l.band().advice(),
                l == null ? null : l.trend(),
                l == null ? List.of() : l.days(),
                l == null ? 0 : l.totalReadings());
    }

    /* ---------------- shared steps ---------------- */

    /** only the master sees the index; the query is logged (the log does not stop the master's query) */
    private void checkSensitiveAccess(CredentialsDTO who, String what) {
        if (!who.master())
            throw new ForbiddenException(
                    "O índice emocional do NR-1 é dado pessoal sensível (uso restrito): só o usuário master pode"
                            + " consultar.",
                    "FORBIDDEN");
        try {
            String text = "NR-1 CONSULTA (DADO SENSIVEL) " + what + " POR " + who.login();
            audit.log(who, "C", "FACE_NR1_API", text.length() > 4000 ? text.substring(0, 4000) : text);
        } catch (RuntimeException e) {
            log.warn("NR-1 sensitive query not logged: {}", ExUtils.formatEx(e));
        }
    }

    /** the readings of the period: the rolling window of the last hours, else the calendar days; then the filters */
    private List<Nr1Engine.StoredReading> readPeriod(
            LocalDate begin,
            LocalDate end,
            Integer hours,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            Integer personId) {
        List<Nr1DAO.ReadingRow> rows =
                hours != null ? nr1.readingsLastHours(hours, personId) : nr1.readingsByDay(begin, end, personId);
        List<Nr1Engine.StoredReading> list = new ArrayList<>();
        for (Nr1DAO.ReadingRow r : rows) list.add(storedReading(r));
        if (companyId != null || departmentId != null || jobTitleId != null) {
            Set<Integer> ok = nr1.filteredPeople(companyId, departmentId, jobTitleId);
            list.removeIf(l -> !ok.contains(l.personId()));
        }
        return list;
    }

    /** a database row -> a reading: the stored numbers, else the ones in the JSON; the measures from the JSON */
    Nr1Engine.StoredReading storedReading(Nr1DAO.ReadingRow r) {
        JsonNode l = parse(r.json());
        JsonNode med = l.path("medidas");
        Double ruler = num(med.get("regua"));
        Double confidence = num(l.get("confianca"));
        Double smile = ruler != null && ruler == Nr1Engine.RULER ? num(med.get("sorriso")) : num(l.get("sorriso"));
        Nr1Engine.Measures measures = new Nr1Engine.Measures(
                ruler,
                num(med.get("bocaCurvaRel")),
                num(med.get("olhoRel")),
                num(med.get("sobraRel")),
                num(med.get("sobRel")),
                num(med.get("bocaAbertRel")),
                smile,
                num(med.get("rugaRel")),
                null,
                confidence,
                null);
        return new Nr1Engine.StoredReading(
                r.serial(),
                r.personId(),
                r.takenAt() == null ? null : ISO_UTC.format(r.takenAt().atZone(Constants.ZONE)),
                r.source(),
                stored(r.serenity(), l.get("serenidade")),
                stored(r.sadness(), l.get("tristeza")),
                stored(r.tension(), l.get("tensao")),
                stored(r.fatigue(), l.get("fadiga")),
                stored(r.stress(), l.get("estresse")),
                smile,
                traits(l.get("tracos")),
                confidence == null ? 1.0 : confidence,
                measures);
    }

    private JsonNode parse(String text) {
        if (text == null || text.isEmpty()) return json.createObjectNode();
        try {
            JsonNode n = json.readTree(text);
            return n == null || !n.isObject() ? json.createObjectNode() : n;
        } catch (RuntimeException e) {
            return json.createObjectNode();
        }
    }

    private static Nr1TraitsDTO traits(JsonNode t) {
        if (t == null || !t.isObject()) return null;
        return new Nr1TraitsDTO(
                num(t.get("bocaCurva")),
                num(t.get("bocaAbertura")),
                num(t.get("olhoAbertura")),
                num(t.get("sobraSobrancelha")),
                num(t.get("sobrancelhaOlho")),
                num(t.get("rugaTesta")));
    }

    /** a real column as its decimal text (72.3, not 72.30000305), else the JSON value */
    private static Double stored(Float column, JsonNode fallback) {
        return column != null ? Double.valueOf(Float.toString(column)) : num(fallback);
    }

    /** a JSON number as the stored data was always read (Nr1ReadingService.num) */
    static Double num(JsonNode n) {
        return Nr1ReadingService.num(n);
    }

    /** a valid "yyyy-mm-dd" (else 422 with the message of the screen) */
    private static LocalDate date(String s) {
        return DateUtils.parseIsoOrThrow(s, () -> new BusinessException("Informe a data inicial e a final."));
    }

    /** 1..240 hours, 24 when absent or 0 */
    static int hours(Integer h) {
        int v = h == null || h == 0 ? DEFAULT_HOURS : h;
        return Math.max(1, Math.min(MAX_HOURS, v));
    }

    private static String lower(String s, String def) {
        return (s == null || s.isEmpty() ? def : s).toLowerCase(Locale.ROOT);
    }
}
