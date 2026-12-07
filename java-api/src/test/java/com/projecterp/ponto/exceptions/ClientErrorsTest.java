package com.projecterp.ponto.exceptions;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class ClientErrorsTest {

    @Test
    void businessMessagesPass() {
        assertEquals("Informe a data.", ClientErrors.message("t", new BusinessException("Informe a data.")));
    }

    @Test
    void routineRaiseExceptionPassesFirstLineOnly() {
        SQLException raised =
                new SQLException("ERROR: saldo inválido\n  Where: PL/pgSQL function calculo_008", "P0001");
        assertEquals("saldo inválido", ClientErrors.message("t", new RuntimeException("SQL [call]", raised)));
    }

    @Test
    void databaseDetailNeverReachesTheClient() {
        SQLException constraint = new SQLException(
                "ERROR: duplicate key value violates unique constraint \"pk_x\"\n  Detail: Key (cpf)=(12345678900) exists.",
                "23505");
        String m = ClientErrors.message("t", new RuntimeException("SQL [insert]", constraint));
        assertTrue(m.startsWith("Erro no servidor (referência "), m);
        assertFalse(m.contains("constraint") || m.contains("cpf") || m.contains("123"), m);
        String npe = ClientErrors.message("t", new NullPointerException("campo x"));
        assertFalse(npe.contains("campo x"), npe);
    }
}
