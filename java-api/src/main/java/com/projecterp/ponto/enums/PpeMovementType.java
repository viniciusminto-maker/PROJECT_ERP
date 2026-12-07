package com.projecterp.ponto.enums;

/*
 * Type of a PPE movement (epi_mov_api.tipo). The API contract uses the English names; the stored value stays the legacy
 * one until the English renames are switched on (db/rename, docs/contrato/banco.md), then only dbValue changes.
 */
public enum PpeMovementType {
    /** delivery to an employee (also the app request, which starts pending) */
    DELIVERY("ENTREGA", "ENT"),
    /** return from an employee */
    RETURN("DEVOLUCAO", "DEV"),
    /** transfer between warehouses (in transit until the arrival is confirmed) */
    TRANSFER("TRANSPORTE", "TRA"),
    /** disposal from the warehouse stock */
    DISPOSAL("DESCARTE", "DES");

    private final String dbValue;
    private final String codePrefix;

    PpeMovementType(String dbValue, String codePrefix) {
        this.dbValue = dbValue;
        this.codePrefix = codePrefix;
    }

    public String dbValue() {
        return dbValue;
    }

    /** prefix of the movement code (ENT-000123) */
    public String codePrefix() {
        return codePrefix;
    }

    /** the type of a stored value; null when unknown */
    public static PpeMovementType fromDb(String value) {
        for (PpeMovementType t : values()) if (t.dbValue.equals(value)) return t;
        return null;
    }

    /** the English name of a stored value (the stored value itself when unknown) */
    public static String nameOf(String value) {
        PpeMovementType t = fromDb(value);
        return t == null ? value : t.name();
    }
}
