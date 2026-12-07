package com.projecterp.ponto.services.imports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.imports.ImportDAO;
import com.projecterp.ponto.dao.imports.ImportDAO.Target;
import com.projecterp.ponto.dao.imports.SaturnoDAO;
import com.projecterp.ponto.dtos.imports.RegistrationImportDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The Saturno import rules with the DAOs mocked (no SQL Server, no PostgreSQL). */
class ImportServiceTest {
    private SaturnoDAO saturno;
    private ImportDAO imports;
    private Target target;
    private ImportService service;
    private final CredentialsDTO master = new CredentialsDTO(
            1L, 1L, "admin", "acme", "s", null, true, false, null, Set.of(), Set.of(), "127.0.0.1");

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        saturno = mock(SaturnoDAO.class);
        imports = mock(ImportDAO.class);
        target = mock(Target.class);
        service = new ImportService(saturno, imports);
        when(imports.exists("empresa2")).thenReturn(true);
        when(imports.inTransaction(eq("empresa2"), anyBoolean(), any()))
                .thenAnswer(i -> ((Function<Target, Object>) i.getArgument(2)).apply(target));
        when(target.parameterId(1)).thenReturn(10);
        when(target.scheduleId(2)).thenReturn(20);
        when(target.columns())
                .thenReturn(List.of(
                        new Target.Column("hs_tb_01050", "pk_id_tb_01050", true, "integer"),
                        new Target.Column("hs_tb_01050", "cd_cod_tb_01050", false, "integer"),
                        new Target.Column("hs_tb_01050", "ds_rz_tb_01050", false, "character varying"),
                        new Target.Column("hs_tb_01050", "ds_cnpj_tb_01050", false, "character varying"),
                        new Target.Column("hs_tb_01050", "ck_exc_tb_01050", false, "boolean"),
                        new Target.Column("hs_tb_01170", "pk_id_hs_tb_01170", true, "integer"),
                        new Target.Column("hs_tb_01170", "nm_codch_hs_tb_01170", false, "bigint"),
                        new Target.Column("hs_tb_01170", "ds_nome_hs_tb_01170", false, "character varying"),
                        new Target.Column("hs_tb_01170", "fk_empr_hs_tb_01170", false, "integer"),
                        new Target.Column("hs_tb_01170", "ck_calc_hs_tb_01170", false, "integer")));
        when(target.insert(anyString(), any(), anyString())).thenReturn(100);
    }

    private static RegistrationImportDTO body(Boolean simulate) {
        return new RegistrationImportDTO("SATURNO", "empresa2", simulate, "", 1, 2);
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private void saturnoRegistration(List<Map<String, Object>> companies, List<Map<String, Object>> employees) {
        when(saturno.registration("", "SATURNO"))
                .thenReturn(new SaturnoDAO.Registration(
                        companies, List.of(), List.of(), List.of(), List.of(), employees, List.of()));
    }

    @Test
    void defaultsOfAnUnknownTenantAre404() {
        assertThrows(NotFoundException.class, () -> service.defaults("nope"));
    }

    @Test
    void unknownTargetTenantIsARuleError() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.importRegistration(new RegistrationImportDTO("S", "nope", null, null, 1, 2), master));
        assertEquals("Escolha a base de destino.", e.getMessage());
        verify(saturno, never()).registration(any(), any());
    }

    @Test
    void defaultParameterAndScheduleAreRequired() {
        saturnoRegistration(List.of(), List.of());
        when(target.parameterId(9)).thenReturn(null);
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.importRegistration(
                        new RegistrationImportDTO("SATURNO", "empresa2", null, "", 9, 2), master));
        assertEquals("Escolha o parâmetro padrão.", e.getMessage());
        e = assertThrows(
                BusinessException.class,
                () -> service.importRegistration(
                        new RegistrationImportDTO("SATURNO", "empresa2", null, "", 1, null), master));
        assertEquals("Escolha o horário padrão.", e.getMessage());
    }

    @Test
    void simulatesUnlessFalseIsSent() {
        saturnoRegistration(List.of(), List.of());
        assertTrue(service.importRegistration(body(null), master).simulated());
        verify(imports).inTransaction(eq("empresa2"), eq(true), any());
        assertEquals(false, service.importRegistration(body(false), master).simulated());
    }

    @Test
    @SuppressWarnings("unchecked")
    void companyMatchesByCnpjAndANewOneGetsTheNextFreeCode() {
        when(target.companies()).thenReturn(List.of(new Target.Company(5, "12.345.678/0001-90", "ACME", 1)));
        when(target.maxCompanyCode()).thenReturn(7);
        saturnoRegistration(
                List.of(
                        row(
                                "pk_id_tb_01050",
                                1,
                                "ds_cnpj_tb_01050",
                                "12345678000190",
                                "ds_rz_tb_01050",
                                "X",
                                "cd_cod_tb_01050",
                                1),
                        row(
                                "pk_id_tb_01050",
                                2,
                                "ds_cnpj_tb_01050",
                                "99",
                                "ds_rz_tb_01050",
                                "NEW",
                                "cd_cod_tb_01050",
                                new BigDecimal("1.0"))),
                List.of());
        RegistrationImportResultDTO r = service.importRegistration(body(false), master);
        assertEquals(1, r.companies().created());
        assertEquals(1, r.companies().existing());
        ArgumentCaptor<Map<String, Object>> values = ArgumentCaptor.forClass(Map.class);
        verify(target).insert(eq("hs_tb_01050"), values.capture(), eq("pk_id_tb_01050"));
        assertEquals("8", values.getValue().get("cd_cod_tb_01050"));
        assertEquals(false, values.getValue().get("ck_exc_tb_01050"));
        assertEquals("NEW", values.getValue().get("ds_rz_tb_01050"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void employeesAreSkippedByBadgeOrCpfAndBitBecomesANumber() {
        when(target.companies()).thenReturn(List.of(new Target.Company(5, "", "ACME", 1)));
        when(target.employees()).thenReturn(List.of(new Target.Employee("10", "123.456.789-01")));
        when(saturno.registration("", "SATURNO"))
                .thenReturn(new SaturnoDAO.Registration(
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(
                                row("pk_id_hs_tb_01170", 1, "nm_codch_hs_tb_01170", 10L, "ds_nome_hs_tb_01170", "ANA"),
                                row("pk_id_hs_tb_01170", 2, "nm_codch_hs_tb_01170", 11L, "ds_nome_hs_tb_01170", "BIA"),
                                row(
                                        "pk_id_hs_tb_01170",
                                        3,
                                        "nm_codch_hs_tb_01170",
                                        12L,
                                        "ds_nome_hs_tb_01170",
                                        "CAU",
                                        "ck_calc_hs_tb_01170",
                                        true)),
                        List.of(row("fk_id_tb_01170", 2, "ds_cpf_numero", "12345678901"))));
        RegistrationImportResultDTO r = service.importRegistration(body(false), master);
        assertEquals(1, r.employees().imported());
        assertEquals(2, r.employees().skipped());
        assertEquals(
                List.of("ANA (crachá 10): crachá já existe", "BIA (crachá 11): CPF já cadastrado"),
                r.employees().reasons());
        ArgumentCaptor<Map<String, Object>> values = ArgumentCaptor.forClass(Map.class);
        verify(target).insert(eq("hs_tb_01170"), values.capture(), eq("pk_id_hs_tb_01170"));
        assertEquals("1", values.getValue().get("ck_calc_hs_tb_01170"));
        assertEquals("5", values.getValue().get("fk_empr_hs_tb_01170"));
        assertEquals("12", values.getValue().get("nm_codch_hs_tb_01170"));
    }

    @Test
    void textOfNumbersIsWrittenAsBefore() {
        assertEquals("5", RegistrationImporter.text(new BigDecimal("5.00")));
        assertEquals("1.5", RegistrationImporter.text(1.5d));
        assertEquals("0", RegistrationImporter.text(BigDecimal.ZERO));
        assertEquals(null, RegistrationImporter.bindValue(null));
        assertEquals(true, RegistrationImporter.bindValue(true));
    }
}
