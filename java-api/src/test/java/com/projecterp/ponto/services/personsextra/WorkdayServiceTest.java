package com.projecterp.ponto.services.personsextra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.personsextra.WorkdayDAO;
import com.projecterp.ponto.dtos.personsextra.WorkdayConfirmationDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveDTO;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.personsextra.WorkdayTimeline.Entry;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The workday timeline of the legacy PersonsExtraService, now typed and without HTTP or SQL (DAOs mocked). */
class WorkdayServiceTest {
    private final WorkdayDAO dao = mock(WorkdayDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final WorkdayService service = new WorkdayService(dao, audit, scope);
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");

    private static WorkdayTimeline.Context ctx(List<Entry> history, String admission, String periodStart) {
        return new WorkdayTimeline.Context(10, null, "COMERCIAL", null, "ANA", history, admission, periodStart);
    }

    private static Entry e(Integer id, String type, int ref, String desc, String start, String end) {
        return new Entry(id, type, ref, desc, start, end);
    }

    @Test
    void anInclusionInTheMiddleSplitsTheValidity() {
        var c = ctx(List.of(e(1, "H", 10, "COMERCIAL", "2026-01-01", null)), "2026-01-01", null);
        var r = WorkdayTimeline.resolve(c, null, e(null, "H", 20, "NOITE", "2026-03-01", "2026-03-31"));
        assertEquals(3, r.entries().size());
        assertEquals("2026-02-28", r.entries().get(0).end);
        assertEquals("2026-04-01", r.entries().get(2).start);
        assertTrue(r.alerts().get(0).startsWith("Dividida: horário \"COMERCIAL\""));
        assertEquals("2026-03-01", r.lowest());
    }

    @Test
    void anOpenInclusionShortensSilentlyAnOpenValidityAndKeepsItsId() {
        var c = ctx(List.of(e(1, "H", 10, "COMERCIAL", "2026-01-01", null)), "2026-01-01", "2026-06-01");
        var r = WorkdayTimeline.resolve(c, null, e(null, "E", 5, "12X36", "2026-05-01", null));
        assertEquals(2, r.entries().size());
        assertEquals(1, r.entries().get(0).id);
        assertEquals("2026-04-30", r.entries().get(0).end);
        // only the closed period alert (an open validity shortened is not an adjustment to confirm)
        assertEquals(1, r.alerts().size());
        assertTrue(r.alerts().get(0).contains("período já FECHADO"));
    }

    @Test
    void withoutHistoryTheCurrentScheduleCountsSinceAdmission() {
        var r = WorkdayTimeline.resolve(
                ctx(List.of(), "2025-02-03", null), null, e(null, "H", 20, "NOITE", "2026-01-01", null));
        assertTrue(r.alerts().get(0).startsWith("Não havia histórico: o horário atual (\"COMERCIAL\")"));
        assertEquals("2025-02-03", r.entries().get(0).start);
    }

    @Test
    void theOnlyValidityCannotBeDeleted() {
        var c = ctx(List.of(e(1, "H", 10, "COMERCIAL", "2026-01-01", null)), null, null);
        assertThrows(BusinessException.class, () -> WorkdayTimeline.resolve(c, 1, null));
        assertThrows(NotFoundException.class, () -> WorkdayTimeline.resolve(c, 99, null));
    }

    @Test
    void beforeAdmissionIsBlocked() {
        var r = WorkdayTimeline.resolve(
                ctx(List.of(e(1, "H", 10, "COMERCIAL", "2026-01-01", null)), "2026-01-01", null),
                null,
                e(null, "H", 20, "NOITE", "2025-12-01", null));
        assertEquals(List.of("A vigência não pode começar antes da admissão (01/01/2026)."), r.blockers());
    }

    @Test
    void historyAlertsShowGapsAndOverlaps() {
        var c = ctx(
                List.of(
                        e(1, "H", 10, "A", "2026-01-01", "2026-01-31"),
                        e(2, "H", 11, "B", "2026-02-10", "2026-03-31"),
                        e(3, "H", 12, "C", "2026-03-15", null)),
                null,
                null);
        var al = WorkdayTimeline.historyAlerts(c, "2026-11-23");
        assertEquals("Sem jornada de 01/02/2026 a 09/02/2026.", al.get(0));
        assertTrue(al.get(1).startsWith("Vigências sobrepostas: \"B\" até 31/03/2026"));
    }

    private void personWithSchedule() {
        when(dao.person(5))
                .thenReturn(new WorkdayDAO.WorkdayPersonRow(
                        10, null, LocalDateTime.of(2026, 1, 1, 0, 0), "ANA", null, "COMERCIAL", 1, null, null));
        when(dao.history(5))
                .thenReturn(List.of(new WorkdayDAO.HistoryRow(
                        1, "H", 10, "COMERCIAL", LocalDateTime.of(2026, 1, 1, 0, 0), null, 1)));
        when(dao.schedule(20)).thenReturn(new WorkdayDAO.ReferenceRow(20, 2, "NOITE"));
    }

    @Test
    void adjustmentsWithoutConfirmAnswer409WithThePreview() {
        personWithSchedule();
        var body = new WorkdaySaveDTO("H", 20, null, "2026-03-01", "2026-03-31", null);
        ApiErrorException ex = assertThrows(ApiErrorException.class, () -> service.save(5, null, body, WHO));
        assertEquals(409, ex.getStatus().value());
        assertEquals("CONFIRMATION_REQUIRED", ex.getCode());
        var details = assertInstanceOf(WorkdayConfirmationDTO.class, ex.getDetails());
        assertEquals(3, details.preview().size());
        verify(dao, never()).insertHistory(anyString(), anyInt(), any(), anyString(), any(), any());
    }

    @Test
    void confirmedSaveWritesTheTimelineAndAuditsWithTheSessionUser() {
        personWithSchedule();
        var body = new WorkdaySaveDTO("H", 20, null, "2026-03-01", "2026-03-31", true);
        var r = service.save(5, null, body, WHO);
        verify(dao).updateHistory(1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28), "H", 10, "COMERCIAL");
        verify(dao).insertHistory("H", 5, 20, "NOITE", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
        verify(dao).insertHistory("H", 5, 10, "COMERCIAL", LocalDate.of(2026, 4, 1), null);
        verify(audit).log(eq(WHO), eq("I"), eq("HS_TB_01170"), anyString());
        assertTrue(r.message().startsWith("Vigência incluída: horário \"NOITE\" de 01/03/2026 a 31/03/2026."));
    }

    @Test
    void anInvalidScheduleOrDateIsARule() {
        personWithSchedule();
        assertThrows(
                BusinessException.class,
                () -> service.save(5, null, new WorkdaySaveDTO("H", 99, null, "2026-03-01", null, true), WHO));
        assertThrows(
                BusinessException.class,
                () -> service.save(5, null, new WorkdaySaveDTO("H", 20, null, "2026-02-30", null, true), WHO));
    }

    @Test
    void aPersonOfAnotherCompanyIsRefused() {
        doThrow(new ForbiddenException("x", "COMPANY_FORBIDDEN")).when(scope).checkPerson(WHO, 5);
        assertThrows(ForbiddenException.class, () -> service.get(5, WHO));
        verify(dao, never()).person(5);
    }
}
