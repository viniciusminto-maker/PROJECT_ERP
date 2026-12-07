package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/*
 * State of a tenant cancellation (bases_cancelamento_api.ds_situacao). The stored codes are also read and written by the
 * server's retention script, so they stay the legacy ones; the API speaks the English value.
 */
public enum CancellationStatus {
    /** scheduled for a future date */
    PENDING("pending", "pendente"),
    /** the tenant is off the air */
    OFFLINE("offline", "offline"),
    /** archived and closed by hand on the server (the database may be gone) */
    CLOSED("closed", "encerrado"),
    /** restored by hand on the server after being closed; the retention script turns it into UNDONE at night */
    RESTORED("restored", "restaurado"),
    /** a failure recorded by hand on the server (the result says what happened) */
    ERROR("error", "erro"),
    /** undone (the tenant is on the air) */
    UNDONE("undone", "desfeito"),
    /** activated again (the tenant is on the air) */
    ACTIVATED("activated", "ativado");

    /** the states in which the tenant is on the air (it may be cancelled again) */
    public static final Set<CancellationStatus> ON_AIR = EnumSet.of(UNDONE, ACTIVATED);

    private final String value;
    private final String storedCode;

    CancellationStatus(String value, String storedCode) {
        this.value = value;
        this.storedCode = storedCode;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public String storedCode() {
        return storedCode;
    }

    /** from the stored code; an unknown code is kept out of the on-air set (null) */
    public static CancellationStatus fromStored(String code) {
        return Arrays.stream(values())
                .filter(s -> s.storedCode.equals(code))
                .findFirst()
                .orElse(null);
    }
}
