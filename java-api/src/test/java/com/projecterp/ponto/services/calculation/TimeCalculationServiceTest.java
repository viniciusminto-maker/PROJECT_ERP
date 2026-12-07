package com.projecterp.ponto.services.calculation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calculation.TimeCalculationDAO;
import com.projecterp.ponto.dtos.calculation.TimeCalculationDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.enums.DayActivity;
import com.projecterp.ponto.enums.DayStatus;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.pointmirror.PointMirrorPdfService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.GridService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

/** The app's time calculation (periods, grid, hour bank) and the time card PDF, with the DAO and the grid mocked. */
class TimeCalculationServiceTest {
    private final GridService grid = mock(GridService.class);
    private final TimeCalculationDAO dao = mock(TimeCalculationDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TimeCalculationService service =
            new TimeCalculationService(grid, dao, scope, new PointMirrorPdfService(), tx);
    private static final CredentialsDTO DEVICE = new CredentialsDTO(
            null, null, "device:x", "acme", "s", null, false, true, 4L, Set.of(5L), Set.of(), "10.0.0.1");

    static GridDTO gridOf(LocalDate start, LocalDate end) {
        var day = new GridDTO.Day(
                start,
                "Segunda-Feira",
                1,
                DayStatus.OK,
                "08:00 - 17:00",
                1,
                1,
                "Dia normal",
                1,
                1,
                List.of(
                        new GridDTO.Punch(1, "08:00", "O", 0, "REP1", null, null),
                        new GridDTO.Punch(2, "17:00", "I", 0, null, null, "Esqueceu")),
                List.of("08:00"),
                List.of(),
                List.of(),
                null);
        return new GridDTO(
                new PeriodDTO(start, end),
                true,
                false,
                new GridDTO.Employee(
                        5, "ANA SOUZA", 12L, "0012", "EMPRESA X", 3, false, new PeriodDTO(start, end), null),
                List.of("Normais"),
                List.of("08:00"),
                List.of(new GridDTO.OtherTotal("EXTRA", "01:00")),
                DayActivity.labels(),
                List.of(day));
    }

    @Test
    void periodsAreTheOpenOneAndTheHistoryWithTheIndexClamped() {
        LocalDate s = LocalDate.of(2026, 11, 1), e = LocalDate.of(2026, 11, 30);
        when(grid.build(5, null, null, false)).thenReturn(gridOf(s, e));
        when(dao.closedPeriods(5, s))
                .thenReturn(List.of(
                        new TimeCalculationDAO.ClosedPeriodRow(
                                LocalDate.of(2026, 10, 1),
                                LocalDate.of(2026, 10, 15),
                                LocalDateTime.of(2026, 10, 16, 0, 0)),
                        new TimeCalculationDAO.ClosedPeriodRow(
                                LocalDate.of(2026, 10, 1),
                                LocalDate.of(2026, 10, 31),
                                LocalDateTime.of(2026, 11, 1, 0, 0))));
        when(grid.build(eq(5), eq(LocalDate.of(2026, 10, 1)), eq(LocalDate.of(2026, 10, 31)), eq(false)))
                .thenReturn(gridOf(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
        when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(dao.hourBank(any(), any(), anyInt())).thenReturn(new TimeCalculationDTO.HourBank(60, 30, 0, 90));
        TimeCalculationDTO r = service.appCalculation(5, 9, DEVICE);
        assertEquals(1, r.index());
        assertEquals("history", r.periodSource());
        assertEquals(2, r.periods().size());
        assertEquals(LocalDate.of(2026, 10, 31), r.periods().get(1).end());
        assertEquals(1, r.historyPeriodCount());
        assertEquals(90, r.hourBank().balance());
        verify(scope).checkEmployeeCredential(DEVICE, 5);
    }

    @Test
    void hourBankFailureIsNull() {
        when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(dao.hourBank(any(), any(), anyInt())).thenThrow(new IllegalStateException("no function"));
        assertNull(service.hourBank(5, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
    }

    @Test
    void employeeWithoutCredentialIsRefused() {
        doThrow(new ForbiddenException(CompanyScopeService.EMPLOYEE_CREDENTIAL_DENIED, "EMPLOYEE_CREDENTIAL"))
                .when(scope)
                .checkEmployeeCredential(DEVICE, 6);
        assertThrows(ForbiddenException.class, () -> service.appCalculation(6, 0, DEVICE));
        verify(grid, never()).build(anyInt(), any(), any(), eq(false));
    }

    @Test
    void pdfHasTheNameAndTheFile() {
        LocalDate s = LocalDate.of(2026, 11, 1), e = LocalDate.of(2026, 11, 30);
        when(grid.build(5, null, null, false)).thenReturn(gridOf(s, e));
        when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(dao.company(5)).thenReturn(new TimeCalculationDAO.CompanyRow("EMPRESA X", "12.345.678/0001-90"));
        var r = service.timeCardPdf(5, 0, DEVICE);
        assertEquals("Espelho_ANA_2026-11-01_a_2026-11-30.pdf", r.fileName());
        assertTrue(new String(Base64.getDecoder().decode(r.pdfBase64()), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
        assertEquals("12.345.678/0001-90", TimeCalculationService.formatCnpj("12345678000190"));
        assertEquals("AB12", TimeCalculationService.formatCnpj("ab-12"));
    }
}
