package com.projecterp.ponto.dtos.maintenance;

import java.time.LocalDateTime;

/** a maintenance of the history: the option, persons, when/who, the new value as text and whether it can be undone */
public record MaintenanceHistoryDTO(
        Integer sequence,
        String option,
        int personCount,
        LocalDateTime when,
        String who,
        String to,
        boolean reverted,
        LocalDateTime revertedAt,
        boolean canUndo) {}
