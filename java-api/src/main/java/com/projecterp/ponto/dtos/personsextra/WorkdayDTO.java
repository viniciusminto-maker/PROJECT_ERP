package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** the workday of a person: current schedule/roster, the timeline (newest first) and its alerts */
public record WorkdayDTO(
        String type,
        Integer scheduleId,
        Integer rosterId,
        String admissionDate,
        String openPeriodStart,
        WorkdayCurrentDTO current,
        List<WorkdayValidityDTO> history,
        List<String> alerts) {}
