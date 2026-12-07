package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dtos.documents.ClosurePublicationDTO;
import com.projecterp.ponto.dtos.documents.ConvertRequestDTO;
import com.projecterp.ponto.dtos.documents.PositionDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.enums.DocumentValues.Source;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Period closure -> documents to sign: the time card of the closed period of each employee (same look as the site's
 * reports) and the attached files, published for the employees closed without error. Each document is its own
 * transaction: an attachment that fails is reported and the others go on.
 * Called by the migrated closure through ClosurePublicationAdapter (ClosurePublisher), in the closure job thread that
 * runs with the credentials of the user who closed the period (Credentials.wrap / runAs).
 */
@Service
@Slf4j
public class ClosingPublicationService {
    private static final Map<String, String> BAND = Map.of(
            "folga", "FOLGA / DSR",
            "feriado", "FERIADO",
            "ferias", "FÉRIAS",
            "afastamento", "AFASTAMENTO",
            "desligado", "DESLIGADO",
            "falta", "FALTA");

    /** the box of the signature on the last page of an attached PDF */
    private static final PositionDTO ATTACHMENT_PDF_BOX = new PositionDTO(-1, 0.55, 0.86, 0.38, 0.09, null);

    private static final PositionDTO AT_THE_END = new PositionDTO(null, null, null, null, null, "end");

    private final DocumentsService documentsService;
    private final DocumentConversionService conversion;
    private final DocumentsDAO documents;

    /** the time card grid of an employee in a period (the timesheet grid in its old shape, plain maps and lists) */
    @FunctionalInterface
    public interface TimeCardGrids {
        Map<String, Object> grid(int personId, LocalDate start, LocalDate end);
    }

    public ClosingPublicationService(
            DocumentsService documentsService, DocumentConversionService conversion, DocumentsDAO documents) {
        this.documentsService = documentsService;
        this.conversion = conversion;
        this.documents = documents;
    }

    public ClosurePublicationDTO.Result publish(ClosurePublicationDTO in, TimeCardGrids grids, CredentialsDTO who) {
        List<ClosurePublicationDTO.Failure> failures = new ArrayList<>();
        List<Integer> persons = existing(in.personIds());
        int timeCards = in.timeCard() && !persons.isEmpty() ? publishTimeCards(in, persons, grids, failures, who) : 0;
        int attachments = 0;
        for (ClosurePublicationDTO.Attachment an :
                in.attachments() == null ? List.<ClosurePublicationDTO.Attachment>of() : in.attachments()) {
            try {
                publishAttachment(in, an, persons, who);
                attachments++;
            } catch (RuntimeException e) {
                failures.add(new ClosurePublicationDTO.Failure(
                        null, an.fileName(), ClientErrors.message("publication attachment", e)));
            }
        }
        return new ClosurePublicationDTO.Result(timeCards, attachments, failures);
    }

    /** the persons that exist, in the order sent */
    List<Integer> existing(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        Set<Integer> found = documents.existingPersons(ids);
        return ids.stream().filter(found::contains).toList();
    }

    private int publishTimeCards(
            ClosurePublicationDTO in,
            List<Integer> persons,
            TimeCardGrids grids,
            List<ClosurePublicationDTO.Failure> failures,
            CredentialsDTO who) {
        Map<Integer, String> byPerson = new LinkedHashMap<>();
        for (Integer personId : persons) {
            try {
                byPerson.put(
                        personId,
                        timeCardHtml(grids.grid(personId, in.periodStart(), in.periodEnd()), in.companyName()));
            } catch (RuntimeException e) {
                failures.add(new ClosurePublicationDTO.Failure(
                        personId, null, ClientErrors.message("publication time card " + personId, e)));
            }
        }
        if (byPerson.isEmpty()) return 0;
        String title = "Espelho de ponto " + period(in)
                + (in.companyName() != null && !in.companyName().isEmpty() ? " — " + in.companyName() : "");
        DocumentsService.DocumentInput doc = new DocumentsService.DocumentInput(
                title,
                "Espelho de ponto do período fechado. Confira e assine.",
                Source.CLOSURE.stored(),
                new DocumentConversionService.Converted(DocumentValues.TYPE_HTML, "", null),
                null,
                AT_THE_END,
                in.periodStart(),
                in.periodEnd(),
                in.companyId());
        return documentsService
                .createDocument(doc, null, List.of(), byPerson, who)
                .recipientCount();
    }

