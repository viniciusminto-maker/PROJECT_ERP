package com.projecterp.ponto.dtos.classhours;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** create/update of a class hour; the rules (ranges, HH:MM, events that exist) are checked in the service (422) */
public record ClassHourSaveDTO(
        Integer code,
        @Size(max = 200, message = "Descrição grande demais.") String description,
        @Size(max = 10, message = "Horário inválido.") String start,
        @Size(max = 10, message = "Horário inválido.") String end,
        Integer minutes,
        Integer lateTolerance,
        Integer earlyLeaveTolerance,
        Integer minimumPresence,
        Boolean deductsLateness,
        Boolean singleLateness,
        Boolean bonus,
        BigDecimal bonusFactor,
        Integer givenEventId,
        Integer notGivenEventId,
        Integer absenceEventId,
        Integer bonusEventId) {}
