package com.projecterp.ponto.enums;

/* Kind of a PPE reason (epi_motivo_api.tipo, an int code as in PontoFace): stored and returned as the code. */
public enum PpeReasonType {
    DELIVERY(0),
    RETURN(1),
    LOSS(2),
    /** disposal from the warehouse stock */
    DISPOSAL(3);

    private final int code;

    PpeReasonType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}
