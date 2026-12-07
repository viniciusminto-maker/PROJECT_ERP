package com.projecterp.ponto.services.maintenance;

import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.AMOUNT;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.BOOLEAN;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.CATEGORY;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.FACE;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.MINUTES;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.PERCENT;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.REFERENCE;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.SITUATION;
import static com.projecterp.ponto.services.maintenance.MaintenanceOptions.WORKDAY;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.maintenance.BatchesDAO;
import com.projecterp.ponto.dao.maintenance.MaintenanceDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.maintenance.BatchDTO;
import com.projecterp.ponto.dtos.maintenance.BatchSaveDTO;
import com.projecterp.ponto.dtos.maintenance.IgnoredPersonDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyResultDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceHistoryDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceHistoryDetailDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceOptionDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceOptionsDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenancePersonDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenancePersonFilterDTO;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.maintenance.MaintenanceOptions.Option;
import com.projecterp.ponto.services.personsextra.SituationsService;
import com.projecterp.ponto.services.personsextra.WorkdayService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> General maintenance (as the Saturno "(100727) MANUTENCAO GERAL", "(100729) ROLLBACK MANUTENCAO GERAL",
 * "(100734) AFASTAMENTOS DESLIGAMENTOS MANUTENCAO GERAL" and the lots 01700/01701):
 *  - changes ONE field of many persons at once (Saturno option codes), keeping the previous values under a sequence;
 *  - schedule and roster go into the workday timeline (from a date), with the rules of the registration;
 *  - vacation / leaves / dismissal for many, with the rules of the registration (who fails is listed and left out);
 *  - UNDO puts the previous values back (situations are marked as excluded, nothing is deleted);
 *  - batches = saved groups of persons.
 * Only the caller's companies: persons outside them are refused (403) or left out, as before.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MaintenanceService {
    /** the login kept in the sequence has up to this many characters */
    static final int LOGIN_MAX = 80;

    /** a batch name has up to this many characters */
    static final int BATCH_NAME_MAX = 30;

    /** notes of a situation launched by the maintenance have up to this many characters */
    static final int SITUATION_NOTES_MAX = 50;

    /** the operations log observation has up to this many characters */
    static final int LOG_MAX = 500;

    /** at most this many situation alerts become warnings */
    static final int MAX_WARNINGS = 6;

    private static final Pattern HOURS = Pattern.compile("^(\\d{1,3}):([0-5]\\d)\\z");
    private static final Pattern LEADING_INT = Pattern.compile("^\\s*([+-]?\\d+)");
    private static final Pattern REFERENCE_VALUE = Pattern.compile("([HE]:)?\\d+");
    private static final Pattern WORKDAY_VALUE = Pattern.compile("[HE]:\\d+");

    private final MaintenanceDAO maintenance;
    private final BatchesDAO batches;
    private final AuditDAO audit;
    private final CompanyScopeService scope;
    private final WorkdayService workday;
    private final SituationsService situations;

    /** the apply in progress: sequence, who, the persons, and what came out */
    private record Run(
            Option option,
            int sequence,
            String who,
            List<Integer> people,
            List<IgnoredPersonDTO> ignored,
            List<String> warnings) {}

    public MaintenanceOptionsDTO options() {
        List<MaintenanceOptionDTO> l = MaintenanceOptions.ALL.stream()
                .map(o -> new MaintenanceOptionDTO(o.code(), o.name(), o.type(), o.list()))
                .toList();
        return new MaintenanceOptionsDTO(
                l,
                SituationsService.TYPES.stream()
                        .filter(s -> !s.equals("Desligado"))
                        .toList());
    }

    @Transactional(readOnly = true)
    public List<MaintenancePersonDTO> people(MaintenancePersonFilterDTO f, CredentialsDTO who) {
        var filter = new MaintenanceDAO.PersonFilter(
                f.companyId(),
                f.departmentId(),
                f.jobTitleId(),
                f.costCenterId(),
                f.scheduleId(),
                f.rosterId(),
                f.parameterId(),
                f.status(),
                f.query(),
                f.batchId());
        return maintenance.people(filter, who.companyIds()).stream()
                .map(p -> new MaintenancePersonDTO(
                        p.personId(),
                        p.name(),
                        p.payrollCode(),
                        p.badge(),
                        p.company(),
                        p.department(),
                        p.jobTitle(),
                        p.workday(),
                        p.parameter(),
                        p.dismissed()))
                .toList();
    }

    /* ---------------------------------------------------------------- apply */

    @Transactional
    public MaintenanceApplyResultDTO apply(MaintenanceApplyDTO b, CredentialsDTO who) {
        Option o = MaintenanceOptions.of(b.option());
        if (o == null) throw new BusinessException("Escolha o que alterar.");
        scope.checkPersons(who, b.personIds());
        List<Integer> people = accessible(b.personIds(), who);
        maintenance.lockSequences();
        Run run = new Run(o, maintenance.nextSequence(), login(who), people, new ArrayList<>(), new ArrayList<>());
        int n =
                switch (o.type()) {
                    case REFERENCE -> applyReference(run, b.value(), who);
                    case CATEGORY -> applyCategory(run, b.value());
                    case MINUTES -> applyMinutes(run, b.value());
                    case BOOLEAN, FACE -> applyFlag(run, b.value());
                    case PERCENT, AMOUNT -> applySalary(run, b.value());
                    case WORKDAY -> applyWorkday(run, b);
                    default -> applySituation(run, b);
                };
        log(
                who,
                "MANUTENCAO GERAL " + run.sequence() + ": " + o.name().toUpperCase(Locale.ROOT) + " EM " + n
                        + " COLABORADOR(ES)" + (run.who() != null ? " - " + run.who() : ""));
        return new MaintenanceApplyResultDTO(
                run.sequence(),
                n,
                run.ignored(),
                run.warnings(),
                "Manutenção nº " + run.sequence() + " feita em " + n + " colaborador(es)"
                        + (run.ignored().isEmpty()
                                ? "."
                                : "; " + run.ignored().size() + " ficaram de fora (veja o motivo)."));
    }

    private int applyReference(Run run, String value, CredentialsDTO who) {
        Integer v = leadingInt(value);
        Option o = run.option();
        if (v == null || !maintenance.referenceExists(o.code(), v))
            throw new BusinessException("Escolha o novo valor de \"" + o.name() + "\".");
        if (o.code() == MaintenanceOptions.COMPANY && !who.canReachCompany(v))
            throw new BusinessException("Você não tem acesso a essa empresa.");
        return maintenance.applyReference(o.code(), run.sequence(), v, run.who(), run.people());
    }

    /** 0 monthly, 1 hourly, 2 intern, 3 teacher (Saturno codes) */
    private int applyCategory(Run run, String value) {
        Integer v = leadingInt(value);
        if (v == null || v < 0 || v > MaintenanceOptions.CATEGORIES.size() - 1)
            throw new BusinessException("Escolha o tipo de colaborador.");
        return maintenance.applyCategory(run.option().code(), run.sequence(), v, run.who(), run.people());
    }

    private int applyMinutes(Run run, String value) {
        Matcher m = HOURS.matcher(value == null ? "" : value.trim());
        if (!m.find())
            throw new BusinessException(
                    "Informe " + run.option().name().toLowerCase(Locale.ROOT) + " em horas (HH:MM).");
        int minutes = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        return maintenance.applyMinutes(run.option().code(), run.sequence(), minutes, run.who(), run.people());
    }

    private int applyFlag(Run run, String value) {
        boolean v = value != null && !value.isEmpty() && !"false".equals(value) && !"0".equals(value);
        int n = maintenance.applyFlag(run.option().code(), run.sequence(), v, run.who(), run.people());
        if (FACE.equals(run.option().type()) && n < run.people().size())
            run.warnings()
                    .add((run.people().size() - n)
                            + " colaborador(es) sem a ficha de documentos ficaram de fora (abra o cadastro deles uma"
                            + " vez).");
        return n;
    }

    private int applySalary(Run run, String value) {
        boolean percent = PERCENT.equals(run.option().type());
        BigDecimal v = number(value, percent ? "o percentual" : "o valor");
        if (percent && (v.compareTo(BigDecimal.valueOf(-100)) <= 0 || v.compareTo(BigDecimal.valueOf(1000)) > 0))
            throw new BusinessException("Percentual fora do razoável (entre -99 e 1000).");
        String text = v.stripTrailingZeros().toPlainString();
        return maintenance.applySalary(run.option().code(), run.sequence(), v, percent, text, run.who(), run.people());
    }

    /** the schedule/roster of each person from a date on; a blocked person is left out with the reason */
    private int applyWorkday(Run run, MaintenanceApplyDTO b) {
        boolean schedule = run.option().code() == MaintenanceOptions.SCHEDULE_FROM_DATE;
        String type = schedule ? "H" : "E";
        String since = b.since() == null ? "" : b.since();
        if (!DateUtils.isIsoDate(since))
            throw new BusinessException(
                    "Informe a data a partir de quando vale o novo " + (schedule ? "horário" : "escala") + ".");
        WorkdayService.Reference ref = workday.reference(type, leadingInt(b.value()));
        int n = 0;
        for (Integer pk : run.people()) {
            WorkdayService.ChangeResult r = workday.changeFromDate(pk, ref, since);
            if (!r.saved()) {
                run.ignored().add(new IgnoredPersonDTO(pk, r.name(), String.join(" ", r.blockers())));
                continue;
            }
            maintenance.logWorkday(
                    run.sequence(),
                    pk,
                    run.option().code(),
                    r.previous(),
                    type + ":" + ref.id(),
                    run.who(),
                    LocalDate.parse(since));
            n++;
        }
        run.warnings()
                .add("Recalcule de " + DateUtils.isoToBr(since)
                        + " em diante no Tratamento de ponto (ou em Rotinas › Recálculo) para atualizar os eventos.");
        return n;
    }

    /** vacation/leave (27) or dismissal (26) for each person, with the registration rules */
    private int applySituation(Run run, MaintenanceApplyDTO b) {
        boolean dismissal = run.option().code() == MaintenanceOptions.DISMISSAL;
        String type = dismissal ? "Desligado" : b.type() == null ? "" : b.type();
        if (!dismissal && (type.isEmpty() || "Desligado".equals(type)))
            throw new BusinessException("Escolha o tipo (Férias, Afastado, Aviso Prévio ou Auxílio Maternidade).");
        int justification = b.justificationId() == null ? 0 : b.justificationId();
        String notes = b.notes() == null || b.notes().isEmpty() ? dismissal ? "DESLIGADO" : "" : b.notes();
        notes = notes.substring(0, Math.min(notes.length(), SITUATION_NOTES_MAX));
        int n = 0;
        for (Integer pk : run.people()) {
            SituationsService.ValidSituation s = validSituation(run, pk, type, b);
            if (s == null) continue;
            if (s.dismissal() && situations.hasDismissal(pk)) {
                run.ignored().add(new IgnoredPersonDTO(pk, s.name(), "Já está desligado."));
                continue;
            }
            Integer id = situations.launch(pk, s, justification, notes);
            maintenance.logSituation(
                    run.sequence(),
                    pk,
                    run.option().code(),
                    s.type(),
                    String.valueOf(id),
                    s.dismissal() ? null : LocalDate.parse(s.start()),
                    LocalDate.parse(s.end()),
                    run.who());
            for (String a : s.alerts())
                if (!run.warnings()
                                .contains(
                                        a.replaceAll("\\d{2}/\\d{2}/\\d{4}", "").trim())
                        && run.warnings().size() < MAX_WARNINGS) run.warnings().add(s.name() + ": " + a);
            n++;
        }
        if (n > 0)
            run.warnings()
                    .add("Recalcule o período no Tratamento de ponto (ou em Rotinas › Recálculo) para atualizar os"
                            + " eventos.");
        return n;
    }

    /** wrong dates stop everything (they are the same for all); the rest (overlap, admission) leaves the person out */
    private SituationsService.ValidSituation validSituation(Run run, int pk, String type, MaintenanceApplyDTO b) {
        try {
            return situations.validate(pk, type, b.start(), b.end(), 0);
        } catch (ApiErrorException e) {
            String m = e.getMessage();
            if (SituationsService.INVALID_REQUEST.equals(e.getCode())) throw e;
            String name = situations.personName(pk);
            run.ignored().add(new IgnoredPersonDTO(pk, name == null ? "" : name, m));
            return null;
        }
    }

    /* ---------------------------------------------------------------- undo */

    @Transactional
    public MessageDTO undo(int sequence, CredentialsDTO who) {
        if (who.companyIds() != null && maintenance.hasPersonOutside(sequence, who.companyIds()))
            throw new BusinessException("Essa manutenção inclui colaboradores de empresas que você não acessa.");
        List<MaintenanceDAO.SequenceRow> rows = maintenance.sequenceRows(sequence);
        if (rows.isEmpty()) throw new NotFoundException("Manutenção não encontrada.");
        if (rows.get(0).reverted()) throw new BusinessException("Essa manutenção já foi desfeita.");
        Option o = MaintenanceOptions.of(rows.get(0).option());
        if (o == null) throw new BusinessException("Essa manutenção é de uma opção que o PROJECT_ERP não desfaz.");
        // as the Saturno: only on top of what is in force; a LATER maintenance on the same field must be undone first
        Integer later = maintenance.laterOnSameField(sequence);
        if (later != null)
            throw new BusinessException(
                    "A manutenção nº " + later + " mexeu depois no mesmo campo dessas pessoas: desfaça ela primeiro.");
        int n =
                switch (o.type()) {
                    case REFERENCE -> maintenance.undoReference(o.code(), sequence);
                    case CATEGORY -> maintenance.undoCategory(sequence);
                    case MINUTES -> maintenance.undoMinutes(o.code(), sequence);
                    case BOOLEAN, FACE -> maintenance.undoFlag(o.code(), sequence);
                    case PERCENT, AMOUNT -> maintenance.undoSalary(sequence);
                    case WORKDAY -> undoWorkday(rows);
                    default -> undoSituations(o, rows);
                };
        maintenance.markReverted(sequence, login(who));
        log(
                who,
                "MANUTENCAO GERAL " + sequence + " DESFEITA: " + o.name().toUpperCase(Locale.ROOT) + " EM " + n
                        + " COLABORADOR(ES)");
        return new MessageDTO("Manutenção nº " + sequence + " desfeita (" + n
                + " colaborador(es)). Recalcule o período se ela mexia em jornada, situação ou parâmetro.");
    }

    /** the previous schedule/roster back from the same date (the timeline keeps both validities) */
    private int undoWorkday(List<MaintenanceDAO.SequenceRow> rows) {
        int n = 0;
        for (MaintenanceDAO.SequenceRow l : rows) {
            String from = l.from() == null ? "" : l.from();
            if (!WORKDAY_VALUE.matcher(from).matches() || l.since() == null) continue;
            WorkdayService.Reference ref;
            try {
                ref = workday.reference(from.substring(0, 1), Integer.valueOf(from.substring(2)));
            } catch (BusinessException e) {
                continue; // the previous schedule/roster no longer exists
            }
            if (workday.changeFromDate(l.personId(), ref, DateUtils.iso(l.since()))
                    .saved()) n++;
        }
        return n;
    }

    /** the situations launched are marked as excluded; a dismissal undone makes the person active again */
    private int undoSituations(Option o, List<MaintenanceDAO.SequenceRow> rows) {
        int n = 0;
        for (MaintenanceDAO.SequenceRow l : rows) {
            Integer id = leadingInt(l.to());
            if (id == null) continue;
            n += situations.exclude(id, l.personId(), o.code() == MaintenanceOptions.DISMISSAL);
        }
        return n;
    }

    /* ---------------------------------------------------------------- history */

    @Transactional(readOnly = true)
    public List<MaintenanceHistoryDTO> history() {
        List<MaintenanceHistoryDTO> l = new ArrayList<>();
        for (MaintenanceDAO.HistoryRow x : maintenance.history()) {
            Option o = MaintenanceOptions.of(x.option());
            String to = describe(o, x);
            if (x.since() != null) to += " (a partir de " + DateUtils.br(x.since()) + ")";
            l.add(new MaintenanceHistoryDTO(
                    x.sequence(),
                    o == null ? "Opção " + x.option() : o.name(),
                    x.personCount(),
                    x.when(),
                    x.who(),
                    to,
                    x.reverted(),
                    x.revertedAt(),
                    o != null && !x.reverted()));
        }
        return l;
    }

    /** the new value as the screen shows it: "code – description", HH:MM, Sim/Não, %, category, situation */
    private String describe(Option o, MaintenanceDAO.HistoryRow x) {
        String to = x.to() == null ? "" : x.to();
        if (o == null) return to;
        return switch (o.type()) {
            case REFERENCE, WORKDAY -> {
                if (!REFERENCE_VALUE.matcher(to).matches()) yield to;
                MaintenanceDAO.ReferenceText d = maintenance.describe(
                        o.code(), to.startsWith("E:"), Integer.parseInt(to.replaceAll("^[HE]:", "")));
                yield d == null ? to : codeText(d.code()) + " – " + d.description();
            }
            case MINUTES -> {
                if (!to.matches("\\d+")) yield to;
                int m = Integer.parseInt(to);
                yield String.format("%02d:%02d", m / 60, m % 60);
            }
            case BOOLEAN, FACE -> "true".equals(to) ? "Sim" : "Não";
            case PERCENT -> to + "%";
            case CATEGORY -> to.matches("[0-3]") ? MaintenanceOptions.CATEGORIES.get(Integer.parseInt(to)) : to;
            case SITUATION ->
                o.code() == MaintenanceOptions.DISMISSAL
                        ? "Desligado em " + DateUtils.isoToBr(DateUtils.iso(x.end()))
                        : (x.situationType() == null ? "" : x.situationType()) + " de "
                                + DateUtils.isoToBr(DateUtils.iso(x.start())) + " a "
                                + DateUtils.isoToBr(DateUtils.iso(x.end()));
            default -> to;
        };
    }

    /** a code as a number ("001" -> "1"), as the screen showed it */
    static String codeText(String code) {
        if (code == null || code.isBlank()) return "0";
        try {
            return new BigDecimal(code.trim()).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return "NaN";
        }
    }

    @Transactional(readOnly = true)
    public List<MaintenanceHistoryDetailDTO> historyDetail(int sequence, CredentialsDTO who) {
        return maintenance.historyDetail(sequence, who.companyIds()).stream()
                .map(r -> new MaintenanceHistoryDetailDTO(r.name(), r.payrollCode(), r.from(), r.to()))
                .toList();
    }

    /* ---------------------------------------------------------------- batches */

    @Transactional(readOnly = true)
    public List<BatchDTO> batches() {
        return batches.list().stream()
                .map(b -> new BatchDTO(b.id(), b.name(), b.who(), b.personCount()))
                .toList();
    }

    /** a batch with the same name (case-insensitive) is replaced by the persons marked now */
    @Transactional
    public SaveResultDTO saveBatch(BatchSaveDTO body, CredentialsDTO who) {
        String name = body.name().trim();
        name = name.substring(0, Math.min(name.length(), BATCH_NAME_MAX));
        scope.checkPersons(who, body.personIds());
        List<Integer> people = accessible(body.personIds(), who);
        Integer id = batches.idByName(name);
        if (id == null) id = batches.insert(name, login(who));
        else batches.touch(id, login(who));
        batches.replacePeople(id, people);
        return new SaveResultDTO(id, "Lote \"" + name + "\" salvo.");
    }

    @Transactional
    public MessageDTO deleteBatch(int id, CredentialsDTO who) {
        batches.delete(id);
        log.info("Maintenance batch {} deleted by {}", id, who.login());
        return new MessageDTO("Lote excluído (os colaboradores não mudam).");
    }

    /* ---------------------------------------------------------------- steps */

    /** only the persons the caller may see (not deleted, in the caller's companies) */
    private List<Integer> accessible(List<Integer> personIds, CredentialsDTO who) {
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        for (Integer id : personIds) if (id != null) ids.add(id);
        if (ids.isEmpty()) throw new BusinessException("Marque pelo menos um colaborador.");
        List<Integer> ok = maintenance.accessible(ids, who.companyIds());
        if (ok.isEmpty()) throw new BusinessException("Nenhum dos colaboradores marcados está disponível para você.");
        return ok;
    }

    private void log(CredentialsDTO who, String observation) {
        audit.log(who, "U", "HS_TB_01170", observation.substring(0, Math.min(observation.length(), LOG_MAX)));
    }

    static String login(CredentialsDTO who) {
        String s = who.login() == null ? "" : who.login();
        s = s.substring(0, Math.min(s.length(), LOGIN_MAX));
        return s.isEmpty() ? null : s;
    }

    /** the integer at the start of the text ("12", " 7x" -> 7); null when there is none */
    static Integer leadingInt(String value) {
        if (value == null) return null;
        Matcher m = LEADING_INT.matcher(value);
        if (!m.find()) return null;
        try {
            return Integer.valueOf(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** a number typed in Brazilian format ("1.234,56") or plain */
    static BigDecimal number(String value, String caption) {
        String s = value == null ? "" : value.trim().replace(".", "").replace(',', '.');
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw new BusinessException("Informe " + caption + " (número).");
        }
    }
}
