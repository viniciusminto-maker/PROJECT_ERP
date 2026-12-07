package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** a request made in the app by a materials manager; it stays pending until the warehouse delivers it */
public record AppRequestDTO(
        Integer personId,
        @Valid @Size(max = 200, message = "Itens demais.") List<AppRequestItemDTO> items,
        @Size(max = 2000, message = "Observação grande demais.") String notes) {

    public List<AppRequestItemDTO> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }
}
