package com.projecterp.ponto.dtos.documents;

import java.util.List;

/** a document and the copies of the employees the caller reaches (pending first, then by name) */
public record DocumentDetailDTO(DocumentDTO document, List<DocumentSignatureDTO> signatures) {}
