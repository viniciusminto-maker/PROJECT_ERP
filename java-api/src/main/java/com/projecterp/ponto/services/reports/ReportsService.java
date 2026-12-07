package com.projecterp.ponto.services.reports;

import com.projecterp.ponto.dao.reports.ReportsDAO;
import com.projecterp.ponto.dao.reports.ReportsDAO.ClosureRow;
import com.projecterp.ponto.dao.reports.ReportsDAO.TimeCardHeaderRow;
import com.projecterp.ponto.dtos.reports.ClosureReportDTO;
import com.projecterp.ponto.dtos.reports.HourBankReportDTO;
import com.projecterp.ponto.dtos.reports.OccurrencesReportDTO;
import com.projecterp.ponto.dtos.reports.ReportFiltersDTO;
import com.projecterp.ponto.dtos.reports.ReportRequestDTO;
import com.projecterp.ponto.dtos.reports.TimeCardReportDTO;
import com.projecterp.ponto.dtos.reports.TotalsReportDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.GridService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Reports: the filters of the screen, time card, closure, occurrences, totals and hour bank. Each report runs in a
 * transaction that ends in rollback (the report functions create temporary tables). The employees come from the filters
 * (company, department, job title, list, dismissed), inside the caller's companies, at most 300 per report.
 */
@Service
@RequiredArgsConstructor
public class ReportsService {
    static final int MAX_EMPLOYEES = 300;
    static final int TIME_CARD_MAX_DAYS = 62;
    static final int REPORT_MAX_DAYS = 400;

    private final ReportsDAO reports;
    private final GridService grid;
    private final CompanyScopeService scope;

    /* ------------------------------------------------------------------ filters */

    @Transactional(readOnly = true)
    public ReportFiltersDTO filters(CredentialsDTO who) {
        return new ReportFiltersDTO(
                reports.companies(who.companyIds()).stream()
                        .map(c -> new ReportFiltersDTO.Company(
                                c.id(),
                                c.code(),
                                c.description(),
                                c.start() == null ? null : c.start().toLocalDate(),
                                c.end() == null ? null : c.end().toLocalDate()))
                        .toList(),
                reports.departments().stream()
                        .map(d -> new ReportFiltersDTO.Department(d.id(), d.code(), d.description()))
                        .toList(),
                reports.jobTitles().stream()
                        .map(c -> new ReportFiltersDTO.JobTitle(c.id(), c.code(), c.description()))
                        .toList(),
                reports.employees(who.companyIds()).stream()
                        .map(p -> new ReportFiltersDTO.Employee(
                                p.id(),
                                p.name(),
                                p.badge(),
                                p.companyId(),
                                p.departmentId(),
                                p.jobTitleId(),
                                p.dismissed()))
                        .toList());
    }

    /* ------------------------------------------------------------------ time card */

    @Transactional
    public TimeCardReportDTO timeCard(ReportRequestDTO b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        PeriodDTO period = period(b, TIME_CARD_MAX_DAYS);
        List<Integer> ids = employees(b, who);
        Map<Integer, TimeCardHeaderRow> headers = new HashMap<>();
        for (TimeCardHeaderRow h : reports.timeCardHeaders(ReportFormat.employeesXml(ids)))
            headers.put(h.employeeId(), h);
        List<TimeCardReportDTO.TimeCard> cards = new ArrayList<>();
        for (Integer id : ids) cards.add(timeCardOf(id, headers.get(id), period));
        return new TimeCardReportDTO(period, cards);
    }

    private TimeCardReportDTO.TimeCard timeCardOf(int id, TimeCardHeaderRow h, PeriodDTO p) {
        GridDTO g = grid.build(id, p.start(), p.end(), false);
        List<TimeCardReportDTO.SummaryLine> summary = reports.timeCardSummary(p.start(), p.end(), id).stream()
                .map(r -> new TimeCardReportDTO.SummaryLine(
                        r.code(), r.description(), r.type(), r.value() == null ? BigDecimal.ZERO : r.value()))
                .toList();
        List<TimeCardReportDTO.Justification> justifications =
                reports.timeCardJustifications(p.start(), p.end(), id).stream()
                        .map(j -> new TimeCardReportDTO.Justification(j.date(), j.code(), j.description()))
                        .toList();
        return new TimeCardReportDTO.TimeCard(
                header(h, g.employee()),
                g.columns(),
                g.totals(),
                g.otherTotals(),
                g.days(),
                summary,
                justifications,
                hourBank(id, g.employee().admissionDate(), p));
    }

