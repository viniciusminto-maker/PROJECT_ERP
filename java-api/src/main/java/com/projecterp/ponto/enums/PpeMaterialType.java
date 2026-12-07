package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Type of a PPE material (epi_material_api.tipo). Unlike the other PPE values, the contract kept the stored codes
 * (docs/contrato/ppe.md: "tipo do material ... igual"): the panel and the app send and show EPI, UNIFORME, FERRAMENTA and
 * MATERIAL, so the API value is the stored one. The English constant names are accepted too on the way in.
 */
public enum PpeMaterialType implements StoredValue {
    PPE("EPI"),
    UNIFORM("UNIFORME"),
    TOOL("FERRAMENTA"),
    MATERIAL("MATERIAL");

    /** the type of a material saved without one (or with an unknown one) */
    public static final PpeMaterialType DEFAULT = PPE;

    private final String code;

    PpeMaterialType(String code) {
        this.code = code;
    }

    @Override
    public String stored() {
        return code;
    }

    /** the value in the JSON: the stored code (EPI, UNIFORME...) */
    @JsonValue
    @Override
    public String api() {
        return code;
    }

    /**
     * the value sent: the code (EPI, UNIFORME, FERRAMENTA, MATERIAL) or the English name (PPE, UNIFORM, TOOL), exactly
     * as written; null = null (the default is the service's). Anything else is EPI, as the legacy screen always saved it
     * (never refused: an old client keeps working).
     */
    @JsonCreator
    public static PpeMaterialType fromApi(String value) {
        if (value == null) return null;
        for (PpeMaterialType t : values()) if (t.code.equals(value) || t.name().equals(value)) return t;
        return DEFAULT;
    }

    /** the type of a stored value; unknown or null = EPI (every write goes through fromApi, so it does not happen) */
    public static PpeMaterialType fromStored(String stored) {
        PpeMaterialType t = StoredValue.ofStored(PpeMaterialType.class, stored);
        return t == null ? DEFAULT : t;
    }

    /** the stored value of a type sent; null = EPI */
    public static String storedOf(PpeMaterialType type) {
        return (type == null ? DEFAULT : type).code;
    }
}
