package com.projecterp.ponto.services.timesheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.PunchInfo;
import com.projecterp.ponto.dtos.timesheet.DaysChangeDTO;
import com.projecterp.ponto.dtos.timesheet.IncludeBatchDTO;
import com.projecterp.ponto.dtos.timesheet.IncludePunchesDTO;
import com.projecterp.ponto.dtos.timesheet.PunchHourDTO;
import com.projecterp.ponto.dtos.timesheet.RestoreDTO;
import com.projecterp.ponto.enums.PunchAction;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.enums.TimesheetDayField;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Timesheet rules with the DAOs mocked: messages, limits, company scope, the original routine and the audit user. */
class TimesheetServiceTest {
    private TimesheetDAO dao;
    private CalculationRoutinesDAO engine;
    private CompanyScopeDAO scopeDao;
    private AuditDAO audit;
    private TimesheetService service;

    private static final LocalDate DAY = LocalDate.of(2026, 10, 20);

    private static CredentialsDTO user(List<Integer> companies) {
        return new CredentialsDTO(
                1L, 7L, "rh", "acme", "s", companies, false, false, null, Set.of(), Set.of(), "10.0.0.1");
    }

    @BeforeEach
    void setUp() {
        dao = mock(TimesheetDAO.class);
        engine = mock(CalculationRoutinesDAO.class);
        scopeDao = mock(CompanyScopeDAO.class);
        audit = mock(AuditDAO.class);
        service = new TimesheetService(dao, mock(GridService.class), engine, new CompanyScopeService(scopeDao), audit);
        when(dao.controlRowId(anyInt(), any())).thenReturn(1L);
    }

