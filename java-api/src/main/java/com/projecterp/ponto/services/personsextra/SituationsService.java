package com.projecterp.ponto.services.personsextra;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.personsextra.SituationsDAO;
import com.projecterp.ponto.dtos.personsextra.AlertsMessageDTO;
import com.projecterp.ponto.dtos.personsextra.SituationDTO;
import com.projecterp.ponto.dtos.personsextra.SituationSaveDTO;
import com.projecterp.ponto.dtos.personsextra.SituationsDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Vacation, leaves and dismissal of a person (Persons -> person -> situations): list, launch, change and exclude, with
 * the same checks as before (dates, admission, overlap, closed period) and the dismissal flag of the person kept in line.
 * validate/launch are also used by the general maintenance for many persons. The company scope of the person is checked
 * here (the Spring filter only checks ?companyId=).
 */
@Service
@RequiredArgsConstructor
public class SituationsService {
    /** the stored situation types (Saturno values, shown as they are) */
    public static final List<String> TYPES =
            List.of("Férias", "Afastado", "Auxilio Maternidade", "Aviso Prévio", SituationsDAO.DISMISSED);

    /** vacation above this many days gets an alert */
    static final int VACATION_ALERT_DAYS = 30;

    /** notes are kept with up to this many characters */
    static final int NOTES_MAX = 200;

    private final SituationsDAO situations;
    private final AuditDAO audit;
    private final CompanyScopeService scope;

    /** a situation already checked: type, dismissal, dates "yyyy-mm-dd" (start null for a dismissal), name, alerts */
    public record ValidSituation(
            String type, boolean dismissal, String start, String end, String name, List<String> alerts) {}

    @Transactional(readOnly = true)
    public SituationsDTO list(int personId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        List<SituationDTO> items = new ArrayList<>();
        for (SituationsDAO.SituationListRow x : situations.list(personId))
            items.add(new SituationDTO(
                    x.id(),
                    x.type(),
                    DateUtils.iso(x.start()),
                    DateUtils.iso(x.end()),
                    x.justificationId(),
                    x.justification(),
                    x.notes(),
                    x.start() != null && x.end() != null
                            ? DateUtils.daysBetween(
                                            x.start().toLocalDate(), x.end().toLocalDate())
                                    + 1
                            : null));
        return new SituationsDTO(TYPES, items);
    }

    @Transactional
    public AlertsMessageDTO create(int personId, SituationSaveDTO body, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        ValidSituation s = validate(personId, body.type(), body.start(), body.end(), 0);
        launch(personId, s, justification(body.justificationId()), notes(body.notes(), NOTES_MAX));
        audit.log(
                who,
                "I",
                "HS_TB_01170",
                upper(s.type()) + " " + nullToEmpty(s.start()) + " A " + s.end() + " - " + s.name());
        return new AlertsMessageDTO(s.alerts(), s.type() + " lançado(a). " + recalculateFrom(s.start(), s.end()));
    }

    @Transactional
    public AlertsMessageDTO update(int personId, int id, SituationSaveDTO body, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        SituationsDAO.SituationRow before = situations.find(id, personId);
        if (before == null) throw new NotFoundException("Lançamento não encontrado (atualize a tela).");
        ValidSituation s = validate(personId, body.type(), body.start(), body.end(), id);
        situations.update(
                id,
                s.type(),
                DateUtils.parseIsoOrNull(s.start()),
                DateUtils.parseIsoOrNull(s.end()),
                justification(body.justificationId()),
                notes(body.notes(), NOTES_MAX));
        situations.setDismissed(personId, situations.hasDismissal(personId)); // the flag follows the dismissals
        String beforeStart = DateUtils.iso(before.start());
        String beforeEnd = DateUtils.iso(before.end());
        // the lowest date between before and after is where to recalculate from
        String lowest = Stream.of(beforeStart, beforeEnd, s.start(), s.end())
                .filter(x -> x != null && !x.isEmpty())
                .sorted()
                .findFirst()
                .orElse(null);
        audit.log(
                who,
                "U",
                "HS_TB_01170",
                upper(before.type()) + " " + nullToEmpty(beforeStart) + " A " + beforeEnd + " -> " + upper(s.type())
                        + " " + nullToEmpty(s.start()) + " A " + s.end() + " - " + s.name());
        return new AlertsMessageDTO(s.alerts(), s.type() + " alterado(a). " + recalculateFrom(lowest, s.end()));
    }

    @Transactional
    public AlertsMessageDTO delete(int personId, int id, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        SituationsDAO.SituationRow s = situations.find(id, personId);
        if (s == null) throw new NotFoundException("Lançamento não encontrado (atualize a tela).");
        situations.exclude(id, personId);
        boolean dismissal = SituationsDAO.DISMISSED.equals(s.type());
        if (dismissal && !situations.hasDismissal(personId)) situations.setDismissed(personId, false);
        audit.log(
                who, "D", "HS_TB_01170", "EXCLUIDO " + upper(s.type()) + " (ID " + id + ") - FUNCIONARIO " + personId);
        String start = DateUtils.iso(s.start());
        String from = start != null && !start.isEmpty() ? start : DateUtils.iso(s.end());
        String periodStart = DateUtils.iso(s.openPeriodStart());
        List<String> alerts = periodStart != null && from != null && from.compareTo(periodStart) < 0
                ? List.of("O lançamento estava em período já fechado: reabra o período e feche de novo.")
                : List.of();
        return new AlertsMessageDTO(
                alerts,
                s.type() + " excluído(a)." + (dismissal ? " O colaborador volta a ficar ativo." : "") + " Recalcule de "
                        + DateUtils.isoToBr(from) + " em diante no Tratamento de ponto.");
    }

