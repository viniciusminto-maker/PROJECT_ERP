package com.projecterp.ponto.services.fiscal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dao.fiscal.FiscalDAO;
import com.projecterp.ponto.dao.fiscal.FiscalDAO.ClockPunchRow;
import com.projecterp.ponto.dao.fiscal.FiscalDAO.PersonDocsRow;
import com.projecterp.ponto.dtos.fiscal.AfdRequestDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalConfigSaveDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.model.AfdLayout;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/** Fiscal files: AEJ employee filter, REP-P configuration, AFD of another establishment, rebuilt AFD records. */
class FiscalServiceTest {
    final FiscalDAO fiscal = mock(FiscalDAO.class);
    final ArpDAO arpDao = mock(ArpDAO.class);
    final CompanyScopeService scope =
            new CompanyScopeService(mock(com.projecterp.ponto.dao.scope.CompanyScopeDAO.class));
    final FiscalService service = new FiscalService(
            fiscal,
            arpDao,
            new ArpRecordService(arpDao),
            new SignatureService("", ""),
            scope,
            mock(PlatformTransactionManager.class));

    static CredentialsDTO user(List<Integer> companies) {
        return new CredentialsDTO(
                1L, 1L, "rh", "acme", "s", companies, false, false, null, Set.of(), Set.of(), "127.0.0.1");
    }

    @Test
    void aejFilterKeepsTheChosenEmployeesAndRecountsTheTrailer() {
        List<String> rows = List.of("01|x", "03|7|123|", "03|8|456|", "05|7|a", "05|8|b", "99|1|0|2|0|2|0|0|0|");
        List<String> out = FiscalService.filterAej(rows, Set.of(7));
        assertEquals(List.of("01|x", "03|7|123|", "05|7|a", "99|1|0|1|0|1|0|0|0|"), out);
    }

    @Test
    void onlyAnUnrestrictedAdministratorSavesTheConfiguration() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.saveConfig(new FiscalConfigSaveDTO("1", "", ""), user(List.of(1))));
        assertEquals(
                "Somente administrador (sem restrição de empresa) altera a configuração do REP-P.", e.getMessage());
        assertThrows(
                BusinessException.class,
                () -> service.saveConfig(new FiscalConfigSaveDTO("", "123", ""), user(null)),
                "CPF with less than 11 digits");
    }

    @Test
    void afdOfAnotherEstablishmentIsRefused() {
        when(arpDao.company(1)).thenReturn(new ArpDAO.CompanyRow(1, "A", "11222333000181", null, null));
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.afd(new AfdRequestDTO("RP99999999000199", null, null, 1, null), user(null)));
        assertEquals("Este REP-P é de outro estabelecimento: escolha a empresa dona do CNPJ/CPF.", e.getMessage());
    }

    @Test
    void afdOfACompanyOutsideTheUserScopeIsForbidden() {
        assertThrows(
                ForbiddenException.class,
                () -> service.afd(
                        new AfdRequestDTO("123", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 2, null),
                        user(List.of(1))));
    }

    @Test
    void rebuiltRecordsUseCrcOnTheClockAndTheChainedHashOnTheOldSeries() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 5, 8, 0);
        FiscalService.Owners owners = new FiscalService.Owners(
                Map.of(), Map.of("12345678909", new PersonDocsRow(7, null, "12345678909")), Map.of());
        List<ClockPunchRow> punches = List.of(
                new ClockPunchRow("1", null, "12345678909", t, t, "X", "Y", null),
                new ClockPunchRow("2", null, "", t, t, "X", "Y", null),
                new ClockPunchRow("3", null, "99999999999", t, t, "X", "Y", null));
        FiscalService.Rebuilt repc = FiscalService.rebuildRecords(punches, owners, false);
        String base = "0000000013" + AfdLayout.dh(t) + "012345678909";
        assertEquals(List.of(base + AfdLayout.crc16(base)), repc.lines());
        assertEquals(1, repc.anonymous());
        assertEquals(1, repc.outside());
        FiscalService.Rebuilt old = FiscalService.rebuildRecords(punches.subList(0, 1), owners, true);
        String b7 = "0000000017" + AfdLayout.dh(t) + "012345678909" + AfdLayout.dh(t) + "02" + "0";
        assertEquals(b7 + AfdLayout.sha256Latin1(b7), old.lines().get(0));
    }
}
