package com.projecterp.ponto.services.closure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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

import com.projecterp.ponto.dao.closure.ClosureDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.HourBankDTO;
import com.projecterp.ponto.dtos.closure.UndoSettlementDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The closure rules of the legacy ClosureService, now without HTTP and without SQL (DAOs mocked). */
class ClosureServiceTest {
    private final ClosureDAO dao = mock(ClosureDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final ClosureService service = new ClosureService(dao, audit, scope);
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 7L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");
    private static final CompanyRefDTO COMPANY =
            new CompanyRefDTO(3, 1, "EMPRESA X", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

    @Test
    void unknownCompanyIs404AndScopeIsChecked() {
        assertThrows(NotFoundException.class, () -> service.company(9, WHO));
        doThrow(new ForbiddenException("x", "COMPANY_FORBIDDEN")).when(scope).checkCompany(any(), eq(5));
        assertThrows(ForbiddenException.class, () -> service.company(5, WHO));
        verify(dao, never()).company(5);
    }

    @Test
    void openPreviousShiftsTheMonthAndAuditsWithTheRealUser() {
        when(dao.company(3)).thenReturn(COMPANY);
        var r = service.openPrevious(3, WHO);
        assertEquals(LocalDate.of(2026, 10, 1), r.period().start());
        assertEquals(LocalDate.of(2026, 10, 31), r.period().end());
        assertTrue(r.message().startsWith("Período 01/10/2026 a 31/10/2026 reaberto para CONSULTA"));
        verify(dao).updatePeriod(3, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
        verify(audit)
                .log(WHO, "U", "HS_TB_01050", "REABERTURA DE PERIODO EMPRESA X: 01/10/2026 A 31/10/2026 (CONSULTA)");
    }

    @Test
    void historyKeepsTheLatestSummaryAndMarksTheLog() {
        when(dao.company(3)).thenReturn(COMPANY);
        when(dao.closureLog())
                .thenReturn(List.of(new ClosureDAO.LogRow(
                        "FECHAMENTO EMPRESA X 01/10/2026 A 31/10/2026; NOVO PERIODO 01/11/2026 A 30/11/2026; 0 ERRO(S)",
                        LocalDateTime.of(2026, 11, 1, 8, 0))));
        LocalDate s = LocalDate.of(2026, 10, 1), e = LocalDate.of(2026, 10, 31);
        when(dao.closedPeriods(3, LocalDate.of(2026, 11, 1)))
                .thenReturn(List.of(
                        new ClosureDAO.ClosedPeriodRow(
                                s, LocalDate.of(2026, 10, 15), 2, LocalDateTime.of(2026, 10, 16, 0, 0)),
                        new ClosureDAO.ClosedPeriodRow(s, e, 5, LocalDateTime.of(2026, 11, 1, 8, 0)),
                        new ClosureDAO.ClosedPeriodRow(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), 4, null)));
        when(dao.bankClosings(3)).thenReturn(Map.of(202610, 5));
        var h = service.historyOf(3, WHO);
        assertEquals(2, h.items().size());
        assertEquals(e, h.items().get(0).end());
        assertEquals("system", h.items().get(0).source());
        assertEquals(5, h.items().get(0).bankEmployees());
        assertEquals("legacy", h.items().get(1).source());
        assertFalse(h.reopened());
    }

    @Test
    void hourBankSkipsZeroAndSuggestsTheMostFrequentEvent() {
        when(dao.company(3)).thenReturn(COMPANY);
        when(dao.bankBalances(any(), any(), anyInt()))
                .thenReturn(List.of(
                        new ClosureDAO.BankBalanceRow(1, "ANA", "RH", " 02:00 "),
                        new ClosureDAO.BankBalanceRow(2, "BIA", "RH", "00:00"),
                        new ClosureDAO.BankBalanceRow(3, "CAU", "TI", "-01:30")));
        when(dao.surplusEvents(3))
                .thenReturn(List.of(new ClosureDAO.SurplusRow(1, 50, 60), new ClosureDAO.SurplusRow(3, 50, null)));
        HourBankDTO r = service.hourBank(3, null, null, WHO);
        assertEquals(2, r.items().size());
        assertEquals("02:00", r.items().get(0).balance());
        assertEquals(-90, r.items().get(1).minutes());
        assertEquals(50, r.suggestion().payment());
        assertEquals(60, r.suggestion().discount());
        assertEquals(List.of("CAU"), r.withoutParameter());
        assertEquals(1, r.totals().positive());
        assertEquals(1, r.totals().negative());
    }

    @Test
    void hourBankRefusesAnInvertedPeriod() {
        when(dao.company(3)).thenReturn(COMPANY);
        var ex = assertThrows(
                BusinessException.class,
                () -> service.hourBank(3, LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 1), WHO));
        assertEquals("A data inicial não pode ser maior que a final.", ex.getMessage());
    }

    @Test
    void undoSettlementSimulatesOrRemovesThePreviousMonth() {
        when(dao.company(3)).thenReturn(COMPANY);
        when(dao.settlementCount(3, LocalDate.of(2026, 10, 31))).thenReturn(new ClosureDAO.SettlementCount(4, 2));
        var sim = service.undoSettlement(new UndoSettlementDTO(3, null, true), WHO);
        assertTrue(sim.simulated());
        assertEquals(4, sim.postings());
        assertNull(sim.message());
        when(dao.deleteSettlement(3, LocalDate.of(2026, 10, 31))).thenReturn(4);
        var done = service.undoSettlement(new UndoSettlementDTO(3, null, false), WHO);
        assertEquals(4, done.removed());
        assertTrue(done.message().startsWith("Quitação de 10/2026 desfeita em EMPRESA X: 4 lançamento(s)"));
        verify(audit)
                .log(WHO, "D", "HS_TB_01322", "DESFEZ QUITACAO BANCO DE HORAS EMPRESA X MES 10/2026: 4 LANCAMENTO(S)");
        assertInstanceOf(String.class, ClosureService.SETTLE_MOVED);
    }
}
