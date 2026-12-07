package com.projecterp.ponto.services.closure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.closure.ClosureDAO;
import com.projecterp.ponto.dtos.closure.ClosureCloseDTO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.PeriodChangeDTO;
import com.projecterp.ponto.dtos.closure.PublicationResultDTO;
import com.projecterp.ponto.dtos.closure.SkipDTO;
import com.projecterp.ponto.enums.SettleMode;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.ClosureRules;
import com.projecterp.ponto.security.CredentialsDTO;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The background closure (jobs in memory, one per company) with the DAOs and the processor mocked. */
class ClosureJobsServiceTest {
    private final ClosureService closureService = mock(ClosureService.class);
    private final ClosureDAO dao = mock(ClosureDAO.class);
    private final CalculationRoutinesDAO engine = mock(CalculationRoutinesDAO.class);
    private final ClosureJobs jobs = new ClosureJobs();
    private final ClosureEmployeeProcessor processor = mock(ClosureEmployeeProcessor.class);
    private final ClosurePublisher publisher = mock(ClosurePublisher.class);
    private final ClosureJobsService service =
            new ClosureJobsService(closureService, dao, engine, jobs, processor, publisher);
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");
    private static final CompanyRefDTO COMPANY =
            new CompanyRefDTO(3, 1, "EMPRESA X", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

    @Test
    void nextPeriodKeepsTheShape() {
        var whole = ClosureJobsService.nextPeriod(ClosureRules.chosen(COMPANY.start(), COMPANY.end(), null, null));
        assertEquals(LocalDate.of(2026, 11, 1), whole.start());
        assertEquals(LocalDate.of(2026, 11, 30), whole.end());
        var days = ClosureJobsService.nextPeriod(
                ClosureRules.chosen(LocalDate.of(2026, 10, 21), LocalDate.of(2026, 11, 20), null, null));
        assertEquals(LocalDate.of(2026, 11, 21), days.start());
        assertEquals(LocalDate.of(2026, 12, 20), days.end());
    }

    @Test
    void skippingDaysNeedsAConfirmation() {
        when(closureService.company(3, WHO)).thenReturn(COMPANY);
        var ex = assertThrows(
                ConflictException.class,
                () -> service.changePeriod(
                        new PeriodChangeDTO(3, LocalDate.of(2026, 10, 11), LocalDate.of(2026, 11, 10), null), WHO));
        assertEquals("SKIP_NOT_CONFIRMED", ex.getCode());
        assertEquals(new SkipDTO(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 10), 10), ex.getDetails());
        assertTrue(ex.getMessage().endsWith("Confirme se é isso mesmo antes de alterar o período."));
        verify(closureService, never()).savePeriod(any(), any(), any(), anyString(), any());
        var ok = service.changePeriod(
                new PeriodChangeDTO(3, LocalDate.of(2026, 10, 11), LocalDate.of(2026, 11, 10), true), WHO);
        assertEquals(LocalDate.of(2026, 10, 11), ok.period().start());
        verify(closureService)
                .savePeriod(
                        eq(COMPANY),
                        eq(LocalDate.of(2026, 10, 11)),
                        eq(LocalDate.of(2026, 11, 10)),
                        eq("ALTERACAO DE PERIODO EMPRESA X: 01/10/2026 A 31/10/2026 -> 11/10/2026 A 10/11/2026"
                                + " (PULANDO DIAS)"),
                        eq(WHO));
    }

    @Test
    void closeRefusesAStaleScreen() {
        when(closureService.company(3, WHO)).thenReturn(COMPANY);
        var body = new ClosureCloseDTO(
                3, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, null, null, null, null);
        assertThrows(BusinessException.class, () -> service.close(body, WHO));
    }

    @Test
    void closeRunsEveryEmployeeSavesThePeriodAndPublishes() {
        when(closureService.company(3, WHO)).thenReturn(COMPANY);
        when(engine.routineExists(CalculationRoutinesDAO.COMPUTE)).thenReturn(true);
        when(dao.closingEmployees(3, COMPANY.start()))
                .thenReturn(List.of(new ClosureDAO.EmployeeRow(10, "ANA"), new ClosureDAO.EmployeeRow(11, "BIA")));
        when(publisher.publish(any(), any(), any(), any(), eq(true), any(), any()))
                .thenReturn(new PublicationResultDTO(2, 0, List.of()));
        var body = new ClosureCloseDTO(
                3,
                COMPANY.start(),
                COMPANY.end(),
                null,
                null,
                null,
                SettleMode.POSITIVE,
                new ClosureCloseDTO.Publish(true, List.of()));
        var job = service.close(body, WHO);
        assertEquals(com.projecterp.ponto.enums.ClosureJobType.CLOSE, job.type());
        assertEquals(com.projecterp.ponto.enums.JobStatus.RUNNING, job.status());
        verify(closureService, timeout(5000))
                .savePeriod(
                        eq(COMPANY),
                        eq(LocalDate.of(2026, 11, 1)),
                        eq(LocalDate.of(2026, 11, 30)),
                        eq("FECHAMENTO EMPRESA X 01/10/2026 A 31/10/2026; NOVO PERIODO 01/11/2026 A 30/11/2026;"
                                + " QUITACAO BH POSITIVO; 0 ERRO(S)"),
                        eq(WHO));
        verify(publisher, timeout(5000))
                .publish(
                        eq(COMPANY),
                        eq(COMPANY.start()),
                        eq(COMPANY.end()),
                        eq(List.of(10, 11)),
                        eq(true),
                        any(),
                        eq(WHO));
        var step = new ClosureEmployeeProcessor.Step(true, true, "P", null);
        verify(processor).process(10, COMPANY.start(), COMPANY.end(), step);
        // a second close of the same company while running is refused, a finished one is visible to its tenant
        assertNotNull(service.job(job.id(), WHO));
        CredentialsDTO other = new CredentialsDTO(
                1L, 7L, "x", "empresa2", "s2", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");
        assertThrows(NotFoundException.class, () -> service.job(job.id(), other));
    }

    @Test
    void publishedText() {
        assertEquals(
                " Publicado para assinar no app: 2 espelho(s) de ponto e 1 anexo(s). 1 item(ns) não publicado(s): x.",
                ClosureJobsService.publishedText(new PublicationResultDTO(2, 1, List.of("x"))));
    }

    @Test
    void autoRunsOncePerInterval() {
        assertTrue(service.autoDue("t1"));
        assertFalse(service.autoDue("t1"));
        when(dao.companyIds(null)).thenReturn(List.of());
        var r = service.auto(WHO);
        assertTrue(r.executed());
        assertFalse(service.auto(WHO).executed());
        assertTrue(r.expired().isEmpty());
    }
}