    private void publishAttachment(
            ClosurePublicationDTO in, ClosurePublicationDTO.Attachment an, List<Integer> persons, CredentialsDTO who) {
        DocumentConversionService.Converted file =
                conversion.convert(new ConvertRequestDTO(an.html(), an.base64(), an.fileName()));
        String title = an.title() != null && !an.title().isEmpty()
                ? an.title()
                : (an.fileName() == null || an.fileName().isEmpty() ? "Documento" : an.fileName())
                        .replaceFirst("\\.[^.]+$", "");
        DocumentsService.DocumentInput doc = new DocumentsService.DocumentInput(
                title,
                "Documento do fechamento " + period(in),
                Source.CLOSURE.stored(),
                file,
                an.fileName(),
                DocumentValues.TYPE_PDF.equals(file.type()) ? ATTACHMENT_PDF_BOX : AT_THE_END,
                in.periodStart(),
                in.periodEnd(),
                in.companyId());
        documentsService.createDocument(doc, null, persons, null, who);
    }

    private static String period(ClosurePublicationDTO in) {
        return DateUtils.br(in.periodStart()) + " a " + DateUtils.br(in.periodEnd());
    }

    /* ---------------------------------------------------------------- time card */
    /** the time card in the SAME look as the site's reports (navy + teal), to sign in the app */
    static String timeCardHtml(Map<String, Object> grid, String companyName) {
        List<?> columns = list(grid.get("colunas"));
        Object employee = grid.get("colaborador");
        StringBuilder rows = new StringBuilder();
        for (Object day : list(grid.get("dias"))) rows.append(dayRow(day, columns.size()));
        Object totals = grid.get("totais");
        Object period = grid.get("periodo");
        StringBuilder th = new StringBuilder();
        for (Object x : columns) th.append("<th>").append(esc(x)).append("</th>");
        StringBuilder tf = new StringBuilder();
        for (Object t : list(totals)) tf.append("<th>").append(esc(orEmpty(t))).append("</th>");
        String company =
                text(orEmpty(companyName != null && !companyName.isEmpty() ? companyName : get(employee, "empresa")));
        Object payroll = get(employee, "folha");
        return "<div class=\"rp\"><div class=\"folha\">\n"
                + "            <div class=\"rp-topo\"><div class=\"rp-marca\"><b>ESPELHO DE PONTO</b><span>"
                + brDate(get(period, "ini")) + " a " + brDate(get(period, "fim")) + "</span></div>\n"
                + "              <div class=\"rp-emp\"><b>" + esc(company) + "</b></div></div>\n"
                + "            <div class=\"rp-info\"><div class=\"g2 nome\"><small>Colaborador</small><b>"
                + esc(get(employee, "nome")) + "</b></div>\n"
                + "              <div><small>Crachá</small><b>" + esc(get(employee, "cracha"))
                + "</b></div><div><small>Folha</small><b>" + esc(payroll == null ? "—" : payroll)
                + "</b></div></div>\n"
                + "            <table><thead><tr><th>Data</th><th class=\"esq\">Dia</th><th>Jornada</th><th>1ª E</th><th>1ª S</th><th>2ª E</th><th>2ª S</th><th>3ª E</th><th>3ª S</th>"
                + th + "</tr></thead>\n"
                + "              <tbody>" + rows
                + "</tbody><tfoot><tr><th colspan=\"9\" class=\"esq\">Totais do período</th>" + tf
                + "</tr></tfoot></table>\n"
                + "            <div class=\"rp-leg\"><span><i style=\"background:#fdecec\"></i>Falta</span><span><i style=\"background:#eef4ff\"></i>Feriado</span><span><i style=\"background:#e8f8f4\"></i>Férias</span>\n"
                + "              <span><i style=\"background:#fff6e5\"></i>Afastamento</span><span><i style=\"background:#f0fdf4\"></i>Abonado</span><span><i style=\"background:#f1f4f9\"></i>Fim de semana</span>\n"
                + "              <span><b style=\"color:#2563eb\">08:00*</b> batida incluída</span><span><b style=\"color:#dc2626\">F.M.</b> falta de marcação</span></div>\n"
                + "            " + totalsBlock(columns, totals) + "\n"
                + "            " + otherTotals(list(grid.get("outrosTotais"))) + "\n"
                + "            <div class=\"rp-sec\">Declaração</div><div style=\"margin:0 14px\">Declaro que conferi as marcações e os totais do período acima.</div>\n"
                + "            </div></div>";
    }

