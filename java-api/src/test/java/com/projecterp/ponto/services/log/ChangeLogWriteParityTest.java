package com.projecterp.ponto.services.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.log.ChangeLogDAO;
import com.projecterp.ponto.dtos.log.LogDTO;
import com.projecterp.ponto.security.CredentialsDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

/*
 * The change log writes log_api and hs_tb_01981 exactly as production (8684ec2) did: the same action for the camelCase
 * routes, js_dados "{}" next to the changes, the values compared and shown as before, the JSON of the observation.
 */
class ChangeLogWriteParityTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final CredentialsDTO WHO =
            new CredentialsDTO(1L, 1L, "rh", "t", "s", null, false, false, null, Set.of(), Set.of(), "10.0.0.9");

    @Test
    void camelCaseUserRoutesKeepTheStoredAction() {
        assertEquals("NOVA_SENHA", ChangeLogRules.action("POST", "/api/users/3/newPassword"));
        assertEquals("MFA_DESLIGAR", ChangeLogRules.action("POST", "/api/users/3/disableMfa"));
    }

    @Test
    void emptyValuesAreTheSameAsNoValue() {
        // the old comparison: null, false, 0 and "" are all "nothing", so going from one to another is no change
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("ck_ativo_x", false);
        before.put("nm_qtd_x", 0);
        before.put("ds_obs_x", null);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("ck_ativo_x", null);
        after.put("nm_qtd_x", null);
        after.put("ds_obs_x", "");
        assertEquals(Map.of(), ChangeLogRules.diff(before, after));
    }

    @Test
    void valuesAreShownAsBefore() {
        String zone = ZoneId.systemDefault().getDisplayName(TextStyle.FULL, Locale.getDefault());
        String offset = LocalDateTime.of(2026, 11, 23, 10, 5, 7)
                .atZone(ZoneId.systemDefault())
                .getOffset()
                .getId()
                .replace(":", "")
                .replace("Z", "+0000");
        assertEquals(
                "Mon Nov 23 2026 10:05:07 GMT" + offset + " (" + zone + ")",
                ChangeLogFormat.value(LocalDateTime.of(2026, 11, 23, 10, 5, 7)));
        assertEquals(
                "Mon Nov 23 2026 00:00:00 GMT" + offset + " (" + zone + ")",
                ChangeLogFormat.value(LocalDate.of(2026, 11, 23)));
        assertEquals("08:00:00", ChangeLogFormat.value(LocalTime.of(8, 0)));
        assertEquals("45", ChangeLogFormat.value(45.0));
        assertEquals("1.5", ChangeLogFormat.value(1.5));
        assertEquals("5.00", ChangeLogFormat.value(new BigDecimal("5.00")));
        assertEquals(
                "{\"a\":[\"x\\u0001\",\"\\\"y\\\"\"]}", ChangeLogFormat.json(Map.of("a", List.of("x\u0001", "\"y\""))));
        // a null CPF in the body is written as "" (not null)
        assertEquals("{\"cpf\":\"\"}", ChangeLogFormat.json(ChangeLogRules.sanitize(JSON.readTree("{\"cpf\":null}"))));
    }

    @Test
    void dataIsAlwaysWrittenAndEmptyNextToTheChanges() {
        ChangeLogDAO dao = mock(ChangeLogDAO.class);
        AuditDAO audit = mock(AuditDAO.class);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("pk_id_hs_tb_01170", 7);
        row.put("ds_nome_hs_tb_01170", "ANA");
        Map<String, Object> now = new LinkedHashMap<>(row);
        now.put("ds_nome_hs_tb_01170", "ANA MARIA");
        when(dao.snapshot(anyString(), anyInt())).thenReturn(now);
        new ChangeLogWriter(dao, audit, JSON)
                .write(
                        WHO,
                        "PUT",
                        "/api/persons/7",
                        JSON.readTree("{\"name\":\"ANA MARIA\"}"),
                        new ChangeLogWriter.Before("hs_tb_01170", 7, row));
        ArgumentCaptor<LogDTO.ChangeRecord> record = ArgumentCaptor.forClass(LogDTO.ChangeRecord.class);
        verify(dao).insert(record.capture());
        assertEquals("{}", record.getValue().data());
        assertEquals("7", record.getValue().record());
        assertEquals(
                Map.of("nome", List.of("ANA", "ANA MARIA")), record.getValue().changes());
        verify(audit)
                .log(
                        eq(WHO),
                        eq("U"),
                        eq("hs_tb_01170"),
                        eq("[API_CADASTRO] ALTERAR PUT /api/persons/7 por rh (10.0.0.9) colaborador 7 — mudou: nome"
                                + " {\"nome\":[\"ANA\",\"ANA MARIA\"]}"));
    }

    @Test
    void aSummaryOver4000CharactersWasNeverWritten() {
        ChangeLogDAO dao = mock(ChangeLogDAO.class);
        AuditDAO audit = mock(AuditDAO.class);
        String big = "x".repeat(290);
        StringBuilder body = new StringBuilder("{");
        for (int i = 0; i < 20; i++)
            body.append(i > 0 ? "," : "")
                    .append("\"k")
                    .append(i)
                    .append("\":\"")
                    .append(big)
                    .append('"');
        new ChangeLogWriter(dao, audit, JSON)
                .write(WHO, "POST", "/api/x", JSON.readTree(body.append('}').toString()), null);
        verify(dao, never()).insert(any());
        verify(audit, never()).log(any(), any(), any(), any());
    }
}
