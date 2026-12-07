package com.projecterp.ponto.services.dashboard;

import com.projecterp.ponto.dao.dashboard.DashboardDAO;
import com.projecterp.ponto.dtos.dashboard.DashboardDTO;
import com.projecterp.ponto.dtos.dashboard.DashboardDayDTO;
import com.projecterp.ponto.dtos.dashboard.DashboardEventDTO;
import com.projecterp.ponto.dtos.dashboard.DashboardTotalDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Management dashboard (read only) from the calculated events (hs_tb_01320): every event with its class (color of the
 * charts) and absence group, the totals per employee/event with the estimated value (the salary never reaches the
 * browser: only the value per event) and the daily series. Company scope: the caller's companies.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {
    /** at most about 13 months per query */
    static final int MAX_DAYS = 400;

    /** monthly hours of a salary when the person has no base of minutes per month */
    static final double DEFAULT_MONTHLY_HOURS = 220;

    static final int MINUTES_PER_HOUR = 60;

    private static final Pattern OVERTIME = Pattern.compile("HORA EXTRA");
    private static final Pattern NIGHT = Pattern.compile("NOTURN");
    private static final Pattern NEGATIVE = Pattern.compile("FALTA|ATRASO|SA[IÍ]DA|DEBITO|DÉBITO");
    private static final Pattern LEAVE = Pattern.compile("AFASTA|MATERNI|ATESTADO|DOEN|ACIDENTE|LICEN");
    private static final Pattern VACATION = Pattern.compile("F[EÉ]RIAS");
    private static final Pattern EARLY_LEAVE = Pattern.compile("SA[IÍ]DA");
    private static final Pattern CREDIT = Pattern.compile("CREDITO|CRÉDITO");

    private final DashboardDAO dao;

    @Transactional(readOnly = true)
    public DashboardDTO data(LocalDate start, LocalDate end, CredentialsDTO who) {
        validatePeriod(start, end);
        List<DashboardEventDTO> events = events();
        Map<Integer, Double> hourly = hourlyValues();
        Map<Integer, Double> factors = new HashMap<>();
        for (DashboardEventDTO e : events) factors.put(e.id(), e.factor() > 0 ? e.factor() : 1.0);
        List<DashboardTotalDTO> totals = new ArrayList<>();
        for (DashboardDAO.TotalRow t : dao.totals(start, end, who.companyIds()))
            totals.add(new DashboardTotalDTO(
                    t.employeeId(),
                    t.eventId(),
                    t.minutes(),
                    t.days(),
                    estimatedValue(
                            hourly.getOrDefault(t.employeeId(), 0.0),
                            t.minutes(),
                            factors.getOrDefault(t.eventId(), 1.0))));
        List<DashboardDayDTO> days = new ArrayList<>();
        for (DashboardDAO.DayRow d : dao.daily(start, end, who.companyIds()))
            days.add(new DashboardDayDTO(d.date().toString(), d.employeeId(), d.eventId(), d.minutes()));
        return new DashboardDTO(start, end, events, totals, days);
    }

    /** start <= end and at most MAX_DAYS between them (422) */
    static void validatePeriod(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) throw new BusinessException("A data inicial não pode ser maior que a final.");
        if (ChronoUnit.DAYS.between(start, end) > MAX_DAYS)
            throw new BusinessException("Escolha um período de até 13 meses.");
    }

    private List<DashboardEventDTO> events() {
        List<DashboardEventDTO> out = new ArrayList<>();
        for (DashboardDAO.EventRow e : dao.events())
            out.add(new DashboardEventDTO(
                    e.id(),
                    e.description(),
                    e.nature(),
                    e.factor() == null ? 0 : e.factor().doubleValue(),
                    e.medicalCertificate(),
                    cssClass(e.nature(), e.description(), e.medicalCertificate()),
                    absenceType(e.description())));
        return out;
    }

    /** value of one hour per employee: salary / monthly hours */
    private Map<Integer, Double> hourlyValues() {
        Map<Integer, Double> out = new HashMap<>();
        for (DashboardDAO.SalaryRow s : dao.salaries()) {
            double salary = s.salary() == null ? 0 : s.salary().doubleValue();
            double hours =
                    s.monthlyMinutes() == null ? DEFAULT_MONTHLY_HOURS : s.monthlyMinutes() / (double) MINUTES_PER_HOUR;
            out.put(s.employeeId(), salary > 0 ? salary / hours : 0.0);
        }
        return out;
    }

    /** hour value x hours x factor, in cents rounded half up */
    static double estimatedValue(double hourly, int minutes, double factor) {
        double v = Double.isNaN(hourly) || Double.isInfinite(hourly) ? 0 : hourly;
        double f = factor == 0 || Double.isNaN(factor) ? 1 : factor;
        return Math.floor(v * (minutes / (double) MINUTES_PER_HOUR) * f * 100 + 0.5) / 100;
    }

    /** the class of an event: by its nature code and, without one, by words in the description */
    static String cssClass(String nature, String description, boolean medicalCertificate) {
        String n = nature == null ? "" : nature.trim();
        String d = description == null ? "" : description.toUpperCase(Locale.ROOT);
        switch (n) {
            case "DE":
                return "overtime";
            case "NN":
                return "night";
            case "DN":
                return "normal";
            case "DC":
                return "credit";
            case "FA", "DP":
                return "negative";
            default:
                break;
        }
        if (OVERTIME.matcher(d).find()) return "overtime";
        if (NIGHT.matcher(d).find()) return "night";
        if (NEGATIVE.matcher(d).find()) return "negative";
        if (medicalCertificate || LEAVE.matcher(d).find()) return "leave";
        if (VACATION.matcher(d).find()) return "vacation";
        if (CREDIT.matcher(d).find()) return "credit";
        return "other";
    }

    /** the group of the absence chart (text shown on screen) */
    static String absenceType(String description) {
        String d = description == null ? "" : description.toUpperCase(Locale.ROOT);
        if (d.contains("FALTA")) return "Faltas";
        if (d.contains("REFEI")) return "Atrasos na refeição";
        if (d.contains("ATRASO")) return "Atrasos";
        if (EARLY_LEAVE.matcher(d).find()) return "Saídas antecipadas";
        return "Outros débitos";
    }
}
