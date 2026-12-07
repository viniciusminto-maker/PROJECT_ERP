package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * create/update of a calculation parameter: the same fields of ParameterDTO (GET) without the id, which comes from the
 * route (an id sent in the body is ignored, as before). events: one entry per event field (keys in
 * enums/ParameterEvent), only eventId is read. An overtime table with code or id is saved too, otherwise
 * calculations.dayOvertimeTableId/nightOvertimeTableId are used.
 */
public record ParameterSaveDTO(
        Integer code,
        @Size(max = 500, message = "Descrição do parâmetro grande demais.") String description,
        @Valid Map<String, EventRefDTO> events,
        @Valid ParameterCalculationsDTO calculations,
        @Valid ParameterMonthlyDTO monthly,
        @Valid ParameterHourBankDTO hourBank,
        @Valid OvertimeTableDTO dayOvertimeTable,
        @Valid OvertimeTableDTO nightOvertimeTable) {}
