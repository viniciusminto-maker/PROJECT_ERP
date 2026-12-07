package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** a roster with its options and its day sequence; start = first day of the cycle "yyyy-mm-dd" */
public record RosterDTO(
        Integer id,
        Integer code,
        String description,
        String start,
        Integer baseHours,
        boolean dsr,
        boolean restDayOff,
        boolean nightShiftBonus,
        boolean holidayAsNormalDay,
        boolean sundayAsNormalDay,
        boolean absenceOnHoliday,
        boolean vacationAsNormalDay,
        boolean compensatedBridge,
        List<RosterDayDTO> days) {}
