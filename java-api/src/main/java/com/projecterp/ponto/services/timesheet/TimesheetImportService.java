package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Before the timesheet grid is shown: imports the new raw punches (calculo_010) and, when some arrived, opens and
 * calculates the period up to today (the current day already shows hours and events). Its own transaction: a failure
 * here never blocks the grid (the caller logs it), as before.
 */
@Service
@RequiredArgsConstructor
public class TimesheetImportService {
    private final TimesheetDAO timesheet;
    private final CalculationRoutinesDAO engine;
    private final TimesheetService timesheetService;

    @Transactional
    public void importBeforeGrid(int employee, LocalDate start, LocalDate end) {
        if (!engine.routineExists(CalculationRoutinesDAO.IMPORT_RAW)) return;
        int before = timesheet.punchCountAround(employee, start, end);
        engine.importRaw(employee, start.atStartOfDay(), end.atStartOfDay());
        LocalDate today = DateUtils.todayDate();
        LocalDate untilToday = end.isAfter(today) ? today : end;
        if (timesheet.punchCountAround(employee, start, end) > before
                && engine.routineExists(CalculationRoutinesDAO.ALIGN)
                && !start.isAfter(untilToday)) timesheetService.recalculate(employee, start, untilToday);
    }
}
