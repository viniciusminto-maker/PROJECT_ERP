package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * create/update of a material; texts are trimmed and cut as the screen did (code 40, description 200), the business
 * rules (code and description required, CA in the official registry) are the service's
 *
 * @param caManual the CA is outside the official registry on purpose
 * @param caValidUntil "yyyy-mm-dd", used only for a CA outside the registry
 */
public record MaterialSaveDTO(
        @Size(max = 200, message = "Código grande demais.") String code,
        @Size(max = 1000, message = "Descrição grande demais.") String description,
        PpeMaterialType type,
        @Size(max = 40, message = "CA inválido.") String caNumber,
        Boolean caManual,
        @Size(max = 30, message = "Validade do CA inválida.") String caValidUntil,
        @Size(max = 1000, message = "Fabricante grande demais.") String caManufacturer,
        Integer replacementDays,
        BigDecimal unitPrice,
        Integer minimumStock,
        Integer maxRequest,
        Boolean controlsStock,
        Boolean active) {}
