package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** an inventory: the counted quantity of each item (the stock goes to it, with a term) */
public record InventoryCountDTO(
        @Size(max = 200, message = "Almoxarifado inválido.") String warehouse,
        @Valid @Size(max = 5000, message = "Itens demais.") List<InventoryCountItemDTO> items,
        @Size(max = 2000, message = "Observação grande demais.") String notes,
        @Size(max = 200, message = "Identificador inválido.") String offlineId,
        @Size(max = 60, message = "Data e hora inválidas.") String happenedAt) {

    public List<InventoryCountItemDTO> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }
}
