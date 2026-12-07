package com.projecterp.ponto.services.dashboard;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.dashboard.DashboardDAO;
import com.projecterp.ponto.dtos.dashboard.DashboardDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Dashboard: period rule, classes of the events and the estimated value (same numbers as before). */
class DashboardServiceTest {
    private final DashboardDAO dao = mock(DashboardDAO.class);
    private final DashboardService service = new DashboardService(dao);

    @Test
    void periodUpToThirteenMonths() {
        LocalDate d = LocalDate.of(2026, 1, 1);
        assertThrows(BusinessException.class, () -> DashboardService.validatePeriod(d.plusDays(1), d));
        assertThrows(BusinessException.class, () -> DashboardService.validatePeriod(d, d.plusDays(401)));
        assertDoesNotThrow(() -> DashboardService.validatePeriod(d, d.plusDays(400)));
    }

    @Test
    void classByNatureThenByDescription() {
        assertEquals("overtime", DashboardService.cssClass("DE", "QUALQUER", false));
        assertEquals("negative", DashboardService.cssClass("FA", "", false));
        assertEquals("night", DashboardService.cssClass(null, "ADICIONAL NOTURNO", false));
        assertEquals("negative", DashboardService.cssClass(null, "SAÍDA ANTECIPADA", false));
        assertEquals("leave", DashboardService.cssClass(null, "OUTRO", true));
        assertEquals("vacation", DashboardService.cssClass(" ", "FÉRIAS", false));
        assertEquals("other", DashboardService.cssClass(null, "DSR", false));
        assertEquals("Atrasos na refeição", DashboardService.absenceType("ATRASO REFEICAO"));
        assertEquals("Faltas", DashboardService.absenceType("falta"));
    }

    @Test
    void estimatedValueUsesHourValueTimesFactorInCents() {
        // salary 2200 / 220 h = 10/h; 90 min at factor 1.5 = 22.50
        when(dao.events())
                .thenReturn(
                        List.of(new DashboardDAO.EventRow(7, "HORA EXTRA 50%", "DE", new BigDecimal("1.5"), false)));
        when(dao.salaries()).thenReturn(List.of(new DashboardDAO.SalaryRow(3, new BigDecimal("2200"), null)));
        when(dao.totals(any(), any(), eq(null))).thenReturn(List.of(new DashboardDAO.TotalRow(3, 7, 90, 2)));
        when(dao.daily(any(), any(), eq(null)))
                .thenReturn(List.of(new DashboardDAO.DayRow(LocalDate.of(2026, 1, 2), 3, 7, 45)));
        CredentialsDTO who =
                new CredentialsDTO(1L, 1L, "rh", "t", "s", null, false, false, null, Set.of(), Set.of(), "ip");
        DashboardDTO d = service.data(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), who);
        assertEquals(22.5, d.totals().get(0).estimatedValue());
        assertEquals("overtime", d.events().get(0).cssClass());
        assertEquals("2026-01-02", d.days().get(0).date());
        assertEquals(0.1, DashboardService.estimatedValue(6, 1, 0)); // factor 0 counts as 1
    }
}
