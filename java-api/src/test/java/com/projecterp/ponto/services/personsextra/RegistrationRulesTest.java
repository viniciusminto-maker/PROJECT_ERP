package com.projecterp.ponto.services.personsextra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.personsextra.RostersDAO;
import com.projecterp.ponto.dao.personsextra.SituationsDAO;
import com.projecterp.ponto.dao.personsextra.TolerancesDAO;
import com.projecterp.ponto.dao.personsextra.WorkdayDAO;
import com.projecterp.ponto.dtos.personsextra.RosterDayInputDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSaveDTO;
import com.projecterp.ponto.dtos.personsextra.SituationSaveDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceSaveDTO;
import com.projecterp.ponto.enums.ToleranceType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Situations, tolerances and rosters: the legacy rules, without HTTP or SQL (DAOs mocked). */
class RegistrationRulesTest {
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");

    private final SituationsDAO situationsDao = mock(SituationsDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final SituationsService situations =
            new SituationsService(situationsDao, audit, mock(CompanyScopeService.class));

    private void person() {
        when(situationsDao.person(5))
                .thenReturn(new SituationsDAO.SituationPersonRow(
                        LocalDateTime.of(2025, 1, 1, 0, 0), "ANA", LocalDateTime.of(2026, 3, 1, 0, 0)));
    }

    @Test
    void situationDatesAndTypeAreChecked() {
        person();
        assertThrows(BusinessException.class, () -> situations.validate(5, "Folga", "2026-04-01", "2026-04-10", 0));
        var e = assertThrows(BusinessException.class, () -> situations.validate(5, "Férias", "", "2026-04-10", 0));
        assertEquals("Informe a data inicial.", e.getMessage());
        e = assertThrows(BusinessException.class, () -> situations.validate(5, "Desligado", null, "", 0));
        assertEquals("Informe a data do desligamento.", e.getMessage());
        e = assertThrows(
                BusinessException.class, () -> situations.validate(5, "Férias", "2024-12-01", "2024-12-10", 0));
        assertEquals("A data não pode ser anterior à admissão (01/01/2025).", e.getMessage());
    }

    @Test
    void anOverlapIsRefusedAndLongVacationAndClosedPeriodAreAlerts() {
        person();
        when(situationsDao.clash(5, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 15), 0))
                .thenReturn(new SituationsDAO.SituationRow(
                        "Afastado", LocalDateTime.of(2026, 3, 10, 0, 0), LocalDateTime.of(2026, 3, 20, 0, 0), null));
        var e = assertThrows(
                BusinessException.class, () -> situations.validate(5, "Férias", "2026-02-01", "2026-03-15", 0));
        assertEquals("Esse período se sobrepõe a Afastado de 10/03/2026 a 20/03/2026.", e.getMessage());
        var v = situations.validate(5, "Férias", "2026-01-01", "2026-02-10", 0);
        assertEquals("Férias de 41 dias (acima de 30).", v.alerts().get(0));
        assertTrue(v.alerts().get(1).startsWith("Atinge período já fechado"));
    }

    @Test
    void aDismissalFlagsThePersonAndIsAudited() {
        person();
        when(situationsDao.insert(eq(5), eq("Desligado"), eq(null), any(), anyInt(), any()))
                .thenReturn(3);
        var r = situations.create(5, new SituationSaveDTO("Desligado", null, "2026-05-10", null, null), WHO);
        verify(situationsDao).setDismissed(5, true);
        verify(audit).log(WHO, "I", "HS_TB_01170", "DESLIGADO  A 2026-05-10 - ANA");
        assertEquals(
                "Desligado lançado(a). Recalcule de 10/05/2026 em diante no Tratamento de ponto para atualizar"
                        + " os eventos.",
                r.message());
    }

    @Test
    void excludingTheLastDismissalReactivates() {
        when(situationsDao.find(9, 5))
                .thenReturn(new SituationsDAO.SituationRow(
                        "Desligado", null, LocalDateTime.of(2026, 2, 1, 0, 0), LocalDateTime.of(2026, 3, 1, 0, 0)));
        var r = situations.delete(5, 9, WHO);
        verify(situationsDao).setDismissed(5, false);
        assertEquals(
                List.of("O lançamento estava em período já fechado: reabra o período e feche de novo."), r.alerts());
        assertThrows(NotFoundException.class, () -> situations.delete(5, 10, WHO));
    }

