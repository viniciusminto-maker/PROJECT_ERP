package com.projecterp.ponto.dtos.clocking;

import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;

/** GET /api/app/receipt (old ok, dados, nome, pdfBase64): the receipt items and the signed PDF. */
public record ReceiptDTO(ReceiptDataDTO data, String fileName, String pdfBase64) {}
