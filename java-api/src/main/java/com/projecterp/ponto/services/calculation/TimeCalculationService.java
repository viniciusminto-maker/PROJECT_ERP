package com.projecterp.ponto.services.calculation;

import com.projecterp.ponto.dao.calculation.TimeCalculationDAO;
import com.projecterp.ponto.dao.calculation.TimeCalculationDAO.ClosedPeriodRow;
import com.projecterp.ponto.dtos.calculation.TimeCalculationDTO;
import com.projecterp.ponto.dtos.calculation.TimeCardPdfDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.pointmirror.PointMirrorPdfService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.GridService;
import com.projecterp.ponto.utils.DateUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/*
 * The app's time calculation: the periods the app navigates (the open one + the closed ones of the history), the grid of
 * the chosen one with the situations and the hour bank, and the time card PDF of the same period. The employee has to be
 * in the caller's companies and, for a device, covered by the X-Colaborador credential.
 */
@Service
@Slf4j
public class TimeCalculationService {
    static final String OPEN = "open";
    static final String HISTORY = "history";

    private final GridService grid;
    private final TimeCalculationDAO calculation;
    private final CompanyScopeService scope;
    private final PointMirrorPdfService pdf;

    /** the hour bank function writes work tables: it runs in a transaction of its own that is always rolled back */
    private final TransactionTemplate rolledBack;

    public TimeCalculationService(
            GridService grid,
            TimeCalculationDAO calculation,
            CompanyScopeService scope,
            PointMirrorPdfService pdf,
            PlatformTransactionManager transactionManager) {
        this.grid = grid;
        this.calculation = calculation;
        this.scope = scope;
        this.pdf = pdf;
        this.rolledBack = new TransactionTemplate(transactionManager);
        this.rolledBack.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** the calculation of the period at "index" (0 = the open period; out of range = the nearest one) */
    @Transactional(readOnly = true)
    public TimeCalculationDTO appCalculation(int employeeId, int index, CredentialsDTO who) {
        requireAccess(employeeId, who);
        GridDTO current = grid.build(employeeId, null, null, false);
        List<TimeCalculationDTO.AppPeriod> periods = periods(employeeId, current);
        int i = Math.max(0, Math.min(periods.size() - 1, index));
        TimeCalculationDTO.AppPeriod p = periods.get(i);
        GridDTO g = i == 0 ? current : grid.build(employeeId, p.start(), p.end(), false);
        return new TimeCalculationDTO(
                g,
                calculation.situations(
                        employeeId, g.period().start(), g.period().end()),
                hourBank(employeeId, p.start(), p.end()),
                p.source(),
                i,
                periods,
                periods.size() - 1);
    }

    /** the open period and then the closed ones that end before it, newest first */
    private List<TimeCalculationDTO.AppPeriod> periods(int employeeId, GridDTO current) {
        LocalDate currentStart = current.period().start();
        List<TimeCalculationDTO.AppPeriod> periods = new ArrayList<>();
        periods.add(
                new TimeCalculationDTO.AppPeriod(currentStart, current.period().end(), OPEN));
        for (ClosedPeriodRow h : latestPerStart(calculation.closedPeriods(employeeId, currentStart)))
            if (h.end().isBefore(currentStart)) // does not overlap the open period
            periods.add(new TimeCalculationDTO.AppPeriod(h.start(), h.end(), HISTORY));
        return periods;
    }

    /** per start date, the summary saved last (old DISTINCT ON), newest start first */
    static List<ClosedPeriodRow> latestPerStart(List<ClosedPeriodRow> rows) {
        Comparator<LocalDateTime> nullsFirst = Comparator.nullsFirst(Comparator.naturalOrder());
        Map<LocalDate, ClosedPeriodRow> best = new HashMap<>();
        for (ClosedPeriodRow r : rows)
            best.merge(r.start(), r, (a, b) -> nullsFirst.compare(b.savedAt(), a.savedAt()) > 0 ? b : a);
        return best.values().stream()
                .sorted(Comparator.comparing(ClosedPeriodRow::start).reversed())
                .toList();
    }

    /** hour bank of the period counted from the admission (when it falls inside the period); null when unavailable */
    TimeCalculationDTO.HourBank hourBank(int employeeId, LocalDate start, LocalDate end) {
        try {
            return rolledBack.execute(status -> {
                status.setRollbackOnly();
                LocalDate admission = calculation.admission(employeeId);
                LocalDate from =
                        admission != null && admission.isAfter(start) && !admission.isAfter(end) ? admission : start;
                return calculation.hourBank(from, end, employeeId);
            });
        } catch (RuntimeException e) {
            log.debug("[time-calculation] hour bank of {} unavailable: {}", employeeId, e.getMessage());
            return null;
        }
    }

    /** the time card PDF of the same period the screen shows, in base64 */
    @Transactional(readOnly = true)
    public TimeCardPdfDTO timeCardPdf(int employeeId, int index, CredentialsDTO who) {
        TimeCalculationDTO calc = appCalculation(employeeId, index, who);
        TimeCalculationDAO.CompanyRow company = calculation.company(employeeId);
        String name = company == null ? null : company.name();
        String cnpj = company == null ? "" : formatCnpj(company.cnpj());
        byte[] file;
        try {
            file = pdf.generate(calc, name, cnpj);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new TimeCardPdfDTO(fileName(calc.grid()), Base64.getEncoder().encodeToString(file));
    }

    /** letters and digits of the CNPJ, upper case, formatted when it has the 14 digits */
    static String formatCnpj(String raw) {
        String clean = (raw == null ? "" : raw).replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        return clean.replaceFirst("^(\\d{2})(\\d{3})(\\d{3})(\\d{4})(\\d{2})$", "$1.$2.$3/$4-$5");
    }

    /** "Espelho_<first name>_<start>_a_<end>.pdf" */
    static String fileName(GridDTO g) {
        String name = g.employee() == null
                        || g.employee().name() == null
                        || g.employee().name().isEmpty()
                ? "ponto"
                : g.employee().name();
        return "Espelho_" + name.split(" ", -1)[0] + "_"
                + DateUtils.iso(g.period().start()) + "_a_"
                + DateUtils.iso(g.period().end()) + ".pdf";
    }

    private void requireAccess(int employeeId, CredentialsDTO who) {
        scope.checkEmployeeCredential(who, employeeId);
        scope.checkPerson(who, employeeId);
    }
}
