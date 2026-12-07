package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** stock entry (purchase) or, with adjustment=true, the counted quantity of each item (the stock goes to it) */
public record StockEntryDTO(
        @Size(max = 200, message = "Almoxarifado inválido.") String warehouse,
        Boolean adjustment,
        @Valid @Size(max = 5000, message = "Itens demais.") List<StockEntryItemDTO> items,
        @Size(max = 2000, message = "Observação grande demais.") String notes) {

    public List<StockEntryItemDTO> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }
}
