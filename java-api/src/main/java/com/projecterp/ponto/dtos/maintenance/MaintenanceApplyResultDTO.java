package com.projecterp.ponto.dtos.maintenance;

import java.util.List;

/** a maintenance applied: its sequence, how many changed, who was left out (and why), warnings and the message */
public record MaintenanceApplyResultDTO(
        int sequence, int changedCount, List<IgnoredPersonDTO> ignored, List<String> warnings, String message) {}
