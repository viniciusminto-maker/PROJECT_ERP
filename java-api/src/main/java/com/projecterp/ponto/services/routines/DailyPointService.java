package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.routines.RoutinesDAO;
import com.projecterp.ponto.dtos.routines.DailyPointDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.GridService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Routines -> daily point: the day of every employee of a company (active, or dismissed on/after the day, admitted until
 * the day). For a day that already passed, the raw punches of each employee are imported first and the day is opened
 * again when new punches came (each employee in a transaction of his own; a failure there is ignored and the grid shows
 * what is stored). An employee whose grid fails comes with the error.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DailyPointService {
    private final RoutinesDAO routines;
    private final RoutineStepsService steps;
    private final GridService grid;
    private final CompanyScopeService scope;

    public DailyPointDTO daily(LocalDate day, Integer companyId, CredentialsDTO who) {
        if (day == null) throw new BusinessException("Escolha o dia.");
        if (companyId == null) throw new BusinessException("Escolha a empresa.");
        scope.checkCompany(who, companyId);
        boolean passed = !day.isAfter(DateUtils.todayDate());
        List<DailyPointDTO.Item> items = new ArrayList<>();
        for (RoutinesDAO.DailyEmployeeRow p : routines.dailyEmployees(companyId, day, who.companyIds())) {
            if (passed) openDay(p.id(), day);
            items.add(item(p, day));
        }
        return new DailyPointDTO(day, !passed, items);
    }

    private void openDay(int employeeId, LocalDate day) {
        try {
            steps.openDay(employeeId, day);
        } catch (RuntimeException e) {
            log.warn("[daily] employee {} {}: {}", employeeId, day, ExUtils.formatEx(e));
        }
    }

    private DailyPointDTO.Item item(RoutinesDAO.DailyEmployeeRow p, LocalDate day) {
        try {
            GridDTO g = grid.build(p.id(), day, day, true);
            return new DailyPointDTO.Item(
                    p.id(),
                    p.name(),
                    p.badge(),
                    p.department(),
                    g.alreadyClosed(),
                    g.days().getFirst(),
                    null);
        } catch (RuntimeException e) {
            return new DailyPointDTO.Item(
                    p.id(),
                    p.name(),
                    p.badge(),
                    p.department(),
                    null,
                    null,
                    ClientErrors.message("daily point " + p.id(), e));
        }
    }
}