    /* ---------------------------------------------------------------- shared with the general maintenance */

    /**
     * the situation rules for one person; excludeId = the situation being changed (0 = new). Not @Transactional on
     * purpose: it runs inside the caller's transaction, and the general maintenance catches its refusals per person (a
     * refusal crossing a transactional proxy would mark the whole maintenance for rollback).
     */
    /**
     * code of a refusal caused by the REQUEST itself (type or dates), the same for every person: the general maintenance
     * stops everything on it instead of leaving each person out
     */
    public static final String INVALID_REQUEST = "SITUATION_REQUEST_INVALID";

    public ValidSituation validate(int personId, String type0, String start0, String end0, int excludeId) {
        String type = TYPES.stream().filter(t -> t.equals(type0)).findFirst().orElse(null);
        if (type == null) throw new BusinessException("Escolha o tipo (Férias, Afastado, ...).", INVALID_REQUEST);
        boolean dismissal = type.equals(SituationsDAO.DISMISSED);
        String start = dismissal ? null : nullToEmpty(start0);
        String end = nullToEmpty(end0);
        checkDates(dismissal, start, end);
        SituationsDAO.SituationPersonRow p = situations.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        String startOrEnd = start != null && !start.isEmpty() ? start : end;
        String admission = DateUtils.iso(p.admission());
        if (admission != null && startOrEnd.compareTo(admission) < 0)
            throw new BusinessException(
                    "A data não pode ser anterior à admissão (" + DateUtils.isoToBr(admission) + ").");
        List<String> alerts = new ArrayList<>();
        if (!dismissal) checkPeriod(personId, type, start, end, excludeId, alerts);
        String periodStart = DateUtils.iso(p.openPeriodStart());
        if (periodStart != null && startOrEnd.compareTo(periodStart) < 0)
            alerts.add("Atinge período já fechado (o período aberto começa em " + DateUtils.isoToBr(periodStart)
                    + "): reabra o período e feche de novo para os eventos saírem certos.");
        return new ValidSituation(type, dismissal, start, end, p.name(), alerts);
    }

    /** the situation saved for the person (a dismissal also flags the person); returns its id */
    @Transactional
    public Integer launch(int personId, ValidSituation s, int justificationId, String notes) {
        Integer id = situations.insert(
                personId,
                s.type(),
                s.dismissal() ? null : DateUtils.parseIsoOrNull(s.start()),
                DateUtils.parseIsoOrNull(s.end()),
                justificationId,
                notes);
        if (s.dismissal()) situations.setDismissed(personId, true);
        return id;
    }

    /** the dismissal flag back off when the person has no dismissal left */
    @Transactional
    public int exclude(int id, int personId, boolean dismissal) {
        int n = situations.exclude(id, personId);
        if (dismissal && !situations.hasDismissal(personId)) situations.setDismissed(personId, false);
        return n;
    }

    @Transactional(readOnly = true)
    public boolean hasDismissal(int personId) {
        return situations.hasDismissal(personId);
    }

    @Transactional(readOnly = true)
    public String personName(int personId) {
        return situations.personName(personId);
    }

    /* ---------------------------------------------------------------- steps */

    private static void checkDates(boolean dismissal, String start, String end) {
        if (!dismissal && !DateUtils.isIsoDate(start))
            throw new BusinessException("Informe a data inicial.", INVALID_REQUEST);
        if (!DateUtils.isIsoDate(end))
            throw new BusinessException(
                    dismissal ? "Informe a data do desligamento." : "Informe a data final (retorno previsto).",
                    INVALID_REQUEST);
        if (start != null && !start.isEmpty() && start.compareTo(end) > 0)
            throw new BusinessException("A data inicial não pode ser maior que a final.", INVALID_REQUEST);
    }

    /** no overlap with another situation; alerts for a dismissal before the end and a long vacation */
    private void checkPeriod(int personId, String type, String start, String end, int excludeId, List<String> alerts) {
        SituationsDAO.SituationRow clash =
                situations.clash(personId, DateUtils.parseIsoOrNull(start), DateUtils.parseIsoOrNull(end), excludeId);
        if (clash != null)
            throw new BusinessException("Esse período se sobrepõe a " + clash.type() + " de "
                    + DateUtils.isoToBr(DateUtils.iso(clash.start())) + " a "
                    + DateUtils.isoToBr(DateUtils.iso(clash.end())) + ".");
        LocalDateTime dismissed = situations.firstDismissal(personId, excludeId);
        if (dismissed != null && DateUtils.iso(dismissed).compareTo(end) < 0)
            alerts.add("O colaborador foi desligado em " + DateUtils.isoToBr(DateUtils.iso(dismissed))
                    + ", antes do fim deste período.");
        long days = DateUtils.daysBetween(DateUtils.parseIsoOrNull(start), DateUtils.parseIsoOrNull(end)) + 1;
        if (type.equals("Férias") && days > VACATION_ALERT_DAYS)
            alerts.add("Férias de " + days + " dias (acima de " + VACATION_ALERT_DAYS + ").");
    }

    private String recalculateFrom(String start, String end) {
        return "Recalcule de " + DateUtils.isoToBr(start != null && !start.isEmpty() ? start : end)
                + " em diante no Tratamento de ponto para atualizar os eventos.";
    }

    static int justification(Integer id) {
        return id == null ? 0 : id;
    }

    static String notes(String notes, int max) {
        String n = nullToEmpty(notes);
        return n.substring(0, Math.min(n.length(), max));
    }

    private static String nullToEmpty(String s) {
        return Objects.requireNonNullElse(s, "");
    }

    private static String upper(String s) {
        return nullToEmpty(s).toUpperCase(Locale.ROOT);
    }
}
