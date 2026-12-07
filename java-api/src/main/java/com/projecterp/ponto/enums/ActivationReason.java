package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/*
 * Why a cancelled tenant is activated again (Bases -> Activate). The API speaks the English value; the stored code
 * (bases_ativacoes_api.ds_motivo) stays the legacy one until the English renames are turned on (docs/contrato/banco.md).
 */
public enum ActivationReason {
    REVERSAL("reversal", "reversao", "reversão do cancelamento"),
    PAYMENT("payment", "pagamento", "pagamento/liberação de dívida"),
    OTHER("other", "outro", "outro motivo documentado");

    private final String value;
    private final String storedCode;
    private final String text;

    ActivationReason(String value, String storedCode, String text) {
        this.value = value;
        this.storedCode = storedCode;
        this.text = text;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public String storedCode() {
        return storedCode;
    }

    /** the text shown to people (PT-BR) */
    public String text() {
        return text;
    }

    /** from the API value; null when unknown (the service answers the message of the screen) */
    @JsonCreator
    public static ActivationReason of(String value) {
        return Arrays.stream(values())
                .filter(r -> r.value.equals(value))
                .findFirst()
                .orElse(null);
    }

    /** from the stored code (an unknown code = null) */
    public static ActivationReason fromStored(String code) {
        return Arrays.stream(values())
                .filter(r -> r.storedCode.equals(code))
                .findFirst()
                .orElse(null);
    }
}
