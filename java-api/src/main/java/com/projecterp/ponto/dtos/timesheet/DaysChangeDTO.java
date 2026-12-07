package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Batch change of activity, schedule (code) or parameter (id) on the dates. Old fields: pk -> employeeId, datas -> dates,
 * valor -> value.
 */
public record DaysChangeDTO(
        Integer employeeId, @Size(max = 400, message = "Dias demais.") List<LocalDate> dates, Integer value) {}
