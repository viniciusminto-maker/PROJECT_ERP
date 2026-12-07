package com.projecterp.ponto.services.nr1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.nr1.Nr1DAO;
import com.projecterp.ponto.dao.nr1.Nr1KeysDAO;
import com.projecterp.ponto.dtos.nr1.Nr1ActivationDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The NR-1 key rules (master, legal basis, responsible person, term) and their records, DAOs mocked. */
class Nr1SettingsServiceTest {
    private final Nr1DAO dao = mock(Nr1DAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final Nr1SettingsService service = new Nr1SettingsService(dao, audit);
    private final Nr1KeysDAO keys = mock(Nr1KeysDAO.class);
    private final Nr1KeyService keyService = new Nr1KeyService(keys);

    private static CredentialsDTO who(boolean master) {
        return new CredentialsDTO(
                1L, 1L, "admin", "acme", "s", null, master, false, null, Set.of(), Set.of(), "10.0.0.1");
    }

    private static Nr1ActivationDTO on(String legal) {
        return new Nr1ActivationDTO(true, legal, "maria  da silva", "529.982.247-25", true);
    }

    @Test
    void onlyTheMasterSwitches() {
        ForbiddenException e =
                assertThrows(ForbiddenException.class, () -> service.saveCompany(3, on("x".repeat(20)), who(false)));
        assertEquals("Somente o usuário master pode ligar ou desligar o NR-1.", e.getMessage());
        verify(dao, never()).saveCompany(anyInt(), anyBoolean(), any(), any());
    }

    @Test
    void switchingOnNeedsLegalBasisResponsibleAndTerm() {
        assertTrue(assertThrows(BusinessException.class, () -> service.saveCompany(3, on("curta"), who(true)))
                .getMessage()
                .startsWith("Para ligar o NR-1, informe a base legal"));
        assertEquals(
                "Informe o nome completo do responsável pela desativação.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveCompany(
                                        3, new Nr1ActivationDTO(false, "", "Maria", "52998224725", null), who(true)))
                        .getMessage());
        assertEquals(
                "Informe um CPF válido do responsável.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveCompany(
                                        3,
                                        new Nr1ActivationDTO(true, "x".repeat(20), "Maria Silva", "111", true),
                                        who(true)))
                        .getMessage());
        assertEquals(
                "Para ligar o NR-1, o responsável precisa ler e aceitar o termo de ciência.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveCompany(
                                        3,
                                        new Nr1ActivationDTO(true, "x".repeat(20), "Maria Silva", "52998224725", false),
                                        who(true)))
                        .getMessage());
    }

    @Test
    void unknownCompanyIs404() {
        when(dao.companyExists(3)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.saveCompany(3, on("base legal escrita"), who(true)));
    }

    @Test
    void switchingOnRecordsTheAcknowledgementAndTheLog() {
        when(dao.companyExists(3)).thenReturn(true);
        var r = service.saveCompany(3, on("base legal escrita"), who(true));
        assertEquals("NR-1 ligado para a empresa.", r.message());
        verify(dao).saveCompany(3, true, "base legal escrita", "admin");
        ArgumentCaptor<Nr1DAO.Acknowledgement> ack = ArgumentCaptor.forClass(Nr1DAO.Acknowledgement.class);
        verify(dao).saveAcknowledgement(ack.capture());
        assertEquals("MARIA DA SILVA", ack.getValue().name());
        assertEquals("52998224725", ack.getValue().cpf());
        assertEquals(Nr1SettingsService.TERM, ack.getValue().term());
        assertEquals("10.0.0.1", ack.getValue().ip());
        assertEquals(64, ack.getValue().hash().length());
        verify(audit)
                .log(
                        any(),
                        eq("U"),
                        eq("NR1_EMPRESAS_API"),
                        eq("NR-1 LIGADO EMPRESA 3 POR admin - RESPONSAVEL MARIA DA SILVA CPF ***.982.247-** - BASE"
                                + " LEGAL: base legal escrita"));
    }

    @Test
    void legalBasisAndNameAreTrimmedLikeBefore() {
        // the old Js.trim also took the NBSP (text pasted from Word) off the edges
        when(dao.companyExists(3)).thenReturn(true);
        service.saveCompany(
                3,
                new Nr1ActivationDTO(true, "  base legal escrita ", " maria  da silva ", "529.982.247-25", true),
                who(true));
        verify(dao).saveCompany(3, true, "base legal escrita", "admin");
        ArgumentCaptor<Nr1DAO.Acknowledgement> ack = ArgumentCaptor.forClass(Nr1DAO.Acknowledgement.class);
        verify(dao).saveAcknowledgement(ack.capture());
        assertEquals("MARIA DA SILVA", ack.getValue().name());
        assertEquals("base legal escrita", ack.getValue().legalBasis());
    }

    @Test
    void keysOfAnUnknownTenantOrCompanyAre404() {
        when(keys.tenantExists("x")).thenReturn(false);
        assertThrows(NotFoundException.class, () -> keyService.save("x", "all", on("base legal escrita"), who(true)));
        when(keys.tenantExists("acme")).thenReturn(true);
        when(keys.activeCompanyIds("acme", 9)).thenReturn(List.of());
        assertThrows(
                NotFoundException.class, () -> keyService.save("acme", "9", on("base legal escrita"), who(true)));
    }

    @Test
    void keysSwitchEveryCompanyOfTheTenant() {
        when(keys.tenantExists("acme")).thenReturn(true);
        when(keys.activeCompanyIds("acme", null)).thenReturn(List.of(1, 2));
        var r = keyService.save("acme", "all", on("base legal escrita"), who(true));
        assertEquals(2, r.companies());
        assertEquals(
                "NR-1 ligado para 2 empresa(s) da base. As próximas batidas com rosto passam a gerar leitura.",
                r.message());
        verify(keys)
                .saveCompanies(
                        eq("acme"),
                        eq(List.of(1, 2)),
                        eq(true),
                        eq("base legal escrita"),
                        eq("admin"),
                        eq("10.0.0.1"),
                        any(),
                        any());
        verify(dao, never()).saveCompany(anyInt(), anyBoolean(), anyString(), anyString());
    }
}
