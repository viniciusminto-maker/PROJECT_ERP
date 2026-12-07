package com.projecterp.ponto.dtos.solicitations;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/*
 * A solicitation of the app. Old fields: id, pk -> employeeId, tipo -> type (MISSING_PUNCH, ALLOWANCE,
 * MEDICAL_CERTIFICATE), dia -> day, ate -> until, horas -> hours, motivo -> reason, tem_foto -> hasPhoto, status
 * (PENDING, APPLYING, APPROVED, REJECTED, CANCELLED), resposta -> answer, resultado -> result, criado -> createdAt,
 * decidido -> decidedAt, decidido_por -> decidedBy, evento_origem -> sourceEventId, evento_origem_desc ->
 * sourceEventDescription. Only in the HR list: nome -> name, cracha -> badge, folha -> payrollCode, empresa -> company.
 */
public record SolicitationDTO(
        Integer id,
        Integer employeeId,
        String type,
        LocalDate day,
        LocalDate until,
        List<String> hours,
        String reason,
        boolean hasPhoto,
        String status,
        String answer,
        String result,
        LocalDateTime createdAt,
        LocalDateTime decidedAt,
        String decidedBy,
        Integer sourceEventId,
        String sourceEventDescription,
        @JsonInclude(JsonInclude.Include.NON_NULL) String name,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long badge,
        @JsonInclude(JsonInclude.Include.NON_NULL) String payrollCode,
        @JsonInclude(JsonInclude.Include.NON_NULL) String company) {}
