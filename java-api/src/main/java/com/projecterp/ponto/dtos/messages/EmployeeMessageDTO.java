package com.projecterp.ponto.dtos.messages;

import com.projecterp.ponto.enums.MessageMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * a message to an employee in the app (msg_pessoas_api), as the person registration shows it: period (dates, null =
 * open), active flag, who wrote it, when it was last read, how many times it was shown and how many seconds the window
 * stays open
 */
public record EmployeeMessageDTO(
        Integer id,
        String text,
        MessageMode mode,
        LocalDate start,
        LocalDate end,
        Boolean active,
        LocalDateTime createdAt,
        String createdBy,
        LocalDateTime readAt,
        Integer views,
        Integer durationSeconds) {}
