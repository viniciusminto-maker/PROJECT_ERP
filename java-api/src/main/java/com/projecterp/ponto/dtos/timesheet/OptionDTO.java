package com.projecterp.ponto.dtos.timesheet;

/** An option of the timesheet lists. Old fields: id, codigo -> code, descricao -> description (schedules have no id). */
public record OptionDTO(Integer id, Integer code, String description) {}
