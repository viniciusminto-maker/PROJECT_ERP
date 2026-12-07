package com.projecterp.ponto.enums;

/* Status of a PPE movement (epi_mov_api.status): English in the API, the legacy value in the database (banco.md). */
public enum PpeMovementStatus {
    PENDING("PENDENTE"),
    /** transfer picked up, waiting for the arrival at the destination warehouse */
    IN_TRANSIT("EM_TRANSITO"),
    COMPLETED("CONCLUIDO"),
    CANCELLED("CANCELADO");

    private final String dbValue;

    PpeMovementStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    public String dbValue() {
        return dbValue;
    }

    public static PpeMovementStatus fromDb(String value) {
        for (PpeMovementStatus s : values()) if (s.dbValue.equals(value)) return s;
        return null;
    }

    /** the English name of a stored value (the stored value itself when unknown) */
    public static String nameOf(String value) {
        PpeMovementStatus s = fromDb(value);
        return s == null ? value : s.name();
    }
}
