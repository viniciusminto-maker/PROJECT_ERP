package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** a validity saved: the adjustments made, the timeline saved and the message to show */
public record WorkdaySaveResultDTO(List<String> alerts, List<WorkdayPreviewDTO> history, String message) {}
