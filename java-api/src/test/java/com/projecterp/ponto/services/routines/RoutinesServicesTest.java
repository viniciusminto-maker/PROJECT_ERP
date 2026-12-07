package com.projecterp.ponto.services.routines;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.routines.AllowanceSchedulesDAO;
import com.projecterp.ponto.dao.routines.CleanupDAO;
import com.projecterp.ponto.dtos.routines.AllowanceScheduleDTO;
import com.projecterp.ponto.dtos.routines.CleanupDTO;
import com.projecterp.ponto.dtos.routines.RecalculationDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The routine rules of the legacy RoutinesService/rotinas.js, now without HTTP and without SQL (DAOs mocked). */
class RoutinesServicesTest {
    private static final CredentialsDTO USER = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");
    private static final CredentialsDTO MASTER = new CredentialsDTO(
            1L, 1L, "admin", "acme", "project_erp_new", null, true, false, null, Set.of(), Set.of(), "10.0.0.1");

    /* ---------------- recalculation bands ---------------- */

    @Test
    void looseDatesBecomeContinuousBandsWithoutFutureDays() {
        LocalDate today = DateUtils.todayDate();
        var body = new RecalculationDTO.Request(
                null,
                null,
                List.of(
                        today.minusDays(5).toString(),
                        today.minusDays(4).toString(),
                        "nope",
                        today.minusDays(1).toString(),
                        today.plusDays(1).toString()),
                null,
                null,
                null);
        List<Period> bands = RecalculationService.bands(body);
        assertEquals(2, bands.size());
        assertEquals(new Period(today.minusDays(5), today.minusDays(4)), bands.get(0));
        assertEquals(new Period(today.minusDays(1), today.minusDays(1)), bands.get(1));
    }

    @Test
    void periodIsCutAtTodayAndValidated() {
        LocalDate today = DateUtils.todayDate();
        assertEquals(
                List.of(new Period(today.minusDays(3), today)),
                RecalculationService.bands(
                        new RecalculationDTO.Request(today.minusDays(3), today.plusDays(9), null, null, null, null)));
        assertEquals(
                "Informe a data inicial e a final.",
                assertThrows(
                                BusinessException.class,
                                () -> RecalculationService.bands(
                                        new RecalculationDTO.Request(null, today, null, null, null, null)))
                        .getMessage());
        assertEquals(
                "Período muito grande: use até 13 meses por vez.",
                assertThrows(
                                BusinessException.class,
                                () -> RecalculationService.bands(new RecalculationDTO.Request(
                                        today.minusDays(500), today, null, null, null, null)))
                        .getMessage());
        assertTrue(assertThrows(
                        BusinessException.class,
                        () -> RecalculationService.bands(new RecalculationDTO.Request(
                                today.plusDays(1), today.plusDays(2), null, null, null, null)))
                .getMessage()
                .startsWith("Nada a recalcular"));
    }

    /* ---------------- AFD reader ---------------- */

    private static String pad(String s, int n) {
        return (s + " ".repeat(n)).substring(0, n);
    }

    @Test
    void readsAPortaria1510File() {
        String header = "000000000" + "1" + "1" + pad("12345678000199", 14) + pad("", 12) + pad("EMPRESA X", 150)
                + "00004004330012345" + pad("", 30);
        String punch = "000000123" + "3" + "15012026" + "0812" + "012345678901";
        String noPis = "000000124" + "3" + "15012026" + "0813" + "000000000000";
        var afd = new AfdReaderService().read(header + "\r\n" + punch + "\n" + noPis + "\n\n");
        assertEquals("00004004330012345", afd.serial());
        assertEquals(AfdReaderService.LAYOUT_1510, afd.layout());
        assertEquals("12345678000199", afd.cnpj());
        assertEquals("EMPRESA X", afd.companyName());
        assertEquals(1, afd.punches().size());
        assertEquals(1, afd.ignored());
        assertEquals(
                LocalDateTime.of(2026, 1, 15, 8, 12), afd.punches().getFirst().dateTime());
        assertEquals(12345678901L, afd.punches().getFirst().pis());
    }

    @Test
    void refusesAFileWithoutHeader() {
        AfdReaderService reader = new AfdReaderService();
        assertEquals(
                "Arquivo vazio.",
                assertThrows(BusinessException.class, () -> reader.read(" \n")).getMessage());
        assertEquals(
                "Não é um AFD: falta o cabeçalho (registro tipo 1).",
                assertThrows(BusinessException.class, () -> reader.read("0000000013xxxx"))
                        .getMessage());
    }

    /* ---------------- cleanup ---------------- */

