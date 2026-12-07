package com.projecterp.ponto.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindException;

/** English variable names with the old ones as aliases, typed and validated (ml-7, review #7 item 26). */
class ApiPropertiesTest {

    private static ApiProperties bind(Map<String, String> env) {
        return ApiProperties.bind(name -> EnvAliases.resolve(name, env::get));
    }

    @Test
    void oldNamesStillWork() {
        ApiProperties p = bind(Map.of("SENHA_EXPIRA_DIAS", "45", "CREDENCIAL_COLABORADOR", "aviso"));
        assertEquals(45, p.security().passwordExpiryDays());
        assertFalse(p.security().employeeCredentialRequired());
    }

    @Test
    void englishNameWinsOverTheOldOne() {
        ApiProperties p = bind(Map.of("PASSWORD_EXPIRY_DAYS", "30", "SENHA_EXPIRA_DIAS", "45", "PANEL_ENV", "qa"));
        assertEquals(30, p.security().passwordExpiryDays());
        assertEquals("qa", p.server().panelEnv());
        assertEquals("SENHA_EXPIRA_DIAS", EnvAliases.legacy("PASSWORD_EXPIRY_DAYS"));
        assertEquals("PASSWORD_EXPIRY_DAYS", EnvAliases.english("SENHA_EXPIRA_DIAS"));
        assertNull(EnvAliases.legacy("PORT"));
    }

    @Test
    void defaults() {
        ApiProperties p = bind(Map.of());
        assertEquals(3000, p.server().port());
        assertEquals(3100, p.server().adminPort());
        assertEquals("project_erp_new", p.database().masterSchema());
        assertTrue(p.security().employeeCredentialRequired());
        assertTrue(p.jobs().dayOpening());
        assertFalse(p.database().toString().contains("password"));
    }

    /* PE-18 review: DB_CREATE_SCHEMAS has one typed source (Main passes it down to the migrations) */
    @Test
    void createSchemasIsOffUnlessANewInstallationTurnsItOn() {
        assertFalse(bind(Map.of()).database().createSchemas());
        assertTrue(bind(Map.of("DB_CREATE_SCHEMAS", "true")).database().createSchemas());
        assertTrue(bind(Map.of("DB_CREATE_SCHEMAS", "1")).database().createSchemas());
        assertFalse(bind(Map.of("DB_CREATE_SCHEMAS", "0")).database().createSchemas());
        assertThrows(BindException.class, () -> bind(Map.of("DB_CREATE_SCHEMAS", "talvez")));
    }

    @Test
    void invalidValueStopsTheStartup() {
        assertThrows(BindException.class, () -> bind(Map.of("PG_SCHEMA_MASTER", "x; drop")));
        assertThrows(BindException.class, () -> bind(Map.of("ADMIN_PORT", "70000")));
        assertThrows(BindException.class, () -> bind(Map.of("CREDENCIAL_COLABORADOR", "talvez")));
    }
}
