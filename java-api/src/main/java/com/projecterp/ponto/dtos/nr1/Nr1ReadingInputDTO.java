package com.projecterp.ponto.dtos.nr1;

import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/**
 * one NR-1 reading sent by the app: identification (serial or localId, the employee, the punch time and source) and
 * the facial measures relative to the eye width (ruler 2)
 *
 * @param punchedAt ISO date-time of the punch (empty or invalid = now)
 * @param eyeAvgRel alternative name of eyeRel sent by older apps
 * @param frame the app's summary of the reading (an object {titulo, detalhe}), stored as sent
 */
public record Nr1ReadingInputDTO(
        @Size(max = 200, message = "Série grande demais.") String serial,
        @Size(max = 200, message = "Série grande demais.") String localId,
        Integer employeeId,
        @Size(max = 40, message = "Data da batida inválida.") String punchedAt,
        @Size(max = 80, message = "Fonte grande demais.") String source,
        Double ruler,
        Double mouthCurveRel,
        Double eyeRel,
        Double eyeAvgRel,
        Double browRel,
        Double browEyeRel,
        Double mouthOpenRel,
        Double smile,
        Double wrinkleRel,
        Double quality,
        Double confidence,
        @Size(max = 40, message = "Data da leitura inválida.") String takenAt,
        Double stability,
        Double samples,
        Double smileSamples,
        JsonNode frame) {}