    /** the hour bank of the period (from the admission when it falls inside); null when all zero or it fails */
    private TimeCardReportDTO.HourBank hourBank(int id, LocalDate admission, PeriodDTO p) {
        LocalDate start = admission != null && admission.isAfter(p.start()) && !admission.isAfter(p.end())
                ? admission
                : p.start();
        ReportsDAO.HourBankRow x = reports.inSavepoint(() -> reports.timeCardHourBank(start, p.end(), id));
        if (x == null) return null;
        TimeCardReportDTO.HourBank bh = new TimeCardReportDTO.HourBank(
                orZero(x.previous()), orZero(x.credit()), orZero(x.debit()), orZero(x.balance()));
        boolean allZero =
                Stream.of(bh.previous(), bh.credit(), bh.debit(), bh.balance()).allMatch(v -> v.signum() == 0);
        return allZero ? null : bh;
    }

    private static TimeCardReportDTO.Header header(TimeCardHeaderRow h, GridDTO.Employee e) {
        TimeCardHeaderRow c = h != null
                ? h
                : new TimeCardHeaderRow(
                        null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                        null, null);
        String cityState = joinNonEmpty("/", c.city(), c.state());
        String address = joinNonEmpty(" - ", c.address(), c.district(), cityState);
        String schedule = c.scheduleKind() != null && !c.scheduleKind().isEmpty()
                ? c.scheduleKind() + " " + ReportFormat.orEmpty(c.scheduleCode()) + " – "
                        + ReportFormat.orEmpty(c.scheduleDescription())
                : "";
        return new TimeCardReportDTO.Header(
                c.companyName() != null && !c.companyName().isEmpty() ? c.companyName() : e.company(),
                ReportFormat.orEmpty(c.companyDocument()).strip(),
                "F".equals(c.companyType()) ? "CPF" : "CNPJ",
                ReportFormat.orEmpty(c.cei()),
                address,
                schedule,
                ReportFormat.orEmpty(c.category()),
                e.name(),
                e.badge(),
                e.payrollCode(),
                e.admissionDate(),
                ReportFormat.orEmpty(c.department()),
                ReportFormat.orEmpty(c.jobTitle()),
                ReportFormat.orEmpty(c.pis()),
                ReportFormat.orEmpty(c.cpf()),
                ReportFormat.orEmpty(c.ctps()));
    }

    /* ------------------------------------------------------------------ closure */

    @Transactional
    public List<ClosureReportDTO> closure(ReportRequestDTO b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        if (b.referenceDate() == null)
            throw new BusinessException("Informe uma data dentro do período de apuração que deseja ver.");
        List<Integer> ids = employees(b, who);
        List<ClosureRow> rows = reports.closure(
                b.referenceDate(),
                !Boolean.FALSE.equals(b.summaryOnly()),
                Boolean.TRUE.equals(b.payrollOnly()),
                ReportFormat.employeesXml(ids));
        Map<String, ClosureReportDTO> people = new LinkedHashMap<>();
        for (ClosureRow x : rows) {
            ClosureReportDTO p = people.computeIfAbsent(x.badge() + "|" + x.name(), k -> closureEmployee(x));
            if (x.code() != null) p.events().add(closureEvent(x));
        }
        return new ArrayList<>(people.values());
    }

    private static ClosureReportDTO closureEmployee(ClosureRow x) {
        return new ClosureReportDTO(
                x.company(),
                x.cnpj(),
                new PeriodDTO(x.periodStart(), x.periodEnd()),
                x.department(),
                x.badge(),
                x.payrollCode(),
                x.name(),
                x.jobTitle(),
                x.status(),
                new ArrayList<>());
    }

    private static ClosureReportDTO.Event closureEvent(ClosureRow x) {
        BigDecimal value = orZero(x.value());
        boolean hours = x.valueType() == null || "H".equals(x.valueType());
        return new ClosureReportDTO.Event(
                x.code(),
                x.description(),
                value,
                x.valueType(),
                hours ? ReportFormat.hhmm(value) : ReportFormat.fixed(value, 2).replaceFirst("\\.", ","),
                x.payroll(),
                x.summary());
    }

