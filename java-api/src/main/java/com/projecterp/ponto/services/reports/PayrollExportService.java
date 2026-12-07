package com.projecterp.ponto.services.reports;

import com.projecterp.ponto.dao.reports.ReportsDAO;
import com.projecterp.ponto.dao.reports.ReportsDAO.ClosureRow;
import com.projecterp.ponto.dtos.reports.PayrollExportDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.ListUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> payroll export. The values are the ones of the Closure report (relatorio_fechamento of the closure period
 * that contains the reference date), only the summary events marked "goes to the payroll". One line per employee and
 * event.
 *   CSV (;):  FOLHA;CRACHA;NOME;EVENTO;DESCRICAO;QUANTIDADE;TIPO          (TIPO: H hours, D days, V value)
 *   TXT fixed: identification (15, zeros on the left) + event (5, zeros) + quantity (11, 2 decimals without the comma,
 *              hours in hundredths or HHMM by the option) + type (1) - 32 positions per line.
 * Runs in a transaction that ends in rollback (the report function creates temporary tables).
 */
@Service
@RequiredArgsConstructor
public class PayrollExportService {
    static final int BATCH = 300;
    static final int MAX_EMPLOYEES = 5000;
    static final String PREVIEW = "preview";
    static final String CSV = "csv";
    static final String TXT = "txt";
    static final Charset ANSI = Charset.forName("windows-1252");

    private final ReportsDAO reports;
    private final CompanyScopeService scope;

    /** what the closure function gave for the export */
    private record Collected(
            PeriodDTO period,
            List<PayrollExportDTO.Line> lines,
            List<PayrollExportDTO.WithoutId> withoutId,
            int marked) {}

    /** the format asked (default preview) */
    public static boolean isPreview(PayrollExportDTO.Request b) {
        return b.format() == null || PREVIEW.equals(b.format());
    }

    @Transactional
    public PayrollExportDTO.Preview preview(PayrollExportDTO.Request b, CredentialsDTO who) {
        Collected c = collect(b, who);
        int employees = (int)
                c.lines().stream().map(PayrollExportDTO.Line::badge).distinct().count();
        return new PayrollExportDTO.Preview(c.period(), c.lines(), c.withoutId(), c.marked(), employees);
    }

    @Transactional
    public PayrollExportDTO.File file(PayrollExportDTO.Request b, CredentialsDTO who) {
        Collected c = collect(b, who);
        if (c.marked() == 0)
            throw new BusinessException("Nenhum evento de resumo está marcado \"vai para a folha\". Marque em Cadastros"
                    + " → Eventos (evento de resumo/folha) e exporte de novo.");
        if (c.lines().isEmpty())
            throw new BusinessException(
                    "Nada para exportar: nenhum evento marcado \"vai para a folha\" com valor no período.");
        boolean csv = CSV.equals(b.format());
        boolean byBadge = "badge".equals(b.idField());
        boolean hhmm = "hhmm".equals(b.hours());
        String text = csv ? csv(c.lines(), byBadge, !Boolean.FALSE.equals(b.header())) : txt(c.lines(), byBadge, hhmm);
        boolean utf8 = "utf8".equals(b.encoding());
        Charset cs = utf8 ? StandardCharsets.UTF_8 : ANSI;
        return new PayrollExportDTO.File(
                "folha_" + b.referenceDate() + (csv ? ".csv" : ".txt"),
                (csv ? "text/csv" : "text/plain") + "; charset=" + (utf8 ? "utf-8" : "windows-1252"),
                (utf8 ? text : unaccentedIfNotFits(text, cs)).getBytes(cs));
    }

    /* ------------------------------------------------------------------ steps */

    private Collected collect(PayrollExportDTO.Request b, CredentialsDTO who) {
        reports.rollbackAtEnd();
        if (b.referenceDate() == null)
            throw new BusinessException("Informe uma data dentro do período de apuração que deseja exportar.");
        boolean byBadge = "badge".equals(b.idField());
        boolean hhmm = "hhmm".equals(b.hours());
        int marked = reports.payrollEventCount();
        Map<String, Acc> rows = new LinkedHashMap<>();
        List<PayrollExportDTO.WithoutId> withoutId = new ArrayList<>();
        PeriodDTO period = null;
        if (marked != 0)
            for (List<Integer> batch : ListUtils.chunks(employees(b, who), BATCH))
                for (ClosureRow x : reports.closure(b.referenceDate(), false, true, ReportFormat.employeesXml(batch))) {
                    if (period == null && x.periodStart() != null)
                        period = new PeriodDTO(x.periodStart(), x.periodEnd());
                    add(x, rows, withoutId, byBadge);
                }
        List<PayrollExportDTO.Line> lines = rows.values().stream()
                .sorted(Comparator.comparing((Acc a) -> a.name, ReportFormat.TEXT)
                        .thenComparing(a -> a.code == null ? 0 : a.code))
                .map(a -> new PayrollExportDTO.Line(
                        a.payrollCode,
                        a.badge,
                        a.name,
                        a.company,
                        a.code,
                        a.description,
                        a.type,
                        a.value,
                        quantity(a.value, a.type, hhmm, true)))
                .toList();
        return new Collected(period, lines, withoutId, marked);
    }

    /** one employee + event being summed */
    private static final class Acc {
        String payrollCode, badge, name, company, description, type;
        Integer code;
        BigDecimal value = BigDecimal.ZERO;
    }

