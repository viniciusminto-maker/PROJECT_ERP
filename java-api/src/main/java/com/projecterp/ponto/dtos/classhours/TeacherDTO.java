package com.projecterp.ponto.dtos.classhours;

import java.util.List;

/** who gives a class hour from today on: ISO week days (1 = Monday), first and last date, number of classes */
public record TeacherDTO(
        Integer personId,
        String name,
        Long badge,
        List<Integer> weekDays,
        String from,
        String until,
        Integer classCount) {}
