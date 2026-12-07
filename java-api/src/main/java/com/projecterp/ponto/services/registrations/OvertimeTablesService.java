package com.projecterp.ponto.services.registrations;

import static com.projecterp.ponto.services.registrations.RegistrationRules.hhmm;
import static com.projecterp.ponto.services.registrations.RegistrationRules.invalid;

import com.projecterp.ponto.dao.registrations.OvertimeTablesDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dtos.registrations.EventRefDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeBandDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeDayDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableSummaryDTO;
import com.projecterp.ponto.exceptions.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Overtime tables (Registrations -> Overtime tables, and the "Tabela de HE" tab of a parameter): each of the 11 week
 * entries has up to 4 overtime bands (each up to a time, the last one up to 99:59) and the standby, meal and art. 71
 * events. The rest and compensated entries count only with their option on. Saved by the parameter screen.
 */
@Service
@RequiredArgsConstructor
public class OvertimeTablesService {
    /** hs_tb_01191.cd_semana */
    static final List<String> WEEK = List.of(
            "Domingo",
            "Segunda",
            "Terça",
            "Quarta",
            "Quinta",
            "Sexta",
            "Sábado",
            "Feriado",
            "Folga",
            "Descanso",
            "Compensado");

    /** week entries that only count with their option on */
    static final int REST_ENTRY = 9;

    static final int COMPENSATED_ENTRY = 10;

    /** overtime bands of a week entry */
    static final int BANDS = 4;

    /** item types of hs_tb_01191 */
    static final String BAND = "H";

    static final String STANDBY = "S";
    static final String MEAL = "R";
    static final String ART71 = "T";

    private final OvertimeTablesDAO tables;
    private final RegistrationEventsDAO events;

    @Transactional(readOnly = true)
    public List<OvertimeTableSummaryDTO> list() {
        return tables.list();
    }

    @Transactional(readOnly = true)
    public OvertimeTableDTO getById(int id) {
        OvertimeTableDTO t = load(id);
        if (t == null) throw new NotFoundException("Tabela de hora extra não encontrada.");
        return t;
    }

    /** the table with its week; null when id is empty or the table does not exist */
    OvertimeTableDTO load(Integer id) {
        if (id == null || id == 0) return null;
        OvertimeTablesDAO.OvertimeTableRow t = tables.find(id);
        if (t == null) return null;
        List<OvertimeTablesDAO.OvertimeItemRow> items = tables.items(id);
        List<OvertimeDayDTO> week = new ArrayList<>();
        for (int s = 0; s < WEEK.size(); s++) {
            List<OvertimeTablesDAO.OvertimeItemRow> ofDay = new ArrayList<>();
            for (OvertimeTablesDAO.OvertimeItemRow x : items)
                if (Integer.valueOf(s).equals(x.weekday())) ofDay.add(x);
            List<OvertimeBandDTO> bands = new ArrayList<>();
            for (int q = 1; q <= BANDS; q++) bands.add(band(ofDay, q));
            week.add(new OvertimeDayDTO(
                    s,
                    WEEK.get(s),
                    bands,
                    event(find(ofDay, STANDBY)),
                    event(find(ofDay, MEAL)),
                    event(find(ofDay, ART71))));
        }
        return new OvertimeTableDTO(
                t.id(),
                t.code(),
                t.description(),
                t.type(),
                t.distinguishesRest(),
                t.distinguishesCompensated(),
                t.concatenatesNight(),
                t.distinguishesMealStandby(),
                week);
    }

    private static OvertimeBandDTO band(List<OvertimeTablesDAO.OvertimeItemRow> ofDay, int sequence) {
        for (OvertimeTablesDAO.OvertimeItemRow y : ofDay)
            if (BAND.equals(y.type()) && Integer.valueOf(sequence).equals(y.sequence()))
                return new OvertimeBandDTO(
                        y.eventId(), y.eventCode(), y.eventDescription(), y.factor(), hhmm(y.total()));
        return null;
    }

    private static OvertimeTablesDAO.OvertimeItemRow find(List<OvertimeTablesDAO.OvertimeItemRow> l, String type) {
        for (OvertimeTablesDAO.OvertimeItemRow y : l) if (type.equals(y.type())) return y;
        return null;
    }

    private static EventRefDTO event(OvertimeTablesDAO.OvertimeItemRow x) {
        return x == null ? null : new EventRefDTO(x.eventId(), x.eventCode(), x.eventDescription(), x.factor());
    }

