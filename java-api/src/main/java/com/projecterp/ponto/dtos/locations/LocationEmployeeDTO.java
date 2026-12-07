package com.projecterp.ponto.dtos.locations;

import java.time.LocalDateTime;

/**
 * an employee with punches in the period: punches, punches with GPS position, punches outside every active fence, the
 * last punch and whether there is an active fence
 */
public record LocationEmployeeDTO(
        Integer personId,
        String name,
        Long badge,
        String payrollCode,
        String company,
        String department,
        Integer punches,
        Integer withLocation,
        Integer outside,
        LocalDateTime lastPunch,
        Boolean hasFence) {}
