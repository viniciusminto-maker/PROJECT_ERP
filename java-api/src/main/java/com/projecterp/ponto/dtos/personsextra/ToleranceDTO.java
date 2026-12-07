package com.projecterp.ponto.dtos.personsextra;

/** a late or overtime tolerance: minutes (null = not used) and whether they are deducted, per field */
public record ToleranceDTO(
        Integer id,
        Integer code,
        String description,
        Integer entryMinutes,
        boolean entryDeduct,
        Integer breakMinutes,
        boolean breakDeduct,
        Integer exitMinutes,
        boolean exitDeduct,
        Integer dailyMinutes,
        boolean dailyDeduct) {}
