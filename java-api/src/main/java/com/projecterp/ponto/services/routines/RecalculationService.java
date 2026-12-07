package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.routines.RoutinesDAO;
import com.projecterp.ponto.dao.routines.RoutinesDAO.EmployeeRow;
import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.dtos.routines.RecalculationDTO;
import com.projecterp.ponto.dtos.routines.RoutineEmployeeDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> recalculation: the employees of the filters (company, calendar, list) recalculated in background, one
 * transaction per employee, in the period (at most 400 days, never a future day) or in the bands of loose days. Also the
 * employee list of the routine screens.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecalculationService {
    /** a period longer than this many days (end - start) is refused */
    static final int MAX_PERIOD_DAYS = 400;

    /** at most this many employees chosen one by one */
    static final int MAX_EMPLOYEES = 5000;

    static final String TYPE = "recalculation";

    private final RoutinesDAO routines;
    private final CalculationRoutinesDAO engine;
    private final RoutineJobsService jobs;
    private final RoutineStepsService steps;
    private final CompanyScopeService scope;
    private final AuditDAO audit;

    /** active employees of the company/calendar inside the caller's companies */
    @Transactional(readOnly = true)
    public List<RoutineEmployeeDTO> employees(Integer companyId, Integer calendarId, CredentialsDTO who) {
        return routines.activeEmployees(companyId, null, calendarId, who.companyIds()).stream()
                .map(e -> new RoutineEmployeeDTO(e.id(), e.name(), e.badge(), e.companyId(), e.openPeriodStart()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RecalculationDTO.Result start(RecalculationDTO.Request body, CredentialsDTO who) {
        scope.checkCompany(who, body.companyId());
        scope.checkPersons(who, body.employeeIds());
        if (!engine.routineExists(CalculationRoutinesDAO.COMPUTE))
            throw new BusinessException("O motor de cálculo não está instalado nesta base.");
        List<Period> bands = bands(body);
        List<EmployeeRow> list = routines.activeEmployees(
                body.companyId(), chosen(body.employeeIds()), body.calendarId(), who.companyIds());
        if (list.isEmpty()) throw new BusinessException("Nenhum colaborador ativo para recalcular.");
        LocalDate begin = bands.getFirst().start(), end = bands.getLast().end();
        int closed = (int) list.stream()
                .filter(p -> p.openPeriodStart() != null && begin.isBefore(p.openPeriodStart()))
                .count();
        JobDTO job = jobs.start(
                who,
                TYPE,
                j -> {
                    j.total(list.size());
                    j.message("Recalculando " + list.getFirst().name() + "…");
                },
                j -> run(j, list, bands, closed, who));
        return new RecalculationDTO.Result(
                job, bands.stream().map(b -> new PeriodDTO(b.start(), b.end())).toList(), list.size(), closed);
    }

    /* ------------------------------------------------------------------ steps */

    /** the bands to recalculate: the loose days, or the period cut at today */
    static List<Period> bands(RecalculationDTO.Request body) {
        LocalDate today = DateUtils.todayDate();
        List<Period> bands;
        if (body.dates() != null) bands = RoutinesTexts.bandsOf(RoutinesTexts.validDates(body.dates()), today);
        else {
            if (body.start() == null || body.end() == null)
                throw new BusinessException("Informe a data inicial e a final.");
            if (body.start().isAfter(body.end()))
                throw new BusinessException("A data inicial não pode ser maior que a final.");
            if (ChronoUnit.DAYS.between(body.start(), body.end()) > MAX_PERIOD_DAYS)
                throw new BusinessException("Período muito grande: use até 13 meses por vez.");
            LocalDate end = body.end().isAfter(today) ? today : body.end();
            bands = body.start().isAfter(end) ? List.of() : List.of(new Period(body.start(), end));
        }
        if (bands.isEmpty())
            throw new BusinessException(
                    "Nada a recalcular: só dias que já passaram são calculados (dia futuro nunca é calculado).");
        return bands;
    }

    /** the employees chosen one by one (repeated ones once, at most 5000); null = no list */
    private static List<Integer> chosen(List<Integer> ids) {
        if (ids == null) return null;
        List<Integer> l = new ArrayList<>(new LinkedHashSet<>(ids));
        l.removeIf(java.util.Objects::isNull);
        return l.size() > MAX_EMPLOYEES ? l.subList(0, MAX_EMPLOYEES) : l;
    }

    private String run(
            RoutineJobsService.Job j, List<EmployeeRow> list, List<Period> bands, int closed, CredentialsDTO who) {
        boolean first = true;
        for (EmployeeRow p : list) {
            if (!first) j.message("Recalculando " + p.name() + "…");
            first = false;
            try {
                steps.recalculateEmployee(p.id(), bands);
            } catch (RuntimeException e) {
                j.error(p.id(), p.name(), e);
            }
            j.oneDone();
        }
        LocalDate begin = bands.getFirst().start(), end = bands.getLast().end();
        int errors = j.errorCount();
        audit.log(
                who,
                "U",
                "HS_TB_01320",
                RoutinesTexts.cut("RECALCULO " + DateUtils.br(begin) + " A " + DateUtils.br(end) + " (" + bands.size()
                        + " FAIXA(S)); " + list.size() + " COLABORADOR(ES); " + errors + " ERRO(S)"));
        return "Recalculado " + DateUtils.br(begin) + (!begin.equals(end) ? " a " + DateUtils.br(end) : "") + ": "
                + (list.size() - errors) + " de " + list.size() + " colaborador(es)."
                + (closed != 0
                        ? " " + closed
                                + " colaborador(es) têm dias em período JÁ FECHADO: para o resumo e o banco de horas"
                                + " refletirem, reabra o período no Fechamento e feche de novo."
                        : "")
                + (errors != 0 ? " " + errors + " com erro." : "");
    }
}
