package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dtos.closure.ClosureCloseDTO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.PublicationResultDTO;
import com.projecterp.ponto.dtos.documents.ClosurePublicationDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.enums.DayStatus;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.closure.ClosurePublisher;
import com.projecterp.ponto.services.timesheet.GridService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/*
 * The documents side of the closure (ClosurePublisher): the closure DTOs become a ClosurePublicationDTO for the
 * ClosingPublicationService, and the grid of each employee comes from the jOOQ GridService in the old shape its time
 * card HTML reads (PT keys and status tokens). Runs in the closure job thread, with the credentials of who closed.
 */
@Component
@RequiredArgsConstructor
public class ClosurePublicationAdapter implements ClosurePublisher {
    private final GridService grid;
    private final ClosingPublicationService publication;

    @Override
    public PublicationResultDTO publish(
            CompanyRefDTO company,
            LocalDate start,
            LocalDate end,
            List<Integer> employeeIds,
            boolean timeCard,
            List<ClosureCloseDTO.Attachment> attachments,
            CredentialsDTO who) {
        List<ClosurePublicationDTO.Attachment> files = new ArrayList<>();
        for (ClosureCloseDTO.Attachment a : attachments)
            files.add(new ClosurePublicationDTO.Attachment(a.title(), a.name(), a.html(), a.base64()));
        ClosurePublicationDTO in = new ClosurePublicationDTO(
                company.id(), company.name(), start, end, List.copyOf(employeeIds), timeCard, files);
        ClosurePublicationDTO.Result r =
                publication.publish(in, (personId, s, e) -> legacyGrid(grid.build(personId, s, e, false)), who);
        List<String> errors = new ArrayList<>();
        for (ClosurePublicationDTO.Failure f : r.failures()) errors.add(f.error());
        return new PublicationResultDTO(r.timeCards(), r.attachments(), errors);
    }

    /** the old status tokens the time card HTML (CSS classes and bands) still uses */
    static String legacyStatus(DayStatus s) {
        if (s == null) return null;
        return switch (s) {
            case NOT_CALCULATED -> "nao_calculado";
            case DAY_OFF -> "folga";
            case HOLIDAY -> "feriado";
            case VACATION -> "ferias";
            case LEAVE -> "afastamento";
            case DISMISSED -> "desligado";
            case ABSENCE -> "falta";
            case ALERT -> "alerta";
            case OK -> "ok";
        };
    }

    /** the grid in the old shape read by ClosingPublicationService.timeCardHtml */
    static Map<String, Object> legacyGrid(GridDTO g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(
                "periodo",
                Map.of(
                        "ini",
                        DateUtils.iso(g.period().start()),
                        "fim",
                        DateUtils.iso(g.period().end())));
        Map<String, Object> c = new LinkedHashMap<>();
        GridDTO.Employee e = g.employee();
        c.put("nome", e.name());
        c.put("cracha", e.badge());
        c.put("folha", e.payrollCode());
        c.put("empresa", e.company());
        m.put("colaborador", c);
        m.put("colunas", new ArrayList<Object>(g.columns()));
        m.put("totais", new ArrayList<Object>(g.totals()));
        List<Object> others = new ArrayList<>();
        for (GridDTO.OtherTotal o : g.otherTotals()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("descricao", o.description());
            x.put("total", o.total());
            others.add(x);
        }
        m.put("outrosTotais", others);
        List<Object> days = new ArrayList<>();
        for (GridDTO.Day d : g.days()) days.add(legacyDay(d));
        m.put("dias", days);
        return m;
    }

    private static Map<String, Object> legacyDay(GridDTO.Day d) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("data", DateUtils.iso(d.date()));
        x.put("diaSemana", d.weekday());
        x.put("dsm", (double) d.weekdayIndex());
        x.put("status", legacyStatus(d.status()));
        x.put("jornada", d.workday());
        List<Object> marks = new ArrayList<>();
        for (GridDTO.Punch p : d.punches()) {
            Map<String, Object> mk = new LinkedHashMap<>();
            mk.put("hora", p.time());
            mk.put("tipo", p.type());
            marks.add(mk);
        }
        x.put("marcas", marks);
        x.put("eventos", new ArrayList<Object>(d.columnTotals()));
        if (d.allowance() != null) {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("total", d.allowance().total());
            a.put("motivo", d.allowance().reason());
            x.put("abono", a);
        }
        return x;
    }
}
