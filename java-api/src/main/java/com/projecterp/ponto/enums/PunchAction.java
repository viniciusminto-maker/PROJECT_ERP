package com.projecterp.ponto.enums;

import java.util.Locale;

/*
 * What the timesheet does with one punch (POST /api/timesheet/punches/{id}/{action}). Path value in lower case:
 * disregard (old desconsiderar: O -> D), restore (restaurar: D -> O), delete (excluir: only included punches).
 */
public enum PunchAction {
    DISREGARD("Batida desconsiderada."),
    RESTORE("Batida restaurada."),
    DELETE("Batida excluída.");

    private final String doneMessage;

    PunchAction(String doneMessage) {
        this.doneMessage = doneMessage;
    }

    /** the message after the action (PT-BR) */
    public String doneMessage() {
        return doneMessage;
    }

    /** the action of a path value (disregard|restore|delete) */
    public static PunchAction fromPath(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
