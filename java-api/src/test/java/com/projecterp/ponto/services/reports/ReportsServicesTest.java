package com.projecterp.ponto.services.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.reports.ReportsDAO;
import com.projecterp.ponto.dao.reports.ReportsDAO.ClosureRow;
import com.projecterp.ponto.dtos.reports.PayrollExportDTO;
import com.projecterp.ponto.dtos.reports.ReportRequestDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.GridService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The report rules of the legacy ReportsService/PayrollExportService, without HTTP and without SQL (DAO mocked). */
class ReportsServicesTest {
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");

    private final ReportsDAO dao = mock(ReportsDAO.class);
    private final ReportsService reports =
            new ReportsService(dao, mock(GridService.class), mock(CompanyScopeService.class));
    private final PayrollExportService payroll = new PayrollExportService(dao, mock(CompanyScopeService.class));

    private static ReportRequestDTO request(LocalDate start, LocalDate end, LocalDate reference) {
        return new ReportRequestDTO(
                start, end, reference, null, null, null, null, false, null, false, null, null, null, null, false);
    }

    private static ClosureRow row(String badge, String name, Integer code, String value, String type, Boolean payroll) {
        return new ClosureRow(
                "EMPRESA",
                "123",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
                "RH",
                badge,
                "F" + badge,
                name,
                "ANALISTA",
                "A",
                code,
                code == null ? null : "EVENTO " + code,
                value == null ? null : new BigDecimal(value),
                type,
                payroll,
                true);
    }

    @Test
    void periodKeepsTheOldMessages() {
        LocalDate d = LocalDate.of(2026, 1, 1);
        assertEquals(
                "Informe a data inicial e a final.",
                assertThrows(BusinessException.class, () -> ReportsService.period(request(null, d, null), 62))
                        .getMessage());
        assertEquals(
                "A data inicial não pode ser maior que a final.",
                assertThrows(BusinessException.class, () -> ReportsService.period(request(d.plusDays(1), d, null), 62))
                        .getMessage());
        assertEquals(
                "Período muito grande. Use até 62 dias.",
                assertThrows(BusinessException.class, () -> ReportsService.period(request(d, d.plusDays(62), null), 62))
                        .getMessage());
        assertEquals(
                d.plusDays(61),
                ReportsService.period(request(d, d.plusDays(61), null), 62).end());
    }

    @Test
    void tooManyEmployeesIsRefused() {
        when(dao.filteredEmployees(any())).thenReturn(Collections.nCopies(301, 1));
        assertTrue(assertThrows(BusinessException.class, () -> reports.employees(request(null, null, null), WHO))
                .getMessage()
                .startsWith("Os filtros trouxeram 301 colaboradores."));
        when(dao.filteredEmployees(any())).thenReturn(List.of());
        assertEquals(
                "Nenhum colaborador encontrado com esses filtros.",
                assertThrows(BusinessException.class, () -> reports.employees(request(null, null, null), WHO))
                        .getMessage());
    }

    @Test
    void closureGroupsTheEventsByEmployeeAndFormatsThem() {
        when(dao.filteredEmployees(any())).thenReturn(List.of(1, 2));
        when(dao.closure(any(), anyBoolean(), anyBoolean(), anyString()))
                .thenReturn(List.of(
                        row("10", "ANA", 1, "-90", "H", true),
                        row("10", "ANA", 2, "1.5", "D", true),
                        row("20", "BIA", null, null, null, null)));
        var out = reports.closure(request(null, null, LocalDate.of(2026, 1, 15)), WHO);
        verify(dao).rollbackAtEnd();
        assertEquals(2, out.size());
        assertEquals("-01:30", out.get(0).events().get(0).display());
        assertEquals("1,50", out.get(0).events().get(1).display());
        assertTrue(out.get(1).events().isEmpty());
        assertEquals(
                "Informe uma data dentro do período de apuração que deseja ver.",
                assertThrows(BusinessException.class, () -> reports.closure(request(null, null, null), WHO))
                        .getMessage());
    }

    @Test
    void quantityFormats() {
        assertEquals("1,50", PayrollExportService.quantity(new BigDecimal("90"), "H", false, true));
        assertEquals("150", PayrollExportService.quantity(new BigDecimal("90"), "H", false, false));
        assertEquals("01:30", PayrollExportService.quantity(new BigDecimal("90"), "H", true, true));
        assertEquals("0130", PayrollExportService.quantity(new BigDecimal("90"), "H", true, false));
        assertEquals("2,00", PayrollExportService.quantity(new BigDecimal("2"), "D", false, true));
    }

    private static PayrollExportDTO.Request payrollRequest(String format, String id) {
        return new PayrollExportDTO.Request(
                LocalDate.of(2026, 1, 15), null, null, null, null, false, format, "decimal", id, "ansi", true);
    }

    @Test
    void payrollPreviewAndCsv() {
        when(dao.payrollEventCount()).thenReturn(2);
        when(dao.filteredEmployees(any())).thenReturn(List.of(1, 2));
        when(dao.closure(any(), anyBoolean(), anyBoolean(), anyString()))
                .thenReturn(List.of(
                        row("10", "JOÃO", 5, "60", "H", true),
                        row("10", "JOÃO", 5, "30", "H", true),
                        row("10", "JOÃO", 6, "30", "H", false),
                        row("20", "ANA", 5, "0", "H", true)));
        var preview = payroll.preview(payrollRequest("preview", "payrollCode"), WHO);
        assertEquals(1, preview.lines().size());
        assertEquals("1,50", preview.lines().getFirst().quantity());
        assertEquals(1, preview.employees());
        assertEquals(LocalDate.of(2026, 1, 1), preview.period().start());
        var file = payroll.file(payrollRequest("csv", "payrollCode"), WHO);
        assertEquals("folha_2026-01-15.csv", file.name());
        assertEquals("text/csv; charset=windows-1252", file.contentType());
        String text = new String(file.content(), java.nio.charset.Charset.forName("windows-1252"));
        assertEquals("FOLHA;CRACHA;NOME;EVENTO;DESCRICAO;QUANTIDADE;TIPO\r\nF10;10;JOÃO;5;EVENTO 5;1,50;H\r\n", text);
        var txt = payroll.file(payrollRequest("txt", "badge"), WHO);
        assertEquals(
                "000000000000010" + "00005" + "00000000150" + "H\r\n",
                new String(txt.content(), StandardCharsets.US_ASCII));
    }

    @Test
    void payrollFileWithoutMarkedEventsIsRefused() {
        when(dao.payrollEventCount()).thenReturn(0);
        assertTrue(assertThrows(BusinessException.class, () -> payroll.file(payrollRequest("csv", "payrollCode"), WHO))
                .getMessage()
                .startsWith("Nenhum evento de resumo está marcado"));
        assertNull(payroll.preview(payrollRequest(null, "payrollCode"), WHO).period());
    }
}
