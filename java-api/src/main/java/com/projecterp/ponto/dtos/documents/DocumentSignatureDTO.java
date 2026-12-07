package com.projecterp.ponto.dtos.documents;

import java.time.LocalDateTime;

/** one employee's copy of a document: status signed|pending, when it was seen and signed, the face similarity (%) */
public record DocumentSignatureDTO(
        int signatureId,
        int personId,
        String name,
        Long badge,
        String status,
        LocalDateTime seenAt,
        LocalDateTime signedAt,
        Float similarity,
        String device,
        String geo,
        boolean hasPhoto) {}