    /* ---------------- tolerances ---------------- */

    private final TolerancesDAO tolerancesDao = mock(TolerancesDAO.class);
    private final TolerancesService tolerances = new TolerancesService(tolerancesDao);

    private static ToleranceSaveDTO tolerance(Integer id, Integer entry) {
        return new ToleranceSaveDTO(id, 3, "  10 MINUTOS ", entry, true, null, null, null, null, null, null);
    }

    @Test
    void toleranceRules() {
        when(tolerancesDao.codeTaken(ToleranceType.LATE, 3, 0)).thenReturn(true);
        var e = assertThrows(
                BusinessException.class, () -> tolerances.save(ToleranceType.LATE, tolerance(null, 10), WHO));
        assertEquals("Já existe uma tolerância com o código 3.", e.getMessage());
        assertThrows(
                BusinessException.class, () -> tolerances.save(ToleranceType.OVERTIME, tolerance(null, null), WHO));
        when(tolerancesDao.insert(eq(ToleranceType.OVERTIME), any())).thenReturn(8);
        assertEquals(
                8,
                tolerances
                        .save(ToleranceType.OVERTIME, tolerance(null, 10), WHO)
                        .id());
        assertEquals(
                4,
                tolerances.save(ToleranceType.OVERTIME, tolerance(4, 10), WHO).id());
        verify(tolerancesDao).update(eq(ToleranceType.OVERTIME), eq(4), any());
        assertEquals(ToleranceType.LATE, TolerancesService.type("late"));
        assertThrows(NotFoundException.class, () -> TolerancesService.type("atrasos"));
    }

    /* ---------------- rosters ---------------- */

    private final RostersDAO rostersDao = mock(RostersDAO.class);
    private final WorkdayDAO workdayDao = mock(WorkdayDAO.class);
    private final RostersService rosters = new RostersService(rostersDao, workdayDao);

    private static RosterSaveDTO roster(List<RosterDayInputDTO> days) {
        return new RosterSaveDTO(1, "12X36", "2026-01-01", null, true, null, null, null, null, null, null, null, days);
    }

    @Test
    void rosterRules() {
        var e = assertThrows(
                BusinessException.class, () -> rosters.create(roster(List.of(new RosterDayInputDTO("T", 1))), WHO));
        assertEquals("A escala precisa ter pelo menos 2 dias na sequência.", e.getMessage());
        when(workdayDao.schedule(1)).thenReturn(new WorkdayDAO.ReferenceRow(1, 101, "12H"));
        e = assertThrows(
                BusinessException.class,
                () -> rosters.create(
                        roster(List.of(new RosterDayInputDTO("T", 1), new RosterDayInputDTO("X", null))), WHO));
        assertEquals("Dia 2: escolha Trabalho, Folga ou Descanso.", e.getMessage());
        e = assertThrows(
                BusinessException.class,
                () -> rosters.create(
                        roster(List.of(new RosterDayInputDTO("T", 2), new RosterDayInputDTO("F", null))), WHO));
        assertEquals("Dia 1: escolha o horário de trabalho.", e.getMessage());
        when(rostersDao.insert(any())).thenReturn(4);
        var r = rosters.create(roster(List.of(new RosterDayInputDTO("T", 1), new RosterDayInputDTO("F", null))), WHO);
        assertEquals(4, r.id());
        verify(rostersDao).insertDay(1, 4, 1, "T");
        verify(rostersDao).insertDay(2, 4, null, "F");
    }

    @Test
    void aRosterInUseIsNotDeleted() {
        when(rostersDao.activeEmployees(4)).thenReturn(2);
        var e = assertThrows(BusinessException.class, () -> rosters.delete(4, WHO));
        assertEquals("Não é possível excluir: 2 pessoa(s) ativa(s) usam esta escala.", e.getMessage());
        verify(rostersDao, never()).exclude(4);
    }
}
