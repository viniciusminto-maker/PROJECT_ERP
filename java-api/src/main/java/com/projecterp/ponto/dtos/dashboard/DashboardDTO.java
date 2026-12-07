package com.projecterp.ponto.dtos.dashboard;

import java.time.LocalDate;
import java.util.List;

/** the dashboard data of a period (read only): events, totals per employee/event and the daily series */
public record DashboardDTO(
        LocalDate startDate,
        LocalDate endDate,
        List<DashboardEventDTO> events,
        List<DashboardTotalDTO> totals,
        List<DashboardDayDTO> days) {}
