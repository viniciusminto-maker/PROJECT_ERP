package com.projecterp.ponto.dtos.registrations;

import java.util.Map;

/**
 * a calculation parameter (hs_tb_01120 + hour bank rules hs_tb_01121) as the screen shows it (the body of
 * create/update is ParameterSaveDTO). events: one entry per event field (keys in enums/ParameterEvent: normalHours,
 * absences, lateness...). The overtime tables come whole.
 */
public record ParameterDTO(
        Integer id,
        Integer code,
        String description,
        Map<String, EventRefDTO> events,
        ParameterCalculationsDTO calculations,
        ParameterMonthlyDTO monthly,
        ParameterHourBankDTO hourBank,
        OvertimeTableDTO dayOvertimeTable,
        OvertimeTableDTO nightOvertimeTable) {}
