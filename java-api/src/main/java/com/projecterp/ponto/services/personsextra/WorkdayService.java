package com.projecterp.ponto.services.personsextra;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.personsextra.WorkdayDAO;
import com.projecterp.ponto.dtos.personsextra.AlertsMessageDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayConfirmationDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayCurrentDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayPreviewDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayValidityDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConfirmationRequiredException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.personsextra.WorkdayTimeline.Entry;
import com.projecterp.ponto.services.personsextra.WorkdayTimeline.Resolution;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The workday of a person (schedule or roster) with its timeline: read it, include/edit/delete a validity (adjustments
 * need confirmation) and keep the person's current schedule/roster in line with the validity of today. The timeline
 * rules are in WorkdayTimeline; the general maintenance changes the workday of many persons with the same rules
 * (changeFrom). The company scope of the person is checked here (the Spring filter only checks ?companyId=).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkdayService {
    /** the stored description of a validity has up to 100 characters */
    static final int DESCRIPTION_MAX = 100;

    private final WorkdayDAO workday;
    private final AuditDAO audit;
    private final CompanyScopeService scope;

    /** a schedule or roster chosen for a validity */
    public record Reference(String type, Integer id, String description) {}

    /** the result of a change from a date (general maintenance): saved, or the blockers of the person */
    public record ChangeResult(boolean saved, String name, String previous, List<String> blockers) {}

    @Transactional(readOnly = true)
    public WorkdayDTO get(int personId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        WorkdayDAO.WorkdayPersonRow p = workday.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        List<WorkdayDAO.HistoryRow> rows = workday.history(personId);
        WorkdayTimeline.Context ctx = context(p, rows);
        List<WorkdayValidityDTO> history = new ArrayList<>();
        for (WorkdayDAO.HistoryRow h : rows.reversed())
            history.add(new WorkdayValidityDTO(
                    h.id(),
                    h.type(),
                    h.referenceId(),
                    h.description(),
                    DateUtils.iso(h.start()),
                    DateUtils.iso(h.end()),
                    h.code()));
        boolean roster = present(p.rosterId());
        WorkdayCurrentDTO current = roster
                ? new WorkdayCurrentDTO(WorkdayTimeline.ROSTER, p.rosterDescription(), p.rosterCode())
                : new WorkdayCurrentDTO(WorkdayTimeline.SCHEDULE, p.scheduleDescription(), p.scheduleCode());
        return new WorkdayDTO(
                roster ? WorkdayTimeline.ROSTER : WorkdayTimeline.SCHEDULE,
                p.scheduleId(),
                roster ? p.rosterId() : null,
                ctx.admission(),
                ctx.periodStart(),
                current,
                history,
                WorkdayTimeline.historyAlerts(ctx, DateUtils.today()));
    }

    /** includes (id null) or edits a validity; adjustments without confirm answer 409 CONFIRMATION_REQUIRED */
    @Transactional
    public WorkdaySaveResultDTO save(int personId, Integer id, WorkdaySaveDTO body, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        String type = body.roster() ? WorkdayTimeline.ROSTER : WorkdayTimeline.SCHEDULE;
        String start = body.start() == null ? "" : body.start();
        String end = body.end() == null || body.end().isEmpty() ? null : body.end();
        if (!DateUtils.isIsoDate(start)) throw new BusinessException("Informe a data inicial da vigência.");
        if (end != null && !DateUtils.isIsoDate(end)) throw new BusinessException("Data final inválida.");
        WorkdayTimeline.Context ctx = context(personId);
        Reference ref = reference(type, type.equals(WorkdayTimeline.SCHEDULE) ? body.scheduleId() : body.rosterId());
        if (id != null && ctx.history().stream().noneMatch(h -> Objects.equals(h.id, id)))
            throw new NotFoundException("Vigência não encontrada (atualize a tela).");
        Resolution r = WorkdayTimeline.resolve(ctx, id, new Entry(null, type, ref.id(), ref.description(), start, end));
        if (id != null) r.alerts().removeIf(a -> a.startsWith("Excluída:"));
        if (!r.blockers().isEmpty()) throw new BusinessException(String.join(" ", r.blockers()));
        if (!r.alerts().isEmpty() && !Boolean.TRUE.equals(body.confirm()))
            throw confirmation("Confira os ajustes no histórico antes de gravar.", r);
        saveTimeline(personId, ctx, r);
        audit.log(
                who,
                id != null ? "U" : "I",
                "HS_TB_01170",
                "JORNADA " + (id != null ? "EDITADA" : "INCLUIDA") + ": "
                        + (type.equals(WorkdayTimeline.SCHEDULE) ? "HORARIO" : "ESCALA") + " " + ref.description()
                        + " DE " + start + " " + (end != null ? "A " + end : "EM DIANTE") + " - FUNCIONARIO "
                        + personId);
        return new WorkdaySaveResultDTO(
                r.alerts(),
                preview(r),
                (id != null ? "Vigência alterada" : "Vigência incluída") + ": "
                        + (type.equals(WorkdayTimeline.SCHEDULE) ? "horário" : "escala") + " \"" + ref.description()
                        + "\" de " + DateUtils.isoToBr(start)
                        + (end != null ? " a " + DateUtils.isoToBr(end) : " em diante")
                        + ". Recalcule a partir de " + DateUtils.isoToBr(r.lowest()) + " no Tratamento de ponto.");
    }

    /** a change "from a date" (used when the schedule changes in the registration): confirmed on its own, open end */
    @Transactional
    public WorkdaySaveResultDTO changeFrom(int personId, WorkdaySaveDTO body, CredentialsDTO who) {
        WorkdaySaveDTO confirmed =
                new WorkdaySaveDTO(body.type(), body.scheduleId(), body.rosterId(), body.start(), null, Boolean.TRUE);
        return save(personId, null, confirmed, who);
    }

    /** deletes a validity; without confirm answers 409 CONFIRMATION_REQUIRED with how the timeline becomes */
    @Transactional
    public AlertsMessageDTO delete(int personId, int id, boolean confirm, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        WorkdayTimeline.Context ctx = context(personId);
        Resolution r = WorkdayTimeline.resolve(ctx, id, null);
        if (!confirm) throw confirmation("Confira como o histórico fica antes de excluir.", r);
        saveTimeline(personId, ctx, r);
        audit.log(who, "D", "HS_TB_01170", "JORNADA EXCLUIDA (ID " + id + ") - FUNCIONARIO " + personId);
        return new AlertsMessageDTO(
                r.alerts(),
                "Vigência excluída. Recalcule a partir de " + DateUtils.isoToBr(r.lowest())
                        + " no Tratamento de ponto.");
    }

    /* ---------------------------------------------------------------- general maintenance */

    /**
     * the schedule (H) or roster (E) to put; 422 when it does not exist (or is deleted). Not @Transactional on purpose:
     * it runs in the caller's transaction and the undo of a maintenance skips a refused one (see SituationsService).
     */
    public Reference reference(String type, Integer id) {
        if (WorkdayTimeline.SCHEDULE.equals(type)) {
            WorkdayDAO.ReferenceRow h = workday.schedule(id);
            if (h == null) throw new BusinessException("Escolha um horário válido.");
            return new Reference(type, h.id(), h.description());
        }
        WorkdayDAO.ReferenceRow e = workday.roster(id);
        if (e == null) throw new BusinessException("Escolha uma escala válida.");
        return new Reference(type, e.id(), e.description());
    }

    /**
     * the workday of one person from a date on (open end), confirmed; blocked persons are not changed. previous =
     * "E:id"/"H:id" of the schedule/roster before (null when none), for the undo.
     */
    @Transactional
    public ChangeResult changeFromDate(int personId, Reference ref, String since) {
        WorkdayTimeline.Context ctx = context(personId);
        Resolution r = WorkdayTimeline.resolve(
                ctx, null, new Entry(null, ref.type(), ref.id(), ref.description(), since, null));
        if (!r.blockers().isEmpty()) return new ChangeResult(false, ctx.name(), null, r.blockers());
        String previous = present(ctx.rosterId())
                ? WorkdayTimeline.ROSTER + ":" + ctx.rosterId()
                : present(ctx.scheduleId()) ? WorkdayTimeline.SCHEDULE + ":" + ctx.scheduleId() : null;
        saveTimeline(personId, ctx, r);
        return new ChangeResult(true, ctx.name(), previous, List.of());
    }

    /* ---------------------------------------------------------------- steps */

    private WorkdayTimeline.Context context(int personId) {
        WorkdayDAO.WorkdayPersonRow p = workday.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        return context(p, workday.history(personId));
    }

    private static WorkdayTimeline.Context context(WorkdayDAO.WorkdayPersonRow p, List<WorkdayDAO.HistoryRow> rows) {
        List<Entry> hist = new ArrayList<>();
        for (WorkdayDAO.HistoryRow h : rows)
            hist.add(new Entry(
                    h.id(),
                    h.type(),
                    h.referenceId(),
                    h.description(),
                    DateUtils.iso(h.start()),
                    DateUtils.iso(h.end())));
        return new WorkdayTimeline.Context(
                p.scheduleId(),
                p.rosterId(),
                p.scheduleDescription(),
                p.rosterDescription(),
                p.name(),
                hist,
                DateUtils.iso(p.admission()),
                DateUtils.iso(p.openPeriodStart()));
    }

    /** writes the resolved timeline (keeps the ids that did not change) and the person's schedule/roster of today */
    private void saveTimeline(int personId, WorkdayTimeline.Context ctx, Resolution r) {
        Map<Integer, Entry> old = new LinkedHashMap<>();
        for (Entry h : ctx.history()) old.put(h.id, h);
        Set<Integer> kept = new HashSet<>();
        for (Entry h : r.entries()) {
            String end = WorkdayTimeline.OPEN_END.equals(h.end) ? null : h.end;
            String desc = h.description == null
                    ? ""
                    : h.description.substring(0, Math.min(h.description.length(), DESCRIPTION_MAX));
            Entry a = h.id == null ? null : old.get(h.id);
            if (a != null) {
                kept.add(h.id);
                if (!Objects.equals(a.start, h.start)
                        || !Objects.equals(a.end, end)
                        || !Objects.equals(a.ref, h.ref)
                        || !Objects.equals(a.type, h.type))
                    workday.updateHistory(
                            h.id, LocalDate.parse(h.start), DateUtils.parseIsoOrNull(end), h.type, h.ref, desc);
            } else
                workday.insertHistory(
                        h.type, personId, h.ref, desc, LocalDate.parse(h.start), DateUtils.parseIsoOrNull(end));
        }
        for (Integer id : old.keySet()) if (!kept.contains(id)) workday.deleteHistory(id);
        Entry today = WorkdayTimeline.current(r.entries(), DateUtils.today());
        if (today == null) return;
        if (WorkdayTimeline.SCHEDULE.equals(today.type)) workday.setSchedule(today.ref, personId);
        else workday.setRoster(today.ref, personId);
    }

    private static ConfirmationRequiredException confirmation(String message, Resolution r) {
        return new ConfirmationRequiredException(message, new WorkdayConfirmationDTO(r.alerts(), preview(r)));
    }

    private static List<WorkdayPreviewDTO> preview(Resolution r) {
        List<WorkdayPreviewDTO> l = new ArrayList<>();
        for (Entry h : r.entries())
            l.add(new WorkdayPreviewDTO(
                    h.type,
                    h.description,
                    h.start,
                    WorkdayTimeline.OPEN_END.equals(h.end) ? null : h.end,
                    !present(h.id)));
        return l;
    }

    private static boolean present(Integer v) {
        return v != null && v != 0;
    }
}
