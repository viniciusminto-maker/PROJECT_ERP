package com.projecterp.ponto.dtos.solicitations;

import jakarta.validation.constraints.Size;
import java.util.List;

/*
 * HR approving a request (applied by the timesheet with the approver's login).
 *   MISSING_PUNCH: justificationId (punch reason) and hours (optional: corrects the requested ones);
 *   ALLOWANCE / MEDICAL_CERTIFICATE: sourceEventId, targetEventId, justificationId, wholeDay, allowanceHours ("HH:MM").
 * Old fields: justificativa -> justificationId, horas -> hours (list) or allowanceHours (text), eventoOrigem ->
 * sourceEventId, eventoDestino -> targetEventId, integral -> wholeDay, resposta -> answer.
 */
public record SolicitationApproveDTO(
        Integer justificationId,
        @Size(max = 10, message = "No máximo 4 horas por pedido.") List<String> hours,
        Integer sourceEventId,
        Integer targetEventId,
        Boolean wholeDay,
        @Size(max = 10, message = "Horas inválidas.") String allowanceHours,
        @Size(max = 5000, message = "Resposta grande demais.") String answer) {}
