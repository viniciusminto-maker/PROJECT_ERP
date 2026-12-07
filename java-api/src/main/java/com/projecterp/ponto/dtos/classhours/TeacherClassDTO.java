package com.projecterp.ponto.dtos.classhours;

/** a class of a teacher (hs_tb_01177): day, sequence in the day and the class hour */
public record TeacherClassDTO(
        Integer id,
        String date,
        Integer sequence,
        Integer classHourId,
        Integer code,
        String description,
        String start,
        String end) {}
