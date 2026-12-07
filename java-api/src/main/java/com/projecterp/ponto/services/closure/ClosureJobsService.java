package com.projecterp.ponto.services.closure;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.closure.ClosureDAO;
import com.projecterp.ponto.dtos.closure.AutoClosureResultDTO;
import com.projecterp.ponto.dtos.closure.ClosureCloseDTO;
import com.projecterp.ponto.dtos.closure.ClosureCompaniesDTO;
import com.projecterp.ponto.dtos.closure.ClosureHistoryDTO;
import com.projecterp.ponto.dtos.closure.ClosureJobDTO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.PeriodChangeDTO;
import com.projecterp.ponto.dtos.closure.PeriodResultDTO;
import com.projecterp.ponto.dtos.closure.PublicationResultDTO;
import com.projecterp.ponto.dtos.closure.SkipDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.enums.ClosureJobType;
import com.projecterp.ponto.enums.SettleMode;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.ClosureRules;
import com.projecterp.ponto.model.ClosureRules.Chosen;
import com.projecterp.ponto.model.ClosureRules.Gap;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The closure operations that run in BACKGROUND (ClosureJobs, in memory) and the ones that move the open period:
 * situation of the companies, job, close (with the publication to sign), change the period, reopen a closed period, go
 * back to the open period and the automatic summary at login. Each employee is processed in his own transaction
 * (ClosureEmployeeProcessor): an error does not stop the others.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClosureJobsService {
    /** the automatic summary runs at most once in this interval per tenant */
    static final long AUTO_INTERVAL_MS = 4L * 3600 * 1000;

    /** at most this many attachments are published with a closure */
    static final int MAX_ATTACHMENTS = 10;

    /** at most this many publication errors are written in the message */
    static final int MAX_ERRORS_IN_MESSAGE = 3;

    static final String JOB_NOT_FOUND = "Processamento não encontrado (o servidor pode ter reiniciado).";
    static final String BUSY = "Há um processamento em andamento para esta empresa. Aguarde terminar.";

    /** last automatic summary per tenant (epoch ms), in memory as before */
    private final Map<String, Long> lastAuto = new ConcurrentHashMap<>();

    private final ClosureService closureService;
    private final ClosureDAO closure;
    private final CalculationRoutinesDAO engine;
    private final ClosureJobs jobs;
    private final ClosureEmployeeProcessor processor;
    private final ClosurePublisher publisher;

    /* ------------------------------------------------------------------ companies and job */

    @Transactional(readOnly = true)
    public ClosureCompaniesDTO companies(CredentialsDTO who) {
        boolean engineOk = engine.routineExists(CalculationRoutinesDAO.COMPUTE);
        List<ClosureDAO.LogRow> log = closure.closureLog();
        LocalDate today = DateUtils.todayDate();
        List<ClosureCompaniesDTO.Company> items = new ArrayList<>();
        for (ClosureDAO.CompanyRow r : closure.companies(who.companyIds())) {
            CompanyRefDTO c = r.company();
            items.add(companyItem(c, r.activeEmployees(), ClosureService.closureLog(c, log), today, who));
        }
        return new ClosureCompaniesDTO(engineOk, today, items);
    }

    private ClosureCompaniesDTO.Company companyItem(
            CompanyRefDTO c, long people, List<ClosureRules.LogEntry> log, LocalDate today, CredentialsDTO who) {
        boolean hasPeriod = c.start() != null && c.end() != null;
        Period nat = hasPeriod ? ClosureRules.natural(c.start(), c.end(), log) : null;
        return new ClosureCompaniesDTO.Company(
                c.id(),
                c.code(),
                c.name(),
                c.start(),
                c.end(),
                people,
                hasPeriod && c.end().isBefore(today),
                hasPeriod ? period(PeriodRules.shift(c.start(), c.end(), 1)) : null,
                hasPeriod ? period(PeriodRules.shift(c.start(), c.end(), -1)) : null,
                nat == null ? null : period(nat),
                hasPeriod && c.start().isBefore(nat.start()),
                jobs.latest(who.tenant(), c.id()));
    }

    /** the job of the tenant and of the caller's companies; 404 when not found */
    public ClosureJobDTO job(String id, CredentialsDTO who) {
        ClosureJobDTO j = jobs.find(id, who);
        if (j == null) throw new NotFoundException(JOB_NOT_FOUND);
        return j;
    }

    /* ------------------------------------------------------------------ close */

    /** what the close job needs, decided before it starts */
    private record ClosePlan(
            CompanyRefDTO company,
            Chosen chosen,
            Period next,
            boolean engine,
            SettleMode settle,
            boolean publish,
            boolean timeCard,
            List<ClosureCloseDTO.Attachment> attachments) {}

    /** validates and starts the close job: every employee, then the new open period, then the publication */
    public ClosureJobDTO close(ClosureCloseDTO body, CredentialsDTO who) {
        ClosePlan plan = planClose(body, who);
        return jobs.start(ClosureJobType.CLOSE, plan.company().id(), who, job -> runClose(plan, job, who));
    }

    private ClosePlan planClose(ClosureCloseDTO body, CredentialsDTO who) {
        CompanyRefDTO e = closureService.company(body.companyId(), who);
        if (!e.start().equals(body.periodStart()) || !e.end().equals(body.periodEnd()))
            throw new BusinessException(
                    "O período da empresa mudou desde que a tela foi aberta. Atualize a tela e confira antes de fechar.");
        Chosen per = ClosureService.chosenPeriod(e, body.start(), body.end());
        requireSkipConfirmed(per, body.confirmSkip(), "fechar");
        ClosureCloseDTO.Publish pub = body.publish();
        List<ClosureCloseDTO.Attachment> attachments = pub == null || pub.attachments() == null
                ? List.of()
                : pub.attachments()
                        .subList(0, Math.min(MAX_ATTACHMENTS, pub.attachments().size()));
        return new ClosePlan(
                e,
                per,
                nextPeriod(per),
                engine.routineExists(CalculationRoutinesDAO.COMPUTE),
                body.settle(),
                pub != null,
                pub != null && Boolean.TRUE.equals(pub.timeCard()),
                attachments);
    }

    /** the day after the chosen end up to the end of the shifted period (at least as long as the chosen one) */
    static Period nextPeriod(Chosen per) {
        LocalDate start = per.end().plusDays(1);
        LocalDate end = PeriodRules.shift(per.start(), per.end(), 1).end();
        if (end.isBefore(start)) end = start.plusDays(ChronoUnit.DAYS.between(per.start(), per.end()));
        return new Period(start, end);
    }

    private String runClose(ClosePlan plan, ClosureJobs.Job job, CredentialsDTO who) throws Exception {
        CompanyRefDTO e = plan.company();
        LocalDate start = plan.chosen().start(), end = plan.chosen().end();
        List<ClosureDAO.EmployeeRow> list = closure.closingEmployees(e.id(), start);
        ClosureEmployeeProcessor.Step step = new ClosureEmployeeProcessor.Step(
                plan.engine(),
                true,
                plan.settle() == null ? null : plan.settle().code(),
                null);
        processAll(job, list, start, end, step, true);
        List<ClosureJobDTO.JobError> errors = job.errors();
        int total = list.size();
        if (errors.size() == total && total > 0)
            throw new Exception("Nenhum colaborador pôde ser fechado. O período NÃO foi alterado. Primeiro erro: "
                    + errors.get(0).error());
        // the period changes: there is no closure without a new open period
        closureService.savePeriod(e, plan.next().start(), plan.next().end(), closeLogLine(plan, errors.size()), who);
        String published = publish(plan, job, list, errors, who);
        return closeMessage(plan, total, errors.size(), published);
    }

    private void processAll(
            ClosureJobs.Job job,
            List<ClosureDAO.EmployeeRow> list,
            LocalDate start,
            LocalDate end,
            ClosureEmployeeProcessor.Step step,
            boolean showName) {
        job.total(list.size());
        for (ClosureDAO.EmployeeRow p : list) {
            if (showName) job.message("Fechando " + p.name() + "…");
            try {
                processor.process(p.id(), start, end, step);
            } catch (RuntimeException err) {
                job.error(p.id(), p.name(), ClientErrors.message("closure person " + p.id(), err));
            }
            job.oneDone();
        }
    }

    private static String closeLogLine(ClosePlan plan, int errors) {
        Chosen per = plan.chosen();
        Gap skip = per.skip();
        return "FECHAMENTO " + plan.company().name() + " " + DateUtils.br(per.start()) + " A " + DateUtils.br(per.end())
                + (skip != null ? " (PULOU " + DateUtils.br(skip.from()) + " A " + DateUtils.br(skip.to()) + ")" : "")
                + "; NOVO PERIODO " + DateUtils.br(plan.next().start()) + " A "
                + DateUtils.br(plan.next().end())
                + (plan.settle() != null
                        ? "; QUITACAO BH " + plan.settle().label().toUpperCase(java.util.Locale.ROOT)
                        : "")
                + "; " + errors + " ERRO(S)";
    }

    /** publishes the documents to sign for the employees without error; returns the text for the message */
    private String publish(
            ClosePlan plan,
            ClosureJobs.Job job,
            List<ClosureDAO.EmployeeRow> list,
            List<ClosureJobDTO.JobError> errors,
            CredentialsDTO who) {
        if (!plan.publish() || !(plan.timeCard() || !plan.attachments().isEmpty())) return "";
        job.message("Publicando os documentos para assinatura…");
        Set<Integer> withError = new HashSet<>();
        for (ClosureJobDTO.JobError x : errors) withError.add(x.employeeId());
        List<Integer> people = list.stream()
                .map(ClosureDAO.EmployeeRow::id)
                .filter(id -> !withError.contains(id))
                .toList();
        try {
            PublicationResultDTO p = publisher.publish(
                    plan.company(),
                    plan.chosen().start(),
                    plan.chosen().end(),
                    people,
                    plan.timeCard(),
                    plan.attachments(),
                    who);
            return publishedText(p);
        } catch (RuntimeException err) {
            return " A publicação dos documentos falhou: " + ClientErrors.message("closure publication", err);
        }
    }

    static String publishedText(PublicationResultDTO p) {
        StringBuilder s = new StringBuilder(" Publicado para assinar no app: ");
        if (p.timeCards() != 0) s.append(p.timeCards()).append(" espelho(s) de ponto");
        if (p.timeCards() != 0 && p.attachments() != 0) s.append(" e ");
        if (p.attachments() != 0) s.append(p.attachments()).append(" anexo(s)");
        s.append('.');
        if (!p.errors().isEmpty())
            s.append(' ')
                    .append(p.errors().size())
                    .append(" item(ns) não publicado(s): ")
                    .append(String.join(
                            "; ",
                            p.errors()
                                    .subList(
                                            0,
                                            Math.min(
                                                    MAX_ERRORS_IN_MESSAGE,
                                                    p.errors().size()))))
                    .append('.');
        return s.toString();
    }

    private static String closeMessage(ClosePlan plan, int total, int errors, String published) {
        Chosen per = plan.chosen();
        return "Período " + DateUtils.br(per.start()) + " a " + DateUtils.br(per.end()) + " fechado ("
                + (total - errors) + " de " + total
                + " colaboradores). Novo período: " + DateUtils.br(plan.next().start()) + " a "
                + DateUtils.br(plan.next().end()) + "."
                + published
                + (plan.settle() != null
                        ? " Banco de horas QUITADO (" + plan.settle().label()
                                + "): o saldo foi para os eventos excedentes do parâmetro (hora extra / atraso)."
                        : " Banco de horas transferido pelo parâmetro.")
                + (errors != 0 ? " " + errors + " colaborador(es) com erro — veja a lista." : "")
                + (plan.engine() ? "" : " (Eventos do sistema anterior: o motor de cálculo ainda está em migração.)");
    }

    /* ------------------------------------------------------------------ move the open period */

    /** sets the open period with free dates (confirming when days of the open period are skipped) */
    public PeriodResultDTO changePeriod(PeriodChangeDTO body, CredentialsDTO who) {
        CompanyRefDTO e = closureService.company(body.companyId(), who);
        if (body.start() == null || body.end() == null)
            throw new BusinessException("Informe a data inicial e a final do período.");
        Chosen per = ClosureService.chosenPeriod(e, body.start(), body.end());
        requireSkipConfirmed(per, body.confirmSkip(), "alterar o período");
        jobs.requireFree(who.tenant(), e.id(), BUSY);
        closureService.savePeriod(
                e,
                per.start(),
                per.end(),
                "ALTERACAO DE PERIODO " + e.name() + ": " + DateUtils.br(e.start()) + " A " + DateUtils.br(e.end())
                        + " -> " + DateUtils.br(per.start()) + " A " + DateUtils.br(per.end())
                        + (per.skip() != null ? " (PULANDO DIAS)" : ""),
                who);
        Gap redo = per.redo();
        return new PeriodResultDTO(
                new PeriodDTO(per.start(), per.end()),
                "Período de " + e.name() + " alterado para " + DateUtils.br(per.start()) + " a "
                        + DateUtils.br(per.end()) + "."
                        + (redo != null
                                ? " Os dias " + DateUtils.br(redo.from()) + " a " + DateUtils.br(redo.to())
                                        + " já tinham sido fechados: feche de novo para atualizar o resumo."
                                : ""));
    }

    /** reopens a CLOSED period of the history for consultation (undoes nobody's closure or transfer) */
    public PeriodResultDTO reopen(PeriodChangeDTO body, CredentialsDTO who) {
        CompanyRefDTO e = closureService.company(body.companyId(), who);
        if (body.start() == null || body.end() == null) throw new BusinessException("Escolha o período do histórico.");
        jobs.requireFree(who.tenant(), e.id(), BUSY);
        ClosureHistoryDTO h = closureService.history(e);
        ClosureHistoryDTO.Item p = h.items().stream()
                .filter(x -> x.start().equals(body.start()) && x.end().equals(body.end()))
                .findFirst()
                .orElseThrow(
                        () -> new BusinessException("Esse período não está no histórico de fechamentos da empresa."));
        long after =
                h.items().stream().filter(x -> x.start().isAfter(p.start())).count();
        closureService.savePeriod(
                e,
                p.start(),
                p.end(),
                "REABERTURA DE PERIODO " + e.name() + ": " + DateUtils.br(p.start()) + " A " + DateUtils.br(p.end())
                        + " (CONSULTA); ABERTO ERA " + DateUtils.br(e.start()) + " A " + DateUtils.br(e.end()),
                who);
        PeriodDTO nat = h.natural();
        return new PeriodResultDTO(
                new PeriodDTO(p.start(), p.end()),
                "Período " + DateUtils.br(p.start()) + " a " + DateUtils.br(p.end())
                        + " reaberto para CONSULTA: o fechamento e o banco de horas continuam como estavam. "
                        + "Se não alterar nada, use \"Voltar ao período aberto\" (" + DateUtils.br(nat.start()) + " a "
                        + DateUtils.br(nat.end())
                        + "). Se alterar, feche de novo — será um NOVO fechamento, que substitui o anterior"
                        + (after > 0
                                ? "; e, como o saldo do banco passa de um mês para o outro, feche também, em ordem, os "
                                        + after + " período(s) seguinte(s)."
                                : "."));
    }

    /** goes back to the natural open period (the furthest one a closure reached) without recalculating */
    public PeriodResultDTO back(int companyId, CredentialsDTO who) {
        CompanyRefDTO e = closureService.company(companyId, who);
        jobs.requireFree(who.tenant(), e.id(), BUSY);
        Period nat = ClosureRules.natural(e.start(), e.end(), closureService.closureLog(e));
        if (!nat.start().isAfter(e.start())) throw new BusinessException("A empresa já está no período aberto.");
        closureService.savePeriod(
                e,
                nat.start(),
                nat.end(),
                "VOLTOU AO PERIODO ABERTO " + e.name() + ": " + DateUtils.br(e.start()) + " A " + DateUtils.br(e.end())
                        + " -> " + DateUtils.br(nat.start()) + " A " + DateUtils.br(nat.end()) + " (SEM RECALCULO)",
                who);
        return new PeriodResultDTO(
                period(nat),
                e.name() + " voltou ao período aberto " + DateUtils.br(nat.start()) + " a " + DateUtils.br(nat.end())
                        + ". Nada foi recalculado: o fechamento consultado ficou como estava.");
    }

    /* ------------------------------------------------------------------ automatic summary at login */

    /** at most every 4 hours per tenant: updates the summary (calculo_008) of the open period of every company */
    public AutoClosureResultDTO auto(CredentialsDTO who) {
        if (!autoDue(who.tenant())) return new AutoClosureResultDTO(false, List.of());
        boolean engineOk = engine.routineExists(CalculationRoutinesDAO.COMPUTE);
        LocalDate today = DateUtils.todayDate();
        List<CompanyRefDTO> expired = new ArrayList<>();
        for (Integer id : closure.companyIds(who.companyIds())) {
            CompanyRefDTO e = closure.company(id);
            if (e == null || e.start() == null || e.end() == null) continue;
            if (e.end().isBefore(today)) expired.add(e);
            if (e.start().isAfter(today)) continue; // the open period has not started yet
            startAuto(e, engineOk, who);
        }
        return new AutoClosureResultDTO(true, expired);
    }

    /** already ran in the last 4 hours in this tenant? If not, marks now (true = may run) */
    boolean autoDue(String tenant) {
        long now = System.currentTimeMillis();
        if (now - lastAuto.getOrDefault(tenant, 0L) < AUTO_INTERVAL_MS) return false;
        lastAuto.put(tenant, now);
        return true;
    }

    private void startAuto(CompanyRefDTO e, boolean engineOk, CredentialsDTO who) {
        try {
            jobs.start(ClosureJobType.AUTO, e.id(), who, job -> {
                List<ClosureDAO.EmployeeRow> list = closure.closingEmployees(e.id(), e.start());
                LocalDate today = DateUtils.todayDate();
                LocalDate calcEnd = e.end().isBefore(today) ? e.end() : today;
                processAll(
                        job,
                        list,
                        e.start(),
                        calcEnd,
                        new ClosureEmployeeProcessor.Step(engineOk, false, null, e.end()),
                        false);
                return "Resumo do período " + DateUtils.br(e.start()) + " a " + DateUtils.br(e.end()) + " atualizado.";
            });
        } catch (BusinessException alreadyRunning) {
            log.debug("[closure] auto of company {} skipped: already running", e.id());
        }
    }

    /* ------------------------------------------------------------------ helpers */

    /** 409 with the skipped days when the chosen period skips days of the open one and it was not confirmed */
    private static void requireSkipConfirmed(Chosen per, Boolean confirmed, String action) {
        Gap skip = per.skip();
        if (skip == null || Boolean.TRUE.equals(confirmed)) return;
        throw new ConflictException(
                "O período escolhido começa em " + DateUtils.br(per.start()) + ", mas o período aberto começa em "
                        + DateUtils.br(skip.from()) + ": " + skip.days() + " dia(s) (" + DateUtils.br(skip.from())
                        + " a " + DateUtils.br(skip.to())
                        + ") ficariam sem cálculo e sem fechamento. Confirme se é isso mesmo antes de " + action + ".",
                "SKIP_NOT_CONFIRMED",
                new SkipDTO(skip.from(), skip.to(), skip.days()));
    }

    /** the database message of a failure, without the SQL (what the job list shows for the employee) */
    private static PeriodDTO period(Period p) {
        return new PeriodDTO(p.start(), p.end());
    }
}