    /* ------------------------------------------------------------------ occurrences */

    @Transactional
    public OccurrencesReportDTO occurrences(ReportRequestDTO b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        PeriodDTO period = period(b, REPORT_MAX_DAYS);
        Set<Integer> ids = new HashSet<>(employees(b, who));
        ReportRequestDTO.OccurrenceTypes t = b.types() != null
                ? b.types()
                : new ReportRequestDTO.OccurrenceTypes(
                        null, null, null, null, null, null, null, null, null, null, null, null);
        List<OccurrencesReportDTO.Occurrence> list = reports
                .occurrences(new ReportsDAO.OccurrenceFilter(
                        period.start(),
                        period.end(),
                        orZero(b.companyId()),
                        on(t.missingPunch()),
                        yes(t.onLeave()),
                        yes(t.vacation()),
                        yes(t.dismissed()),
                        on(t.absence()),
                        on(t.overtime()),
                        orZero(b.minimumOvertime()),
                        on(t.lateness()),
                        orZero(b.minimumLateness()),
                        yes(t.dayOff()),
                        yes(t.rest()),
                        yes(t.holiday()),
                        on(t.noWorkday()),
                        on(t.scheduleDivergence())))
                .stream()
                .filter(x -> ids.contains(x.employeeId()))
                .map(x -> new OccurrencesReportDTO.Occurrence(
                        x.date(),
                        x.weekday(),
                        x.company(),
                        x.department(),
                        x.jobTitle(),
                        x.employeeId(),
                        x.badge(),
                        x.name(),
                        x.type(),
                        x.overtime() != null && x.overtime().signum() != 0 ? ReportFormat.hhmm(x.overtime()) : null))
                .sorted(Comparator.comparing(OccurrencesReportDTO.Occurrence::name, ReportFormat.TEXT)
                        .thenComparing(o -> reversedDate(o.date()), ReportFormat.TEXT))
                .toList();
        return new OccurrencesReportDTO(period, list);
    }

    /* ------------------------------------------------------------------ totals */

    @Transactional
    public TotalsReportDTO totals(ReportRequestDTO b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        PeriodDTO period = period(b, REPORT_MAX_DAYS);
        List<Integer> eventIds = b.eventIds() == null
                ? List.of()
                : b.eventIds().stream().filter(e -> e != null && e != 0).toList();
        if (eventIds.isEmpty()) throw new BusinessException("Escolha pelo menos um evento para totalizar.");
        List<Integer> ids = employees(b, who);
        String xml = ReportFormat.employeesXml(ids)
                + eventIds.stream()
                        .map(e -> "<EVENTO><ID>" + e + "</ID></EVENTO>")
                        .collect(Collectors.joining());
        List<ReportsDAO.TotalRow> rows = reports.totals(period.start(), period.end(), xml);
        List<TotalsReportDTO.Event> events = orderedEvents(eventIds);
        Map<Integer, TotalsReportDTO.Row> people = new LinkedHashMap<>();
        for (ReportsDAO.TotalRow x : rows) {
            TotalsReportDTO.Row p = people.computeIfAbsent(
                    x.employeeId(),
                    k -> new TotalsReportDTO.Row(
                            x.employeeId(),
                            x.company(),
                            ReportFormat.orEmpty(x.department()),
                            x.badge(),
                            x.name(),
                            new LinkedHashMap<>()));
            events.stream()
                    .filter(e -> Objects.equals(e.code(), x.eventCode())
                            || Objects.equals(e.description(), x.eventDescription()))
                    .findFirst()
                    .ifPresent(e -> p.values().merge(String.valueOf(e.id()), orZero(x.value()), BigDecimal::add));
        }
        List<TotalsReportDTO.Row> out = people.values().stream()
                .filter(p -> Boolean.TRUE.equals(b.showZeros())
                        || p.values().values().stream().anyMatch(v -> v.signum() != 0))
                .sorted(Comparator.comparing(TotalsReportDTO.Row::company, ReportFormat.TEXT)
                        .thenComparing(TotalsReportDTO.Row::department, ReportFormat.TEXT)
                        .thenComparing(TotalsReportDTO.Row::name, ReportFormat.TEXT))
                .toList();
        return new TotalsReportDTO(period, out, events);
    }