    /** the event chosen in a field has to exist and not be deleted */
    void checkEvent(Integer eventId, String caption) {
        if (eventId == null || eventId == 0) return;
        if (!events.isActive(eventId)) throw invalid(caption + ": evento não encontrado ou excluído.");
    }

    /** saves (creates when there is no id) a table of the type D (day) or N (night); its id */
    int save(OvertimeTableDTO tb, String expectedType) {
        String caption = expectedType.equals("N") ? "Tabela de HE noturna" : "Tabela de HE diurna";
        if (!RegistrationRules.validCode(tb.code()))
            throw invalid(caption + ": informe o código.", "overtimeTable.code");
        String description = RegistrationRules.text(tb.description(), 100);
        if (description == null) throw invalid(caption + ": informe a descrição.", "overtimeTable.description");
        Integer id = tb.id() == null || tb.id() == 0 ? null : tb.id();
        if (tables.codeInUse(tb.code(), id == null ? 0 : id))
            throw invalid("Já existe outra tabela de hora extra com o código " + tb.code() + ".", "code");
        OvertimeTablesDAO.OvertimeTableRow row = new OvertimeTablesDAO.OvertimeTableRow(
                id,
                tb.code(),
                description,
                expectedType,
                Boolean.TRUE.equals(tb.distinguishesRest()),
                Boolean.TRUE.equals(tb.distinguishesCompensated()),
                Boolean.TRUE.equals(tb.concatenatesNight()),
                Boolean.TRUE.equals(tb.distinguishesMealStandby()));
        if (id != null) tables.update(row);
        else id = tables.insert(row);
        tables.deleteItems(id);
        for (OvertimeDayDTO day : tb.week() == null ? List.<OvertimeDayDTO>of() : tb.week())
            if (day != null) saveDay(id, day, row, caption);
        return id;
    }

    private void saveDay(int id, OvertimeDayDTO day, OvertimeTablesDAO.OvertimeTableRow row, String caption) {
        Integer s = day.weekday();
        if (s == null || s < 0 || s >= WEEK.size()) return;
        if (s == REST_ENTRY && !row.distinguishesRest()) return;
        if (s == COMPENSATED_ENTRY && !row.distinguishesCompensated()) return;
        String name = WEEK.get(s);
        saveBands(id, s, name, day.overtime() == null ? List.of() : day.overtime(), caption);
        saveItem(id, s, day.standby(), STANDBY, caption + " – " + name + " – Sobreaviso");
        saveItem(id, s, day.meal(), MEAL, caption + " – " + name + " – Refeição");
        saveItem(id, s, day.art71(), ART71, caption + " – " + name + " – Artigo 71 CLT");
    }

    /** the bands in order, each up to a later time; nothing after the band "até 99:59" */
    private void saveBands(int id, int s, String name, List<OvertimeBandDTO> bands, String caption) {
        int previous = -1;
        boolean closed = false;
        for (int q = 0; q < BANDS && q < bands.size(); q++) {
            OvertimeBandDTO f = bands.get(q);
            if (f == null || f.eventId() == null || f.eventId() == 0) continue;
            if (closed)
                throw invalid(caption + " – " + name
                        + ": existe faixa depois da faixa \"até 99:59\". Remova as faixas seguintes.");
            String band = caption + " – " + name + " – " + (q + 1) + "º intervalo";
            checkEvent(f.eventId(), band);
            Integer a = RegistrationRules.minutes(
                    f.until(), band + " (hora)", "overtimeTable.until", false, RegistrationRules.OVERTIME_MAX);
            int until = a == null ? RegistrationRules.OVERTIME_MAX : a;
            if (until <= previous)
                throw invalid(caption + " – " + name
                        + ": a hora de cada intervalo deve ser maior que a do intervalo anterior.");
            previous = until;
            if (until == RegistrationRules.OVERTIME_MAX) closed = true;
            tables.insertItem(id, f.eventId(), s, BAND, q + 1, until);
        }
    }

    private void saveItem(int id, int s, EventRefDTO e, String type, String caption) {
        if (e == null || e.eventId() == null || e.eventId() == 0) return;
        checkEvent(e.eventId(), caption);
        tables.insertItem(id, e.eventId(), s, type, 1, RegistrationRules.OVERTIME_MAX);
    }
}
