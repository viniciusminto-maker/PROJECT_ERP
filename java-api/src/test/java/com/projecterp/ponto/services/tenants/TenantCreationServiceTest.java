package com.projecterp.ponto.services.tenants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.dtos.tenants.TenantCreateDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** New tenant: the input rules and the sample punches (late arrival, missing punch, overtime). */
class TenantCreationServiceTest {

    @Test
    void identifiersAndSchemaFollowThePattern() {
        TenantCreationService.NewTenant t =
                TenantCreationService.validate(new TenantCreateDTO(" Cliente1 ", "Cliente Um", null, null, null, null));
        assertEquals("cliente1", t.id());
        assertEquals("projecterp_cliente1", t.schema());
        assertTrue(t.sample());
        assertThrows(
                BusinessException.class,
                () -> TenantCreationService.validate(new TenantCreateDTO("1abc", "x", null, null, null, null)));
        assertThrows(
                BusinessException.class,
                () -> TenantCreationService.validate(new TenantCreateDTO("abc", "", null, null, null, null)));
        assertThrows(
                BusinessException.class,
                () -> TenantCreationService.validate(new TenantCreateDTO("abc", "x", null, "a b", null, null)));
        assertFalse(
                TenantCreationService.validate(new TenantCreateDTO("abc", "x", null, "SATURNO_1", null, true))
                        .sample(),
                "an import never creates the sample data");
    }

    @Test
    void labelTrimAndEmptySchemaAsTheLegacyApi() {
        // Js.trim of before: the no-break space also goes; schema "" = the default (Js.or)
        TenantCreationService.NewTenant t =
                TenantCreationService.validate(new TenantCreateDTO("cliente2", " Cliente Dois ", "", null, null, null));
        assertEquals("Cliente Dois", t.label());
        assertEquals("projecterp_cliente2", t.schema());
    }

    @Test
    void templateTablesWithPersonalDataAreNeverCopied() {
        assertTrue(TenantCreationService.DO_NOT_COPY.contains("hs_tb_01170"));
        assertTrue(TenantCreationService.DO_NOT_COPY.contains("faces"));
        assertTrue(TenantCreationService.DO_NOT_COPY.contains("hs_tb_01311"));
        // the allowlist never contains personal data, API tables or anything of the denylist
        for (String personal : TenantCreationService.DO_NOT_COPY)
            assertFalse(TenantCreationService.CONFIGURATION_TABLES.contains(personal), personal);
        for (String table : TenantCreationService.CONFIGURATION_TABLES) {
            assertFalse(table.endsWith("_api"), table);
            assertFalse(table.contains("people") || table.contains("motorista") || table.contains("hierarquia"), table);
        }
        assertTrue(TenantCreationService.CONFIGURATION_TABLES.contains("hs_tb_01100")); // events
        assertTrue(TenantCreationService.CONFIGURATION_TABLES.contains("event_kinds")); // their categories (V49)
        assertTrue(TenantCreationService.CONFIGURATION_TABLES.contains("hs_tb_01140")); // schedules
    }

    @Test
    void samplePunchesFollowTheSchedule() {
        Map<String, Object> schedule = new HashMap<>();
        for (String d : new String[] {"seg", "ter", "qua", "qui", "sex"}) {
            schedule.put("cd_" + d + "_entrada", 480);
            schedule.put("cd_" + d + "_saidarefeicao", 720);
            schedule.put("cd_" + d + "_entradarefeicao", 780);
            schedule.put("cd_" + d + "_saida", 1020);
        }
        List<LocalDate> week = List.of(
                LocalDate.of(2026, 11, 16), // monday
                LocalDate.of(2026, 11, 17),
                LocalDate.of(2026, 11, 18),
                LocalDate.of(2026, 11, 19),
                LocalDate.of(2026, 11, 20),
                LocalDate.of(2026, 11, 21), // saturday: day off
                LocalDate.of(2026, 11, 22));
        List<LocalDateTime> carla = TenantCreationService.punchesOf(2, schedule, week);
        assertEquals(5 * 4 - 1, carla.size(), "one missing punch");
        assertEquals(LocalDateTime.of(2026, 11, 17, 8, 25), carla.get(4), "25 minutes late on the 2nd day");
        List<LocalDateTime> bruno = TenantCreationService.punchesOf(1, schedule, week);
        assertEquals(LocalDateTime.of(2026, 11, 18, 18, 10), bruno.get(11), "1h10 of overtime on the 3rd day");
        assertTrue(bruno.stream().noneMatch(p -> p.toLocalDate().getDayOfMonth() > 20));
    }
}