    /** the events asked, in the order asked (unknown ids left out) */
    private List<TotalsReportDTO.Event> orderedEvents(List<Integer> ids) {
        Map<Integer, ReportsDAO.EventRow> byId = new HashMap<>();
        for (ReportsDAO.EventRow e : reports.events(ids)) byId.put(e.id(), e);
        List<TotalsReportDTO.Event> out = new ArrayList<>();
        for (Integer id : new java.util.LinkedHashSet<>(ids)) {
            ReportsDAO.EventRow e = byId.get(id);
            if (e != null) out.add(new TotalsReportDTO.Event(e.id(), e.code(), e.description(), e.monetary()));
        }
        return out;
    }

    /* ------------------------------------------------------------------ hour bank */

    @Transactional
    public HourBankReportDTO hourBank(ReportRequestDTO b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        PeriodDTO period = period(b, REPORT_MAX_DAYS);
        Set<Integer> ids = new HashSet<>(employees(b, who));
        List<HourBankReportDTO.Row> rows =
                reports.hourBank(period.start(), period.end(), orZero(b.companyId())).stream()
                        .filter(x -> ids.contains(x.employeeId()))
                        .map(x -> new HourBankReportDTO.Row(
                                x.company(),
                                x.badge(),
                                x.name(),
                                x.department(),
                                x.jobTitle(),
                                ReportFormat.orEmpty(x.previous()).strip(),
                                ReportFormat.orEmpty(x.credit()).strip(),
                                ReportFormat.orEmpty(x.debit()).strip(),
                                ReportFormat.orEmpty(x.current()).strip(),
                                x.employeeId()))
                        .toList();
        return new HourBankReportDTO(period, rows);
    }

    /* ------------------------------------------------------------------ shared steps */

    /** the period of the report: both dates, start before end, at most maxDays days (both ends included) */
    static PeriodDTO period(ReportRequestDTO b, int maxDays) {
        if (b.start() == null || b.end() == null) throw new BusinessException("Informe a data inicial e a final.");
        if (b.start().isAfter(b.end())) throw new BusinessException("A data inicial não pode ser maior que a final.");
        if (ChronoUnit.DAYS.between(b.start(), b.end()) + 1 > maxDays)
            throw new BusinessException("Período muito grande. Use até " + maxDays + " dias.");
        return new PeriodDTO(b.start(), b.end());
    }

    /** the employees of the filters (company scope checked like the old middleware); none or more than 300 = 422 */
    List<Integer> employees(ReportRequestDTO b, CredentialsDTO who) {
        scope.checkCompany(who, b.companyId());
        scope.checkPersons(who, b.employeeIds());
        List<Integer> chosen = b.employeeIds() == null
                ? List.of()
                : b.employeeIds().stream().filter(i -> i != null && i != 0).toList();
        List<Integer> ids = reports.filteredEmployees(new ReportsDAO.EmployeeFilter(
                b.companyId(),
                b.departmentId(),
                b.jobTitleId(),
                chosen,
                Boolean.TRUE.equals(b.includeDismissed()),
                who.companyIds()));
        if (ids.isEmpty()) throw new BusinessException("Nenhum colaborador encontrado com esses filtros.");
        if (ids.size() > MAX_EMPLOYEES)
            throw new BusinessException("Os filtros trouxeram " + ids.size()
                    + " colaboradores. Filtre por empresa/departamento (máximo " + MAX_EMPLOYEES + " por vez).");
        return ids;
    }

    private static boolean on(Boolean v) {
        return !Boolean.FALSE.equals(v);
    }

    private static boolean yes(Boolean v) {
        return Boolean.TRUE.equals(v);
    }

    private static int orZero(Integer v) {
        return v == null ? 0 : v;
    }

    private static BigDecimal orZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String joinNonEmpty(String sep, String... parts) {
        return Stream.of(parts).filter(s -> s != null && !s.isEmpty()).collect(Collectors.joining(sep));
    }

    /** "dd/mm/yyyy" -> "yyyymmdd" (date order of the occurrences) */
    private static String reversedDate(String d) {
        if (d == null) return "";
        String[] p = d.split("/", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = p.length - 1; i >= 0; i--) sb.append(p[i]);
        return sb.toString();
    }
}
