package com.projecterp.ponto.services.personsextra;

import com.projecterp.ponto.dao.personsextra.RostersDAO;
import com.projecterp.ponto.dao.personsextra.WorkdayDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDayDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDayInputDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSaveDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSummaryDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Rosters (Registrations -> Rosters): list, one roster with its day sequence, create, save and delete (only when no
 * active person uses it). The sequence sent replaces the roster's sequence. Rosters belong to the whole tenant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RostersService {
    static final int MIN_DAYS = 2;
    static final int MAX_DAYS = 60;

    /** the description is kept with up to this many characters */
    static final int DESCRIPTION_MAX = 80;

    static final String WORK = "T";
    static final String DAY_OFF = "F";
    static final String REST = "D";

    private final RostersDAO rosters;
    private final WorkdayDAO workday;

    @Transactional(readOnly = true)
    public List<RosterSummaryDTO> list() {
        return rosters.list().stream()
                .map(r -> new RosterSummaryDTO(
                        r.id(),
                        r.code(),
                        r.description(),
                        DateUtils.iso(r.start()),
                        r.workDays(),
                        r.restDays(),
                        r.activeEmployeeCount()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RosterDTO getById(int id) {
        RostersDAO.RosterRow e = rosters.find(id);
        if (e == null) throw new NotFoundException("Escala não encontrada.");
        List<RosterDayDTO> days = rosters.days(id).stream()
                .map(d -> new RosterDayDTO(
                        d.order(), d.scheduleId(), d.type(), d.scheduleCode(), d.scheduleDescription()))
                .toList();
        return new RosterDTO(
                e.id(),
                e.code(),
                e.description(),
                DateUtils.iso(e.start()),
                e.baseHours(),
                e.dsr(),
                e.restDayOff(),
                e.nightShiftBonus(),
                e.holidayAsNormalDay(),
                e.sundayAsNormalDay(),
                e.absenceOnHoliday(),
                e.vacationAsNormalDay(),
                e.compensatedBridge(),
                days);
    }

    @Transactional
    public SaveResultDTO create(RosterSaveDTO body, CredentialsDTO who) {
        RostersDAO.RosterValues v = validate(body, 0);
        int id = rosters.insert(v);
        saveDays(id, body.daysOrEmpty());
        log.info("Roster {} created by {}", id, who.login());
        return new SaveResultDTO(id, "Escala cadastrada com sucesso.");
    }

    @Transactional
    public SaveResultDTO update(int id, RosterSaveDTO body, CredentialsDTO who) {
        RostersDAO.RosterValues v = validate(body, id);
        if (rosters.find(id) == null) throw new NotFoundException("Escala não encontrada.");
        rosters.update(id, v);
        saveDays(id, body.daysOrEmpty());
        log.info("Roster {} saved by {}", id, who.login());
        return new SaveResultDTO(id, "Escala atualizada com sucesso.");
    }

    @Transactional
    public MessageDTO delete(int id, CredentialsDTO who) {
        int n = rosters.activeEmployees(id);
        if (n != 0)
            throw new BusinessException("Não é possível excluir: " + n + " pessoa(s) ativa(s) usam esta escala.");
        rosters.exclude(id);
        log.info("Roster {} deleted by {}", id, who.login());
        return new MessageDTO("Escala excluída.");
    }

    /* ---------------------------------------------------------------- steps */

    /** code, description, cycle start and a sequence of 2-60 days with at least one worked day (with its schedule) */
    private RostersDAO.RosterValues validate(RosterSaveDTO b, int id) {
        if (b.code() == null || b.code() < 1) throw new BusinessException("Informe o código da escala.");
        String description = b.description() == null ? "" : b.description().trim();
        description = description.substring(0, Math.min(description.length(), DESCRIPTION_MAX));
        if (description.isEmpty()) throw new BusinessException("Informe a descrição da escala (ex.: 12x36, 6x1).");
        if (!DateUtils.isIsoDate(b.start()))
            throw new BusinessException("Informe a data de início do ciclo (o 1º dia da sequência).");
        List<RosterDayInputDTO> days = b.daysOrEmpty();
        if (days.size() < MIN_DAYS) throw new BusinessException("A escala precisa ter pelo menos 2 dias na sequência.");
        if (days.size() > MAX_DAYS) throw new BusinessException("A sequência pode ter no máximo 60 dias.");
        int worked = checkDays(days);
        if (worked == 0) throw new BusinessException("A escala precisa ter pelo menos um dia de trabalho.");
        if (rosters.codeTaken(b.code(), id))
            throw new BusinessException("Já existe outra escala com o código " + b.code() + ".");
        return new RostersDAO.RosterValues(
                b.code(),
                description,
                LocalDate.parse(b.start()),
                worked,
                days.size() - worked,
                b.baseHours() == null ? 0 : b.baseHours(),
                Boolean.TRUE.equals(b.dsr()),
                Boolean.TRUE.equals(b.restDayOff()),
                Boolean.TRUE.equals(b.nightShiftBonus()),
                Boolean.TRUE.equals(b.holidayAsNormalDay()),
                Boolean.TRUE.equals(b.sundayAsNormalDay()),
                Boolean.TRUE.equals(b.absenceOnHoliday()),
                Boolean.TRUE.equals(b.vacationAsNormalDay()),
                Boolean.TRUE.equals(b.compensatedBridge()));
    }

    /** every day is T, F or D; a worked day needs a schedule that exists; returns the worked days */
    private int checkDays(List<RosterDayInputDTO> days) {
        int worked = 0;
        for (int i = 0; i < days.size(); i++) {
            RosterDayInputDTO d = days.get(i);
            String t = d == null ? null : d.type();
            if (!(WORK.equals(t) || DAY_OFF.equals(t) || REST.equals(t)))
                throw new BusinessException("Dia " + (i + 1) + ": escolha Trabalho, Folga ou Descanso.");
            if (WORK.equals(t)) {
                worked++;
                if (workday.schedule(d.scheduleId()) == null)
                    throw new BusinessException("Dia " + (i + 1) + ": escolha o horário de trabalho.");
            }
        }
        return worked;
    }

    /** the sequence sent replaces the roster's sequence; a day off keeps its schedule only when one was sent */
    private void saveDays(int id, List<RosterDayInputDTO> days) {
        rosters.deleteDays(id);
        for (int i = 0; i < days.size(); i++) {
            RosterDayInputDTO d = days.get(i);
            Integer schedule = d.scheduleId() == null || d.scheduleId() == 0 ? null : d.scheduleId();
            rosters.insertDay(i + 1, id, schedule, d.type());
        }
    }
}
