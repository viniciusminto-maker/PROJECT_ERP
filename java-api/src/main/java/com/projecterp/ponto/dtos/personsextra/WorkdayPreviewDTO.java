package com.projecterp.ponto.dtos.personsextra;

/** a validity of the timeline as it will be (or was) saved; isNew = not stored before */
public record WorkdayPreviewDTO(String type, String description, String start, String end, boolean isNew) {}
