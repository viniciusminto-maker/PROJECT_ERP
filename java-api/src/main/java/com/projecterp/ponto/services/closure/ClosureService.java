package com.projecterp.ponto.services.closure;

import com.projecterp.ponto.dao.closure.ClosureDAO;
import com.projecterp.ponto.dao.closure.ClosureDAO.BankBalanceRow;
import com.projecterp.ponto.dao.closure.ClosureDAO.ClosedPeriodRow;
import com.projecterp.ponto.dao.closure.ClosureDAO.SurplusRow;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.closure.ClosureHistoryDTO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.HourBankDTO;
import com.projecterp.ponto.dtos.closure.PeriodResultDTO;
import com.projecterp.ponto.dtos.closure.UndoSettlementDTO;
import com.projecterp.ponto.dtos.closure.UndoSettlementResultDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.ClosureRules;
import com.projecterp.ponto.model.ClosureRules.Chosen;
import com.projecterp.ponto.model.ClosureRules.LogEntry;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Period closure without background work: the company and the chosen period, the closure log and history, open the
 * previous period, hour bank balances and undo the automatic settlement. Also the pieces the background jobs use
 * (ClosureJobsService): the company, the history and saving a new open period with its log line.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClosureService {
    public static final String COMPANY_NOT_FOUND = "Empresa não encontrada.";

    /** the old POST /api/closure/settle answer: the settlement moved to "close the period" */
    public static final String SETTLE_MOVED =
            "A quitação do banco de horas agora é feita no Fechar período: marque \"Quitar banco de horas\" (igual ao legado).";

    private final ClosureDAO closure;
    private final AuditDAO audit;
    private final CompanyScopeService scope;

    /* ------------------------------------------------------------------ pieces shared with the jobs */

    /** the company (in the caller's scope) with its open period; 404 when it does not exist */
    @Transactional(readOnly = true)
    public CompanyRefDTO company(int companyId, CredentialsDTO who) {
        scope.checkCompany(who, companyId);
        CompanyRefDTO c = closure.company(companyId);
        if (c == null) throw new NotFoundException(COMPANY_NOT_FOUND);
        if (c.start() == null || c.end() == null) throw new BusinessException("A empresa não tem período aberto.");
        return c;
    }

    /** the chosen period (null ends = the open ones) validated against the open period */
    public static Chosen chosenPeriod(CompanyRefDTO c, LocalDate start, LocalDate end) {
        Chosen p = ClosureRules.chosen(c.start(), c.end(), start, end);
        String error = ClosureRules.chosenError(p.start(), p.end());
        if (error != null) throw new BusinessException(error);
        return p;
    }

    /** the closures of the company in the log, oldest first */
    @Transactional(readOnly = true)
    public List<LogEntry> closureLog(CompanyRefDTO c) {
        return closureLog(c, closure.closureLog());
    }

    static List<LogEntry> closureLog(CompanyRefDTO c, List<ClosureDAO.LogRow> rows) {
        List<LogEntry> out = new ArrayList<>();
        for (ClosureDAO.LogRow r : rows) {
            LogEntry e = ClosureRules.parseLog(r.observation(), r.at(), c.name());
            if (e != null) out.add(e);
        }
        return out;
    }

    /** every closure line of the log (to parse for several companies) */
    @Transactional(readOnly = true)
    public List<ClosureDAO.LogRow> logRows() {
        return closure.closureLog();
    }

    /** natural open period, reopened flag and the closed periods of the company */
    @Transactional(readOnly = true)
    public ClosureHistoryDTO history(CompanyRefDTO c) {
        List<LogEntry> log = closureLog(c);
        Period nat = ClosureRules.natural(c.start(), c.end(), log);
        Map<Integer, Integer> bank = closure.bankClosings(c.id());
        List<ClosureHistoryDTO.Item> items = new ArrayList<>();
        for (ClosedPeriodRow x : latestPerStart(closure.closedPeriods(c.id(), nat.start()))) {
            if (!x.end().isBefore(nat.start())) continue;
            LogEntry l = lastLogOf(log, x.start(), x.end());
            int key = x.end().getYear() * 100 + x.end().getMonthValue();
            items.add(new ClosureHistoryDTO.Item(
                    x.start(),
                    x.end(),
                    x.employees(),
                    x.savedAt(),
                    l == null ? null : l.at(),
                    l != null && l.settled(),
                    l != null ? "system" : "legacy",
                    bank.getOrDefault(key, 0),
                    x.start().equals(c.start()) && x.end().equals(c.end())));
        }
        return new ClosureHistoryDTO(
                c, new PeriodDTO(nat.start(), nat.end()), c.start().isBefore(nat.start()), items);
    }

    /** per start date, the summary saved last (old DISTINCT ON), newest start first */
    static List<ClosedPeriodRow> latestPerStart(List<ClosedPeriodRow> rows) {
        Comparator<LocalDateTime> nullsFirst = Comparator.nullsFirst(Comparator.naturalOrder());
        Map<LocalDate, ClosedPeriodRow> best = new HashMap<>();
        for (ClosedPeriodRow r : rows)
            best.merge(r.start(), r, (a, b) -> nullsFirst.compare(b.savedAt(), a.savedAt()) > 0 ? b : a);
        return best.values().stream()
                .sorted(Comparator.comparing(ClosedPeriodRow::start).reversed())
                .toList();
    }

    private static LogEntry lastLogOf(List<LogEntry> log, LocalDate start, LocalDate end) {
        for (LogEntry y : log.reversed()) if (start.equals(y.start()) && end.equals(y.end())) return y;
        return null;
    }

    /** a new open period of the company and its line in the operations log */
    @Transactional
    public void savePeriod(CompanyRefDTO c, LocalDate start, LocalDate end, String logLine, CredentialsDTO who) {
        closure.updatePeriod(c.id(), start, end);
        audit.log(who, "U", ClosureDAO.COMPANY_TABLE, logLine);
    }

    /* ------------------------------------------------------------------ endpoints */

    /** reopens the previous period for CONSULTATION (nothing is undone) */
    @Transactional
    public PeriodResultDTO openPrevious(int companyId, CredentialsDTO who) {
        CompanyRefDTO e = company(companyId, who);
        Period previous = PeriodRules.shift(e.start(), e.end(), -1);
        closure.updatePeriod(e.id(), previous.start(), previous.end());
        audit.log(
                who,
                "U",
                ClosureDAO.COMPANY_TABLE,
                "REABERTURA DE PERIODO " + e.name() + ": " + DateUtils.br(previous.start()) + " A "
                        + DateUtils.br(previous.end()) + " (CONSULTA)");
        return new PeriodResultDTO(
                new PeriodDTO(previous.start(), previous.end()),
                "Período " + DateUtils.br(previous.start()) + " a " + DateUtils.br(previous.end())
                        + " reaberto para CONSULTA: o fechamento e o banco de horas continuam como estavam. Se alterar"
                        + " algo, feche de novo — será um NOVO fechamento, que substitui o anterior, e volta para "
                        + DateUtils.br(e.start()) + " a " + DateUtils.br(e.end()) + ".");
    }

    @Transactional(readOnly = true)
    public ClosureHistoryDTO historyOf(int companyId, CredentialsDTO who) {
        return history(company(companyId, who));
    }

    /** hour bank balances of the company in the chosen period, with the suggested surplus events */
    @Transactional(readOnly = true)
    public HourBankDTO hourBank(int companyId, LocalDate start, LocalDate end, CredentialsDTO who) {
        CompanyRefDTO e = company(companyId, who);
        Chosen p = chosenPeriod(e, start, end);
        List<HourBankDTO.Item> items = balances(closure.bankBalances(p.start(), p.end(), e.id()));
        Map<Integer, SurplusRow> surplus = new LinkedHashMap<>();
        for (SurplusRow s : closure.surplusEvents(e.id())) surplus.put(s.employeeId(), s);
        return new HourBankDTO(
                new PeriodDTO(p.start(), p.end()),
                items,
                closure.events(),
                suggestion(items, surplus),
                withoutParameter(items, surplus),
                new HourBankDTO.Totals(
                        (int) items.stream().filter(i -> i.minutes() > 0).count(),
                        (int) items.stream().filter(i -> i.minutes() < 0).count()));
    }

    private static List<HourBankDTO.Item> balances(List<BankBalanceRow> rows) {
        List<HourBankDTO.Item> items = new ArrayList<>();
        for (BankBalanceRow x : rows) {
            long minutes = ClosureRules.minutes(x.balance());
            if (minutes == 0) continue;
            items.add(new HourBankDTO.Item(
                    x.employeeId(),
                    x.name(),
                    x.department(),
                    x.balance() == null ? "" : x.balance().trim(),
                    minutes));
        }
        return items;
    }

    /** most frequent surplus events among the employees listed (or, when none, among all of the company) */
    private static HourBankDTO.Suggestion suggestion(List<HourBankDTO.Item> items, Map<Integer, SurplusRow> surplus) {
        List<Integer> listedPositive = new ArrayList<>(), listedNegative = new ArrayList<>();
        for (HourBankDTO.Item x : items) {
            SurplusRow s = surplus.get(x.employeeId());
            listedPositive.add(s == null ? null : s.positive());
            listedNegative.add(s == null ? null : s.negative());
        }
        List<Integer> allPositive =
                surplus.values().stream().map(SurplusRow::positive).toList();
        List<Integer> allNegative =
                surplus.values().stream().map(SurplusRow::negative).toList();
        Integer payment = ClosureRules.mode(listedPositive);
        Integer discount = ClosureRules.mode(listedNegative);
        return new HourBankDTO.Suggestion(
                payment != null ? payment : ClosureRules.mode(allPositive),
                discount != null ? discount : ClosureRules.mode(allNegative));
    }

    private static List<String> withoutParameter(List<HourBankDTO.Item> items, Map<Integer, SurplusRow> surplus) {
        List<String> out = new ArrayList<>();
        for (HourBankDTO.Item x : items) {
            SurplusRow s = surplus.get(x.employeeId());
            Integer event = s == null ? null : x.minutes() > 0 ? s.positive() : s.negative();
            if (event == null || event == 0) out.add(x.name());
        }
        return out;
    }

    /** undoes (or only counts) the automatic settlement postings of a month; manual postings are not touched */
    @Transactional
    public UndoSettlementResultDTO undoSettlement(UndoSettlementDTO body, CredentialsDTO who) {
        CompanyRefDTO e = company(body.companyId(), who);
        LocalDate month = body.end() != null
                ? body.end()
                : PeriodRules.shift(e.start(), e.end(), -1).end();
        if (Boolean.TRUE.equals(body.simulate())) {
            ClosureDAO.SettlementCount n = closure.settlementCount(e.id(), month);
            return new UndoSettlementResultDTO(true, month, n.postings(), n.employees(), null, null);
        }
        int removed = closure.deleteSettlement(e.id(), month);
        String mm = DateUtils.pad2(month.getMonthValue()) + "/" + month.getYear();
        audit.log(
                who,
                "D",
                "HS_TB_01322",
                "DESFEZ QUITACAO BANCO DE HORAS " + e.name() + " MES " + mm + ": " + removed + " LANCAMENTO(S)");
        log.info("Settlement of {} undone in company {} by {}: {} posting(s)", mm, e.id(), who.login(), removed);
        return new UndoSettlementResultDTO(
                false,
                month,
                null,
                null,
                removed,
                "Quitação de " + mm + " desfeita em " + e.name() + ": " + removed
                        + " lançamento(s) automático(s) removido(s). Os lançamentos manuais não foram mexidos. Feche o"
                        + " período de novo para o resumo e a folha refletirem.");
    }
}
