package com.projecterp.ponto.dtos.events;

import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.enums.SuggestionKind;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * create/update of an event; the rules (code, factor 0 to 99, nature, mirror text) are checked in the service.
 * suggestionKind / inconsistencyKind not sent (null): on create they come from the description, on update the stored
 * ones stay (a renamed event keeps its categories).
 */
public record EventSaveDTO(
        Integer code,
        @Size(max = 300, message = "Descrição grande demais.") String description,
        BigDecimal factor,
        @Size(max = 2, message = "Natureza inválida.") String category,
        Boolean hourlyDsr,
        Boolean monthlyDsr,
        Boolean internDsr,
        Boolean teacherDsr,
        Boolean mirror,
        @Size(max = 200, message = "Texto do espelho grande demais.") String mirrorText,
        Boolean web,
        Boolean monetary,
        Boolean medicalCertificate,
        Integer summaryId,
        SuggestionKind suggestionKind,
        InconsistencyKind inconsistencyKind) {}