    /** sums one row of the closure function (only payroll events with a value; without identification = listed apart) */
    private static void add(
            ClosureRow x, Map<String, Acc> rows, List<PayrollExportDTO.WithoutId> withoutId, boolean byBadge) {
        if (x.code() == null || !Boolean.TRUE.equals(x.payroll())) return;
        if (x.value() == null || x.value().signum() == 0) return;
        String payroll = x.payrollCode() == null ? "" : x.payrollCode().strip();
        String badge = x.badge() == null ? "" : x.badge();
        String id = byBadge ? badge : payroll;
        if (id.isEmpty()) {
            if (withoutId.stream().noneMatch(o -> o.badge().equals(badge)))
                withoutId.add(new PayrollExportDTO.WithoutId(badge, x.name()));
            return;
        }
        String type = x.valueType() == null ? "H" : x.valueType().strip();
        Acc a = rows.computeIfAbsent(id + "|" + x.code(), k -> {
            Acc n = new Acc();
            n.payrollCode = payroll;
            n.badge = badge;
            n.name = x.name();
            n.company = x.company();
            n.code = x.code();
            n.description = x.description();
            n.type = type.isEmpty() ? "H" : type;
            return n;
        });
        a.value = a.value.add(x.value());
    }

    private List<Integer> employees(PayrollExportDTO.Request b, CredentialsDTO who) {
        scope.checkCompany(who, b.companyId());
        scope.checkPersons(who, b.employeeIds());
        List<Integer> chosen = b.employeeIds() == null
                ? List.of()
                : b.employeeIds().stream().filter(i -> i != null && i != 0).toList();
        List<Integer> ids = reports.filteredEmployees(new ReportsDAO.EmployeeFilter(
                b.companyId(),
                b.departmentId(),
                b.jobTitleId(),
                chosen,
                Boolean.TRUE.equals(b.includeDismissed()),
                who.companyIds()));
        if (ids.isEmpty()) throw new BusinessException("Nenhum colaborador encontrado com esses filtros.");
        if (ids.size() > MAX_EMPLOYEES)
            throw new BusinessException("Os filtros trouxeram " + ids.size()
                    + " colaboradores. Filtre por empresa (máximo " + MAX_EMPLOYEES + ").");
        return ids;
    }

    /** the quantity as text: hours (minutes from the database) in decimal or HH:MM; days/value with 2 decimals */
    static String quantity(BigDecimal v, String type, boolean hhmm, boolean csv) {
        if ("H".equals(type)) {
            if (hhmm) {
                String s = ReportFormat.hhmm(v);
                return csv ? s : s.replace(":", "").replace("-", "");
            }
            String d = ReportFormat.fixed(v.divide(BigDecimal.valueOf(60), 10, RoundingMode.HALF_UP), 2);
            return csv ? d.replace('.', ',') : d.replace(".", "").replace("-", "");
        }
        String d = ReportFormat.fixed(v, 2);
        return csv ? d.replace('.', ',') : d.replace(".", "").replace("-", "");
    }

    private static String csv(List<PayrollExportDTO.Line> lines, boolean byBadge, boolean header) {
        StringBuilder sb = new StringBuilder();
        if (header)
            sb.append(
                            byBadge
                                    ? "CRACHA;FOLHA;NOME;EVENTO;DESCRICAO;QUANTIDADE;TIPO"
                                    : "FOLHA;CRACHA;NOME;EVENTO;DESCRICAO;QUANTIDADE;TIPO")
                    .append("\r\n");
        for (PayrollExportDTO.Line l : lines)
            sb.append(String.join(
                            ";",
                            TextUtils.csvField(byBadge ? l.badge() : l.payrollCode()),
                            TextUtils.csvField(byBadge ? l.payrollCode() : l.badge()),
                            TextUtils.csvField(l.name()),
                            TextUtils.csvField(String.valueOf(l.code())),
                            TextUtils.csvField(l.description()),
                            TextUtils.csvField(l.quantity()),
                            TextUtils.csvField(l.type())))
                    .append("\r\n");
        return sb.toString();
    }

    private static String txt(List<PayrollExportDTO.Line> lines, boolean byBadge, boolean hhmm) {
        StringBuilder sb = new StringBuilder();
        for (PayrollExportDTO.Line l : lines)
            sb.append(zeros(byBadge ? l.badge() : l.payrollCode(), 15))
                    .append(zeros(String.valueOf(l.code()), 5))
                    .append(zeros(quantity(l.value(), l.type(), hhmm, false), 11))
                    .append(l.type().charAt(0))
                    .append("\r\n");
        return sb.toString();
    }

    private static String zeros(String s, int n) {
        String d = s == null ? "" : s.replaceAll("\\D", "");
        if (d.length() > n) d = d.substring(d.length() - n);
        return "0".repeat(n - d.length()) + d;
    }

    /** what windows-1252 cannot write goes without the accent (instead of "?") */
    private static String unaccentedIfNotFits(String s, Charset cs) {
        CharsetEncoder enc = cs.newEncoder();
        if (enc.canEncode(s)) return s;
        StringBuilder o = new StringBuilder();
        for (char ch : s.toCharArray()) {
            String c = String.valueOf(ch);
            o.append(
                    enc.canEncode(c)
                            ? c
                            : Normalizer.normalize(c, Normalizer.Form.NFD).replaceAll("\\p{M}", ""));
        }
        return o.toString();
    }
}
