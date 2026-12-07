package com.projecterp.ponto.dtos.documents;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * A document opened in the app. Signed: the signed file (PDF in base64 or the HTML with the signature and the receipt)
 * and signedAt. Pending: the original with the place of the signature and the position.
 */
public record AppDocumentDTO(
        int signatureId,
        String title,
        String status,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime signedAt,
        String type,
        String pdfBase64,
        String html,
        @JsonInclude(JsonInclude.Include.NON_NULL) AppPositionDTO position) {}
