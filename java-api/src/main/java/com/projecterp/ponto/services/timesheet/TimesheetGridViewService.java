package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * The grid of the Timesheet screen: imports the new punches first (own transaction; a failure is only logged, the grid
 * still answers, as before) and then builds the grid (GridService). Company scope of the employee checked here.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TimesheetGridViewService {
    private final CompanyScopeService scope;
    private final TimesheetImportService importer;
    private final GridService grid;

    public GridDTO grid(
            Integer employeeId, LocalDate start, LocalDate end, boolean showDisregarded, CredentialsDTO who) {
        if (employeeId == null || employeeId == 0) throw new BusinessException(TimesheetService.CHOOSE_EMPLOYEE);
        scope.checkPerson(who, employeeId);
        if (start != null && end != null) importQuietly(employeeId, start, end);
        return grid.build(employeeId, start, end, showDisregarded);
    }

    private void importQuietly(int employeeId, LocalDate start, LocalDate end) {
        try {
            importer.importBeforeGrid(employeeId, start, end);
        } catch (RuntimeException e) {
            log.warn("[timesheet-import] " + ExUtils.formatEx(e));
        }
    }
}
