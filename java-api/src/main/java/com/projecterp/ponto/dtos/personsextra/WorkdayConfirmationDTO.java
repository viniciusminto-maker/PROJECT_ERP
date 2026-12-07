package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** details of a 409 CONFIRMATION_REQUIRED: the adjustments and the timeline as it would be saved */
public record WorkdayConfirmationDTO(List<String> alerts, List<WorkdayPreviewDTO> preview) {}
