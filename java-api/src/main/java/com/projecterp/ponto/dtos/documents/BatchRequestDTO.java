package com.projecterp.ponto.dtos.documents;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * ZIP of signed copies: the chosen signatureIds or, without them, everything the filter finds (at most 1500);
 * includePending also puts the originals of the pending copies.
 */
public record BatchRequestDTO(
        @Size(max = 100_000, message = "Documentos demais.") List<Integer> signatureIds,
        @Valid DocumentSearchFilterDTO filter,
        Boolean includePending) {

    public boolean withPending() {
        return Boolean.TRUE.equals(includePending);
    }
}
