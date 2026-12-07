package com.projecterp.ponto.dtos.classhours;

import java.math.BigDecimal;

/**
 * a class hour (hs_tb_02020): the class period in the day, how many minutes it is worth, tolerances, minimum presence,
 * lateness rules, bonus and the events of a class given, not given, missed and of the bonus
 */
public record ClassHourDTO(
        Integer id,
        Integer code,
        String description,
        String start,
        String end,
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
        Integer bonusEventId,
        Integer teacherCount) {}
