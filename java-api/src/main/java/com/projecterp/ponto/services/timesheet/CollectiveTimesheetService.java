package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dao.timesheet.CollectiveTimesheetDAO;
import com.projecterp.ponto.dao.timesheet.CollectiveTimesheetDAO.DayEvent;
import com.projecterp.ponto.dao.timesheet.CollectiveTimesheetDAO.Person;
import com.projecterp.ponto.dao.timesheet.CollectiveTimesheetDAO.PunchDay;
import com.projecterp.ponto.dtos.timesheet.CollectiveIssueDTO;
import com.projecterp.ponto.dtos.timesheet.CollectivePendingDTO;
import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.text.Collator;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Collective timesheet (read only, although a POST): the inconsistencies (missing punch, absence, late arrival, early
 * leave) of many employees in the period, ordered by name, date and type. Same rules and texts as before.
 */
@Service
@RequiredArgsConstructor
public class CollectiveTimesheetService {
    /** a period of the collective timesheet spans at most this many days (end - start) */
    static final int MAX_SPAN_DAYS = 62;

    /**
     * the kinds of inconsistency: the value sent, the code that orders the kinds of the same person and day (the old
     * code: "atraso" < "falta" < "fm" < "saida", only an order, never compared with the events) and the event category
     * (event_kinds.inconsistency_kind) that produces it
     */
    enum Kind {
        MISSING_PUNCH("missing_punch", "fm", null),
        ABSENCE("absence", "falta", InconsistencyKind.ABSENCE),
        LATE("late", "atraso", InconsistencyKind.LATE),
        EARLY_LEAVE("early_leave", "saida", InconsistencyKind.EARLY_LEAVE);

        final String value;
        final String sortKey;
        final InconsistencyKind events;

        Kind(String value, String sortKey, InconsistencyKind events) {
            this.value = value;
            this.sortKey = sortKey;
            this.events = events;
        }
    }

    private record Issue(Kind kind, CollectiveIssueDTO dto) {}

    private final CollectiveTimesheetDAO collective;
    private final CompanyScopeService scope;

    @Transactional(readOnly = true)
    public List<CollectiveIssueDTO> pending(CollectivePendingDTO b, CredentialsDTO who) {
        validate(b);
        scope.checkCompany(who, b.companyId());
        List<Person> people = collective.people(b.companyId(), b.departmentId(), b.roleId(), who.companyIds());
        if (people.isEmpty()) return List.of(); // nobody in the filter
        Map<Integer, Person> byId = new HashMap<>();
        for (Person p : people) byId.put(p.id(), p);
        List<Issue> issues = new ArrayList<>();
        CollectivePendingDTO.Types t = b.types();
        if (on(t == null ? null : t.missingPunch())) issues.addAll(missingPunches(b, byId));
        List<Kind> eventKinds = new ArrayList<>();
        if (on(t == null ? null : t.absence())) eventKinds.add(Kind.ABSENCE);
        if (on(t == null ? null : t.late())) eventKinds.add(Kind.LATE);
        if (on(t == null ? null : t.earlyLeave())) eventKinds.add(Kind.EARLY_LEAVE);
        if (!eventKinds.isEmpty()) issues.addAll(eventIssues(b, byId, eventKinds));
        Collator names = Collator.getInstance(Locale.of("pt", "BR"));
        issues.sort(Comparator.comparing((Issue x) -> String.valueOf(x.dto().name()), names)
                .thenComparing(x -> x.dto().date())
                .thenComparing(x -> x.kind().sortKey));
        return issues.stream().map(Issue::dto).toList();
    }

    private static void validate(CollectivePendingDTO b) {
        if (b.start() == null || b.end() == null) throw new BusinessException("Informe a data inicial e a final.");
        if (b.start().isAfter(b.end())) throw new BusinessException("A data inicial não pode ser maior que a final.");
        if (ChronoUnit.DAYS.between(b.start(), b.end()) > MAX_SPAN_DAYS)
            throw new BusinessException("Use um período de até 62 dias.");
    }

    /** every kind is on unless it came false */
    private static boolean on(Boolean value) {
        return !Boolean.FALSE.equals(value);
    }

    private List<Issue> missingPunches(CollectivePendingDTO b, Map<Integer, Person> byId) {
        List<Issue> out = new ArrayList<>();
        for (PunchDay x : collective.punchDays(byId.keySet(), b.start(), b.end())) {
            if (!(x.missing() > 0 || x.valid() % 2 == 1)) continue;
            String detail = x.times() != null && !x.times().isEmpty() ? "Batidas: " + x.times() : "Sem batidas";
            out.add(new Issue(
                    Kind.MISSING_PUNCH,
                    dto(byId.get(x.employeeId()), x.day(), Kind.MISSING_PUNCH, detail, x.activity(), null, null)));
        }
        return out;
    }

    private List<Issue> eventIssues(CollectivePendingDTO b, Map<Integer, Person> byId, List<Kind> kinds) {
        long lateMin = Math.max(0, b.minimumLateMinutes() == null ? 0 : b.minimumLateMinutes());
        List<Issue> out = new ArrayList<>();
        for (DayEvent x : collective.events(byId.keySet(), b.start(), b.end())) {
            String desc = x.description() == null ? "" : x.description();
            // the stored category (kept when the event is renamed); not stored: the description, as always
            InconsistencyKind category = InconsistencyKind.resolve(x.inconsistencyKind(), desc);
            Kind kind =
                    kinds.stream().filter(k -> k.events == category).findFirst().orElse(null);
            if (kind == null) continue;
            if (kind != Kind.ABSENCE && x.minutes() < lateMin) continue;
            out.add(new Issue(
                    kind,
                    dto(
                            byId.get(x.employeeId()),
                            x.day(),
                            kind,
                            desc + ": " + PeriodRules.hhmm(x.minutes()),
                            null,
                            x.eventId(),
                            x.minutes())));
        }
        return out;
    }

    private static CollectiveIssueDTO dto(
            Person p,
            java.time.LocalDate day,
            Kind kind,
            String detail,
            Integer activity,
            Integer eventId,
            Long minutes) {
        return new CollectiveIssueDTO(
                p.id(),
                day,
                kind.value,
                detail,
                activity,
                eventId,
                minutes,
                p.name(),
                p.badge(),
                p.department() == null ? "" : p.department(),
                p.companyId());
    }
}
