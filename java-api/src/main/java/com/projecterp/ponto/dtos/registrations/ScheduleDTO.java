package com.projecterp.ponto.dtos.registrations;

import java.util.List;

/**
 * a schedule (hs_tb_01140) as the screen shows it (the body of create/update is ScheduleSaveDTO). type: workday |
 * compensatesLateness | british. Times are "HH:MM". days: the 7 days, Sunday first.
 */
public record ScheduleDTO(
        Integer id,
        Integer code,
        String description,
        String type,
        String weeklyHours,
        String breakATime,
        String breakBTime,
        Boolean singleFlexible,
        String art71Time,
        List<ScheduleDayDTO> days) {}
