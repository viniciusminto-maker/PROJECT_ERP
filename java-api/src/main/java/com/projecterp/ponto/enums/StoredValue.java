package com.projecterp.ponto.enums;

/**
 * A value with two spellings: the one stored in the database (still the legacy one until the database rename is
 * turned on, docs/contrato/banco.md) and the one of the API contract. The enums implement it and share the lookups.
 */
public interface StoredValue {
    /** the value in the database */
    String stored();

    /** the value in the API contract */
    String api();

    /** the constant of a stored value; null when unknown (or null) */
    static <E extends Enum<E> & StoredValue> E ofStored(Class<E> type, String stored) {
        if (stored == null) return null;
        for (E e : type.getEnumConstants()) if (e.stored().equals(stored)) return e;
        return null;
    }

    /** the constant of an API value; null when unknown (or null) */
    static <E extends Enum<E> & StoredValue> E ofApi(Class<E> type, String api) {
        if (api == null) return null;
        for (E e : type.getEnumConstants()) if (e.api().equals(api)) return e;
        return null;
    }
}