    private static String dayRow(Object day, int columnCount) {
        List<Object> marks = new ArrayList<>();
        List<Object> valid = new ArrayList<>();
        for (Object x : list(get(day, "marcas"))) if (!"D".equals(get(x, "tipo"))) marks.add(x);
        for (Object x : marks) if ("O".equals(get(x, "tipo")) || "I".equals(get(x, "tipo"))) valid.add(x);
        Object status = get(day, "status");
        Object allowance = get(day, "abono");
        String band = status instanceof String s ? BAND.get(s) : null;
        String punches;
        if (band != null && valid.isEmpty()) punches = "<td colspan=\"6\" class=\"faixa\">" + band + "</td>";
        else if (truthy(allowance) && valid.isEmpty()) {
            Object reason = get(allowance, "motivo");
            punches =
                    "<td colspan=\"6\" class=\"faixa\">ABONADO" + (truthy(reason) ? " — " + esc(reason) : "") + "</td>";
        } else punches = punchCells(marks);
        List<String> cls = new ArrayList<>();
        if (get(day, "dsm") instanceof Number n && (n.doubleValue() == 0 || n.doubleValue() == 6)) cls.add("fds");
        if (truthy(status)) cls.add("st-" + text(status));
        if (truthy(allowance)) cls.add("abon");
        Object events = get(day, "eventos");
        StringBuilder evs = new StringBuilder();
        for (int i = 0; i < columnCount; i++)
            evs.append("<td>").append(esc(orEmpty(at(events, i)))).append("</td>");
        String weekDay = text(orEmpty(get(day, "diaSemana")));
        String date = brDate(get(day, "data"));
        return "<tr class=\"" + String.join(" ", cls) + "\"><td><b>" + date.substring(0, Math.min(5, date.length()))
                + "</b></td><td class=\"esq\">" + esc(weekDay.substring(0, Math.min(3, weekDay.length())))
                + "</td><td>" + esc(orEmpty(get(day, "jornada"))) + "</td>" + punches + evs + "</tr>";
    }

    private static String punchCells(List<Object> marks) {
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < 6; k++) {
            Object x = k < marks.size() ? marks.get(k) : null;
            Object t = x == null ? null : get(x, "tipo");
            sb.append("<td class=\"")
                    .append("F".equals(t) ? "fm" : "I".equals(t) ? "inc" : "")
                    .append("\">");
            if (truthy(x)) sb.append("F".equals(t) ? "F.M." : esc(get(x, "hora")) + ("I".equals(t) ? "*" : ""));
            sb.append("</td>");
        }
        return sb.toString();
    }

    private static String totalsBlock(List<?> columns, Object totals) {
        StringBuilder rs = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            Object v = at(totals, i);
            if (truthy(v))
                rs.append("<div><span>")
                        .append(esc(columns.get(i)))
                        .append("</span><b>")
                        .append(esc(v))
                        .append("</b></div>");
        }
        return rs.isEmpty() ? "" : "<div class=\"rp-sec\">Totais</div><div class=\"resumo\">" + rs + "</div>";
    }

    private static String otherTotals(List<?> others) {
        if (others.isEmpty()) return "";
        StringBuilder ot = new StringBuilder("<div class=\"resumo\">");
        for (Object o : others)
            ot.append("<div><span>")
                    .append(esc(get(o, "descricao")))
                    .append("</span><b>")
                    .append(esc(get(o, "total")))
                    .append("</b></div>");
        return ot.append("</div>").toString();
    }

    /* ---------------------------------------------------------------- reading the grid (plain maps and lists) */
    private static Object get(Object o, String key) {
        return o instanceof Map<?, ?> m ? m.get(key) : null;
    }

    /** position i of a list, or key "i" of a map */
    private static Object at(Object o, int i) {
        if (o instanceof List<?> l) return i < l.size() ? l.get(i) : null;
        return o instanceof Map<?, ?> m ? m.get(String.valueOf(i)) : null;
    }

    private static List<?> list(Object v) {
        return v instanceof List<?> l ? l : List.of();
    }

    /** empty, zero, false and missing are "nothing" */
    private static boolean truthy(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0 && !Double.isNaN(n.doubleValue());
        if (v instanceof String s) return !s.isEmpty();
        return true;
    }

    private static Object orEmpty(Object v) {
        return truthy(v) ? v : "";
    }

    /** a value as text (a whole number without ".0") */
    private static String text(Object v) {
        if (v == null) return "";
        if (v instanceof Double d && d == Math.rint(d) && !d.isInfinite()) return String.valueOf(d.longValue());
        return String.valueOf(v);
    }

    private static String esc(Object v) {
        return DocumentRenderService.escapeHtml(text(v));
    }

    /** "yyyy-mm-dd..." -> "dd/mm/yyyy" ("" for nothing) */
    private static String brDate(Object v) {
        return truthy(v) ? DateUtils.isoToBr(TextUtils.truncate(text(v), 10)) : "";
    }
}
