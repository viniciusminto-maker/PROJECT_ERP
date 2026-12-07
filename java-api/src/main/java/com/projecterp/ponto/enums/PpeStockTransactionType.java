package com.projecterp.ponto.enums;

/* Type of a stock transaction (epi_transacao_api.tipo): English in the API, the legacy value in the database. */
public enum PpeStockTransactionType {
    DELIVERY("ENTREGA"),
    RETURN("DEVOLUCAO"),
    DISPOSAL("DESCARTE"),
    /** arrival of a transfer at the destination warehouse */
    TRANSFER_IN("TRANSFERENCIA_ENTRADA"),
    /** a transfer leaving the origin warehouse */
    TRANSFER_OUT("TRANSFERENCIA_SAIDA"),
    /** stock entry (purchase) */
    STOCK_IN("ENTRADA"),
    /** adjustment to the counted quantity (stock entry screen) */
    ADJUSTMENT("AJUSTE"),
    /** difference found by an inventory */
    INVENTORY("INVENTARIO");

    private final String dbValue;

    PpeStockTransactionType(String dbValue) {
        this.dbValue = dbValue;
    }

    public String dbValue() {
        return dbValue;
    }

    /** the English name of a stored value (the stored value itself when unknown) */
    public static String nameOf(String value) {
        for (PpeStockTransactionType t : values()) if (t.dbValue.equals(value)) return t.name();
        return value;
    }
}
