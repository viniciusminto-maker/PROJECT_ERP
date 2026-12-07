package com.projecterp.ponto.dtos.timesheet;

import java.util.List;
import java.util.Map;

/*
 * The lists of the timesheet screen. Old fields: horarios -> schedules, parametros -> parameters, eventos -> events,
 * justificativas -> justifications (allowance, hs_tb_01180), motivos -> punchReasons (hs_tb_01210), atividades ->
 * activities, motor -> engine.
 */
public record TimesheetOptionsDTO(
        List<OptionDTO> schedules,
        List<OptionDTO> parameters,
        List<OptionDTO> events,
        List<OptionDTO> justifications,
        List<OptionDTO> punchReasons,
        Map<String, String> activities,
        Engine engine) {

    /** which database routines exist. Old fields: calculo -> calculation, abono -> allowance, lancamento -> posting */
    public record Engine(boolean calculation, boolean allowance, boolean posting) {}
}
