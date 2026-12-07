package com.projecterp.ponto.dtos.documents;

import java.util.List;

/** the employee's documents (up to 200) and how many are pending */
public record AppDocumentsDTO(List<AppDocumentItemDTO> items, int pendingCount) {}