    @Test
    void cleanupIsForTheMasterAndNeedsTheConfirmation() {
        CleanupDAO dao = mock(CleanupDAO.class);
        RoutineJobsService jobs = mock(RoutineJobsService.class);
        CleanupService service =
                new CleanupService(dao, jobs, mock(RoutineStepsService.class), mock(CompanyScopeService.class));
        var body = new CleanupDTO.Request("days", null, LocalDate.of(2026, 1, 31), 1, null, false, "x");
        assertEquals(
                "Somente o usuário master pode apagar dias.",
                assertThrows(ForbiddenException.class, () -> service.clean(body, USER))
                        .getMessage());
        when(dao.existingTables()).thenReturn(Set.of("hs_tb_01310", "hs_tb_01320"));
        when(dao.count(any(), any())).thenReturn(4);
        var simulated = service.clean(
                new CleanupDTO.Request("days", null, LocalDate.of(2026, 1, 31), 1, null, true, null), MASTER);
        assertTrue(simulated.simulated());
        assertEquals(8, simulated.total());
        assertEquals(2, simulated.items().size());
        assertEquals(
                "Digite LIMPAR para confirmar.",
                assertThrows(BusinessException.class, () -> service.clean(body, MASTER))
                        .getMessage());
        verify(jobs, never()).start(any(), any(), any(), any());
        assertEquals(
                "Informe até que dia apagar.",
                assertThrows(
                                BusinessException.class,
                                () -> service.clean(
                                        new CleanupDTO.Request(null, null, null, 1, null, true, null), MASTER))
                        .getMessage());
    }

    /* ---------------- allowance schedules ---------------- */

    @Test
    void allowanceScheduleKeepsTheOldChecks() {
        AllowanceSchedulesDAO dao = mock(AllowanceSchedulesDAO.class);
        AllowanceSchedulesService service = new AllowanceSchedulesService(dao, mock(CompanyScopeService.class));
        assertEquals(
                "Código inválido.",
                assertThrows(BusinessException.class, () -> service.save(request(null, List.of(5)), USER))
                        .getMessage());
        assertEquals(
                "Escolha pelo menos um colaborador.",
                assertThrows(BusinessException.class, () -> service.save(request(3, List.of()), USER))
                        .getMessage());
        when(dao.countInScope(anyCollection(), any())).thenReturn(0);
        assertEquals(
                "Há colaborador fora do seu acesso.",
                assertThrows(BusinessException.class, () -> service.save(request(3, List.of(5)), USER))
                        .getMessage());
        when(dao.countInScope(anyCollection(), any())).thenReturn(1);
        when(dao.save(any())).thenReturn(new AllowanceSchedulesDAO.FunctionResult(false, "Código já usado."));
        assertEquals(
                "Código já usado.",
                assertThrows(BusinessException.class, () -> service.save(request(3, List.of(5)), USER))
                        .getMessage());
        when(dao.save(any())).thenReturn(new AllowanceSchedulesDAO.FunctionResult(12, null));
        var saved = service.save(request(3, List.of(5, 5)), USER);
        assertEquals(12, saved.id());
        assertEquals("Programação de abono salva.", saved.message());
    }

    @Test
    void nextCodeIsTheHighestPlusOne() {
        AllowanceSchedulesDAO dao = mock(AllowanceSchedulesDAO.class);
        when(dao.list())
                .thenReturn(List.of(
                        new AllowanceSchedulesDAO.SummaryRow(1, 4, "A", "T", 0, null, null, null, 1, null, null, 1),
                        new AllowanceSchedulesDAO.SummaryRow(2, 9, "B", "P", 60, null, null, null, 1, null, null, 1)));
        assertEquals(
                10,
                new AllowanceSchedulesService(dao, mock(CompanyScopeService.class))
                        .list()
                        .nextCode());
        when(dao.find(anyInt())).thenReturn(null);
        assertThrows(
                com.projecterp.ponto.exceptions.NotFoundException.class,
                () -> new AllowanceSchedulesService(dao, mock(CompanyScopeService.class)).find(3));
    }

    private static AllowanceScheduleDTO.SaveRequest request(Integer code, List<Integer> employees) {
        return new AllowanceScheduleDTO.SaveRequest(
                null,
                code,
                "Ponte",
                "A",
                "T",
                null,
                null,
                null,
                10,
                20,
                null,
                List.of("2026-02-16", "2026-02-16", "x"),
                employees);
    }

    @Test
    void jobsAreOnePerTenantAndHiddenFromOtherTenants() {
        RoutineJobsService jobs = new RoutineJobsService();
        var job = jobs.start(USER, "recalculation", j -> j.total(2), j -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "ok";
        });
        assertEquals(2, job.total());
        assertEquals(com.projecterp.ponto.enums.JobStatus.RUNNING, job.status());
        assertEquals(
                "Já existe uma rotina em andamento nesta base. Aguarde terminar.",
                assertThrows(BusinessException.class, () -> jobs.start(USER, "afd", j -> {}, j -> "x"))
                        .getMessage());
        CredentialsDTO other = new CredentialsDTO(
                1L, 2L, "x", "empresa2", "s2", null, false, false, null, Set.of(), Set.of(), "10.0.0.2");
        assertThrows(com.projecterp.ponto.exceptions.NotFoundException.class, () -> jobs.find(job.id(), other));
        assertNull(jobs.find(job.id(), USER).errors().isEmpty() ? null : "errors");
    }
}
