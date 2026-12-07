package com.projecterp.ponto.dtos.documents;

import java.util.List;

/** up to 3000 copies; more = there were more (filter more) */
public record DocumentSearchResultDTO(List<SignatureSearchItemDTO> items, boolean more) {}
