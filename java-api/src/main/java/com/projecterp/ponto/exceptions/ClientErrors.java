package com.projecterp.ponto.exceptions;

import java.sql.SQLException;
import java.util.Locale;
import lombok.extern.log4j.Log4j2;

/*
 * The text a client may see for a failure inside a job or a batch (closure, routines, publication, punch sync). Only
 * two kinds of message reach the client:
 *   - ApiErrorException / BusinessException: written for the user;
 *   - a RAISE EXCEPTION of OUR routines (SQLState P0001): also written for the user ("saldo inválido"), first line only.
 * Anything else (constraint, column, driver, NullPointerException…) goes to the log with ExUtils.formatEx and a
 * reference, and the client gets a generic text with that reference.
 */
@Log4j2
public final class ClientErrors {
    private ClientErrors() {}

    /** SQLState of a PL/pgSQL RAISE EXCEPTION without its own code */
    static final String RAISE_EXCEPTION = "P0001";

    public static String message(String context, Throwable e) {
        if (e instanceof ApiErrorException && e.getMessage() != null) return e.getMessage();
        String raised = raisedByRoutine(e);
        if (raised != null) return raised;
        String ref =
                Long.toString(System.currentTimeMillis() % 1_000_000_000L, 36).toUpperCase(Locale.ROOT);
        log.error(
                "[error {}] {} -> {}",
                ref,
                context,
                ExUtils.formatEx(e instanceof Exception x ? x : new RuntimeException(e)));
        return "Erro no servidor (referência " + ref
                + "). Tente de novo; se continuar, avise o suporte com esse número.";
    }

    /** the first line of a routine's RAISE EXCEPTION, without "ERROR: "; null when it is not one */
    static String raisedByRoutine(Throwable e) {
        for (Throwable t = e; t != null && t.getCause() != t; t = t.getCause()) {
            if (t instanceof SQLException sql
                    && RAISE_EXCEPTION.equals(sql.getSQLState())
                    && sql.getMessage() != null) {
                String m = sql.getMessage().replaceFirst("^ERROR: ", "");
                int line = m.indexOf('\n');
                return (line > 0 ? m.substring(0, line) : m).trim();
            }
        }
        return null;
    }
}
