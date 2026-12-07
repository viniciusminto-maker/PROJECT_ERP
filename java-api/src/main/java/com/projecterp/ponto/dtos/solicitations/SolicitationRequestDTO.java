package com.projecterp.ponto.dtos.solicitations;

import jakarta.validation.constraints.Size;
import java.util.List;

/*
 * A request of the employee in the app. Old fields: pk -> employeeId, tipo -> type (MISSING_PUNCH, ALLOWANCE,
 * MEDICAL_CERTIFICATE), dia -> day, ate -> until ("yyyy-mm-dd"), horas -> hours, motivo -> reason, foto -> photo (data
 * URL or base64, JPEG/PNG up to 4 MB), evento -> eventId.
 */
public record SolicitationRequestDTO(
        Integer employeeId,
        @Size(max = 40, message = "Tipo inválido.") String type,
        @Size(max = 40, message = "Data inválida.") String day,
        @Size(max = 40, message = "Data inválida.") String until,
        @Size(max = 10, message = "No máximo 4 horas por pedido.") List<String> hours,
        @Size(max = 5000, message = "Motivo grande demais.") String reason,
        @Size(max = 6_000_000, message = "Foto grande demais (máx. 4 MB).") String photo,
        Integer eventId) {}