    @Test
    void includePunchesValidatesAndRecalculates() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.includePunches(new IncludePunchesDTO(5, null, List.of(), null), user(null)));
        assertEquals("Informe colaborador e data.", e.getMessage());
        e = assertThrows(
                BusinessException.class,
                () -> service.includePunches(
                        new IncludePunchesDTO(5, DAY, List.of(new PunchHourDTO("25:00", 0)), null), user(null)));
        assertEquals("Hora inválida: \"25:00\". Use HH:MM, por exemplo 08:00.", e.getMessage());

        when(engine.engineAvailable()).thenReturn(true);
        var r = service.includePunches(
                new IncludePunchesDTO(5, DAY, List.of(new PunchHourDTO("08:00", 1), new PunchHourDTO(" ", 0)), 3),
                user(null));
        assertEquals("1 batida(s) incluída(s).", r.message());
        assertEquals(true, r.recalculated());
        verify(dao).insertPunch(eq(5), eq(DAY), eq(DAY.plusDays(1).atTime(8, 0)), any(), eq(3), eq("WEB"));
        verify(engine).compute(5, DAY.atStartOfDay(), DAY.atStartOfDay(), true);
    }

    @Test
    void originalRoutineGetsTheRolloverTypeAndTheReasonAfterwards() {
        when(engine.routineExists("calculo_005")).thenReturn(true);
        service.includePunches(new IncludePunchesDTO(5, DAY, List.of(new PunchHourDTO("23:30", -1)), 4), user(null));
        verify(dao).callIncludePunch(eq(5), eq(DAY), eq(23 * 60 + 30), eq("<"), any(), eq(1));
        verify(dao).setIncludedPunchReason(5, DAY.minusDays(1).atTime(23, 30), 4);
    }

    @Test
    void batchNeedsTheReasonAndPrefixesTheDay() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.includeBatch(new IncludeBatchDTO(5, null, List.of()), user(null)));
        assertEquals("Escolha a justificativa da inclusão.", e.getMessage());
        when(dao.punchReasonExists(3)).thenReturn(true);
        when(dao.punchExists(anyInt(), any())).thenReturn(true);
        e = assertThrows(
                BusinessException.class,
                () -> service.includeBatch(
                        new IncludeBatchDTO(
                                5, 3, List.of(new IncludeBatchDTO.Day(DAY, List.of(new PunchHourDTO("08:00", 0))))),
                        user(null)));
        assertEquals("20/10/2026: Já existe uma batida às 08:00 nesse dia.", e.getMessage());
    }

    @Test
    void employeeOfAnotherCompanyIsRefused() {
        when(scopeDao.countOutside(any(), any())).thenReturn(1);
        ForbiddenException f = assertThrows(
                ForbiddenException.class,
                () -> service.includePunches(
                        new IncludePunchesDTO(5, DAY, List.of(new PunchHourDTO("08:00", 0)), null), user(List.of(1))));
        assertEquals(CompanyScopeService.PERSON_DENIED, f.getMessage());
        verify(dao, never()).insertPunch(anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    void punchActionsKeepThePortaria671Rules() {
        assertThrows(NotFoundException.class, () -> service.changePunch(9, PunchAction.DELETE, null, user(null)));
        when(dao.punch(9)).thenReturn(new PunchInfo(9, 5, PunchType.ORIGINAL.value(), DAY, DAY.atTime(8, 0)));
        BusinessException e = assertThrows(
                BusinessException.class, () -> service.changePunch(9, PunchAction.DELETE, null, user(null)));
        assertEquals(
                "Batidas do relógio não podem ser excluídas (exigência da Portaria 671). Use \"Desconsiderar\".",
                e.getMessage());
        when(dao.punch(8)).thenReturn(new PunchInfo(8, 5, PunchType.ROLLOVER_NEXT.value(), DAY, DAY.atTime(8, 0)));
        e = assertThrows(
                BusinessException.class, () -> service.changePunch(8, PunchAction.DISREGARD, null, user(null)));
        assertEquals("Batida incluída manualmente: use \"Excluir\" em vez de desconsiderar.", e.getMessage());
    }

    @Test
    void restoreWritesTheRealUserInTheAudit() {
        when(dao.punch(9)).thenReturn(new PunchInfo(9, 5, PunchType.DISREGARDED.value(), DAY, DAY.atTime(8, 5)));
        when(dao.employeeName(5)).thenReturn("ANA");
        var r = service.changePunch(9, PunchAction.RESTORE, null, user(null));
        assertEquals("Batida restaurada.", r.message());
        verify(dao).setPunchType(9, PunchType.ORIGINAL);
        verify(audit)
                .log(
                        any(CredentialsDTO.class),
                        eq("U"),
                        eq("HS_TB_01310"),
                        eq("RESTAURANDO REGISTRO ( ANA ) - MARCACAO( 20/10/2026 08:05 )"));
    }

    @Test
    void dateListLimitsAndFutureDays() {
        List<LocalDate> many = new ArrayList<>(Collections.nCopies(63, DAY));
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.changeDays(TimesheetDayField.ACTIVITY, new DaysChangeDTO(5, many, 1), user(null)));
        assertEquals("Selecione no máximo 62 dias por vez.", e.getMessage());
        assertEquals(List.of(DAY), TimesheetService.dateList(List.of(DAY, DAY)));
        var future = DateUtils.todayDate().plusDays(3);
        var r = service.recalculate(5, future, future);
        assertFalse(r.recalculated());
        assertEquals("Dia futuro: nada a calcular.", r.warning());
        verify(engine, never()).importRaw(anyInt(), any(), any());
    }

    @Test
    void restoreNeedsAnOptionAndTheEngine() {
        BusinessException e = assertThrows(
                BusinessException.class, () -> service.restore(new RestoreDTO(5, List.of(DAY), null), user(null)));
        assertEquals("Marque o que deseja restaurar (batidas incluídas, horário, atividade...).", e.getMessage());
        e = assertThrows(
                BusinessException.class,
                () -> service.restore(
                        new RestoreDTO(
                                5, List.of(DAY), new RestoreDTO.Options(true, false, false, false, false, false)),
                        user(null)));
        assertEquals("A restauração usa o motor de cálculo, que ainda está em migração.", e.getMessage());
        verify(engine, never()).align(anyInt(), any(), any(), any());
        verify(dao, never()).deletePunch(anyLong());
    }
}
