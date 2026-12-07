package com.projecterp.ponto.services.maintenance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.maintenance.BatchesDAO;
import com.projecterp.ponto.dao.maintenance.MaintenanceDAO;
import com.projecterp.ponto.dtos.maintenance.BatchSaveDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.personsextra.SituationsService;
import com.projecterp.ponto.services.personsextra.WorkdayService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The general maintenance rules of the legacy MaintenanceService, without HTTP or SQL (DAOs mocked). */
class MaintenanceServiceTest {
    private final MaintenanceDAO dao = mock(MaintenanceDAO.class);
    private final BatchesDAO batches = mock(BatchesDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final WorkdayService workday = mock(WorkdayService.class);
    private final SituationsService situations = mock(SituationsService.class);
    private final MaintenanceService service = new MaintenanceService(dao, batches, audit, scope, workday, situations);
    private static final CredentialsDTO RESTRICTED = new CredentialsDTO(
            1L,
            7L,
            "rh",
            "acme",
            "project_erp_new",
            List.of(1),
            false,
            false,
            null,
            Set.of(),
            Set.of(),
            "10.0.0.1");

    private static MaintenanceApplyDTO apply(int option, String value) {
        return new MaintenanceApplyDTO(option, List.of(5, 6, 5), value, null, null, null, null, null, null);
    }

    @Test
    void personsOutsideTheCompaniesAreLeftOutAndNoneIsARule() {
        when(dao.accessible(anyCollection(), eq(List.of(1)))).thenReturn(List.of());
        var e = assertThrows(BusinessException.class, () -> service.apply(apply(11, "1"), RESTRICTED));
        assertEquals("Nenhum dos colaboradores marcados está disponível para você.", e.getMessage());
        verify(scope).checkPersons(RESTRICTED, List.of(5, 6, 5));
        assertThrows(BusinessException.class, () -> service.apply(apply(99, "1"), RESTRICTED));
    }

    @Test
    void categoryIsLoggedUnderANewSequenceWithTheSessionLogin() {
        when(dao.accessible(anyCollection(), any())).thenReturn(List.of(5, 6));
        when(dao.nextSequence()).thenReturn(12);
        when(dao.applyCategory(11, 12, 1, "rh", List.of(5, 6))).thenReturn(2);
        var r = service.apply(apply(11, "1"), RESTRICTED);
        verify(dao).lockSequences();
        assertEquals(12, r.sequence());
        assertEquals("Manutenção nº 12 feita em 2 colaborador(es).", r.message());
        verify(audit)
                .log(
                        RESTRICTED,
                        "U",
                        "HS_TB_01170",
                        "MANUTENCAO GERAL 12: TIPO DE COLABORADOR (MENSALISTA,"
                                + " HORISTA, ESTAGIÁRIO, PROFESSOR) EM 2 COLABORADOR(ES) - rh");
        assertThrows(BusinessException.class, () -> service.apply(apply(11, "7"), RESTRICTED));
    }

    @Test
    void valuesAreReadAsBefore() {
        when(dao.accessible(anyCollection(), any())).thenReturn(List.of(5));
        when(dao.nextSequence()).thenReturn(1);
        service.apply(apply(12, "220:00"), RESTRICTED);
        verify(dao).applyMinutes(12, 1, 13200, "rh", List.of(5));
        var e = assertThrows(BusinessException.class, () -> service.apply(apply(12, "220"), RESTRICTED));
        assertEquals("Informe base de horas mensal em horas (HH:MM).", e.getMessage());
        service.apply(apply(13, "5,5"), RESTRICTED);
        verify(dao).applySalary(13, 1, new BigDecimal("5.5"), true, "5.5", "rh", List.of(5));
        assertThrows(BusinessException.class, () -> service.apply(apply(13, "-100"), RESTRICTED));
        service.apply(apply(16, "false"), RESTRICTED);
        verify(dao).applyFlag(16, 1, false, "rh", List.of(5));
    }

    @Test
    void anotherCompanyCannotBeChosen() {
        when(dao.accessible(anyCollection(), any())).thenReturn(List.of(5));
        when(dao.referenceExists(0, 2)).thenReturn(true);
        var e = assertThrows(BusinessException.class, () -> service.apply(apply(0, "2"), RESTRICTED));
        assertEquals("Você não tem acesso a essa empresa.", e.getMessage());
    }

    @Test
    void aSituationRefusalLeavesThePersonOutButWrongDatesStopEverything() {
        when(dao.accessible(anyCollection(), any())).thenReturn(List.of(5, 6));
        var b = new MaintenanceApplyDTO(
                27, List.of(5, 6), null, null, "Férias", "2026-04-01", "2026-04-10", null, null);
        when(situations.validate(5, "Férias", "2026-04-01", "2026-04-10", 0))
                .thenThrow(new BusinessException("Esse período se sobrepõe a Afastado de 01/04/2026 a 02/04/2026."));
        when(situations.personName(5)).thenReturn("ANA");
        when(situations.validate(6, "Férias", "2026-04-01", "2026-04-10", 0))
                .thenReturn(new SituationsService.ValidSituation(
                        "Férias", false, "2026-04-01", "2026-04-10", "BIA", List.of()));
        when(situations.launch(eq(6), any(), eq(0), eq(""))).thenReturn(31);
        var r = service.apply(b, RESTRICTED);
        assertEquals(1, r.changedCount());
        assertEquals("ANA", r.ignored().get(0).name());
        verify(dao)
                .logSituation(
                        anyInt(),
                        eq(6),
                        eq(27),
                        eq("Férias"),
                        eq("31"),
                        eq(LocalDate.of(2026, 4, 1)),
                        eq(LocalDate.of(2026, 4, 10)),
                        eq("rh"));
        when(situations.validate(eq(5), any(), any(), any(), anyInt()))
                .thenThrow(new BusinessException("Informe a data inicial.", SituationsService.INVALID_REQUEST));
        assertThrows(BusinessException.class, () -> service.apply(b, RESTRICTED));
    }

    @Test
    void undoChecks() {
        when(dao.hasPersonOutside(3, List.of(1))).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.undo(3, RESTRICTED));
        when(dao.sequenceRows(4)).thenReturn(List.of());
        assertThrows(NotFoundException.class, () -> service.undo(4, RESTRICTED));
        when(dao.sequenceRows(5)).thenReturn(List.of(new MaintenanceDAO.SequenceRow(9, 11, "0", "1", null, false)));
        when(dao.laterOnSameField(5)).thenReturn(8);
        var e = assertThrows(BusinessException.class, () -> service.undo(5, RESTRICTED));
        assertEquals(
                "A manutenção nº 8 mexeu depois no mesmo campo dessas pessoas: desfaça ela primeiro.", e.getMessage());
        when(dao.laterOnSameField(5)).thenReturn(null);
        when(dao.undoCategory(5)).thenReturn(1);
        assertTrue(service.undo(5, RESTRICTED).message().startsWith("Manutenção nº 5 desfeita (1 colaborador(es))."));
        verify(dao).markReverted(5, "rh");
    }

    @Test
    void aBatchKeepsOnlyTheAccessiblePersons() {
        when(dao.accessible(anyCollection(), any())).thenReturn(List.of(5));
        when(batches.idByName("TURNO A")).thenReturn(null);
        when(batches.insert("TURNO A", "rh")).thenReturn(2);
        var r = service.saveBatch(new BatchSaveDTO(" TURNO A ", List.of(5, 6)), RESTRICTED);
        assertEquals("Lote \"TURNO A\" salvo.", r.message());
        verify(batches).replacePeople(2, List.of(5));
        verify(batches, never()).touch(anyInt(), any());
    }

    @Test
    void helpers() {
        assertEquals(12, MaintenanceService.leadingInt(" 12abc"));
        assertNull(MaintenanceService.leadingInt("abc"));
        assertEquals("1", MaintenanceService.codeText("001"));
        assertEquals("NaN", MaintenanceService.codeText("A1"));
        assertEquals(new BigDecimal("1234.56"), MaintenanceService.number("1.234,56", "o valor"));
    }
}
