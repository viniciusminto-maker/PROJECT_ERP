package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.routines.RoutinesDAO;
import com.projecterp.ponto.dtos.routines.AfdImportDTO;
import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.routines.AfdReaderService.AfdFile;
import com.projecterp.ponto.services.routines.AfdReaderService.Punch;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> AFD import: reads the file, keeps the punches not stored yet (series + NSR), from the cutoff day until
 * today, and shows the summary (simulate). Importing stores the punches (one transaction, series locked), registers the
 * physical clock, then imports (and recalculates, when the engine is installed) the days of each owner employee in
 * background. Owners: employees of the caller's companies with the same PIS or, without PIS, the same CPF.
 */
@Service
@RequiredArgsConstructor
public class AfdImportService {
    static final String TYPE = "afd";

    /** NSR width when the series has nothing stored yet */
    static final int DEFAULT_NSR_WIDTH = 10;

    /** hs_tb_01311.ds_mode: at most this size */
    static final int MODEL_MAX = 80;

    static final int FILE_NAME_MAX = 120;
    static final int CNPJ_MAX = 14;
    static final int COMPANY_NAME_MAX = 150;

    private final AfdReaderService reader;
    private final RoutinesDAO routines;
    private final CalculationRoutinesDAO engine;
    private final RoutineJobsService jobs;
    private final RoutineStepsService steps;

    /** what the import works on, after reading and filtering */
    private record Plan(
            AfdFile file,
            List<Punch> newPunches,
            int width,
            Function<Punch, List<Integer>> owners,
            AfdImportDTO.Summary summary) {}

    @Transactional(readOnly = true)
    public AfdImportDTO.Result importAfd(AfdImportDTO.Request body, CredentialsDTO who) {
        Plan plan = plan(body, who);
        if (Boolean.TRUE.equals(body.simulate())) return new AfdImportDTO.Result(true, plan.summary(), null, null);
        if (plan.newPunches().isEmpty())
            return new AfdImportDTO.Result(
                    false,
                    plan.summary(),
                    "Nada novo para importar: todas as marcações deste AFD já estavam gravadas.",
                    null);
        boolean calculate =
                !Boolean.FALSE.equals(body.calculate()) && engine.routineExists(CalculationRoutinesDAO.COMPUTE);
        JobDTO job = jobs.start(
                who, TYPE, j -> j.message("Gravando as marcações do AFD…"), j -> run(j, plan, calculate, who));
        return new AfdImportDTO.Result(false, plan.summary(), null, job);
    }

    /* ------------------------------------------------------------------ steps */

    private Plan plan(AfdImportDTO.Request body, CredentialsDTO who) {
        AfdFile file = reader.read(body.text());
        LocalDate from = RoutinesTexts.parse(body.fromDate());
        LocalDate today = DateUtils.todayDate();
        List<Punch> inRange = new ArrayList<>();
        int future = 0, beforeCutoff = 0;
        for (Punch p : file.punches()) {
            LocalDate d = p.dateTime().toLocalDate();
            if ((from == null || !d.isBefore(from)) && !d.isAfter(today)) inRange.add(p);
            if (d.isAfter(today)) future++;
            if (from != null && d.isBefore(from)) beforeCutoff++;
        }
        List<RoutinesDAO.StoredNsr> stored = routines.storedNsrs(file.serial());
        Set<Long> has = new HashSet<>();
        for (RoutinesDAO.StoredNsr s : stored) has.add(s.nsr());
        int width = stored.isEmpty() || stored.getFirst().width() == 0
                ? DEFAULT_NSR_WIDTH
                : stored.getFirst().width();
        List<Punch> newPunches = inRange.stream()
                .filter(p -> !has.contains(Long.parseLong(p.nsr())))
                .toList();
        Function<Punch, List<Integer>> owners = owners(who);
        int withoutEmployee =
                (int) newPunches.stream().filter(p -> owners.apply(p).isEmpty()).count();
        List<LocalDate> days = newPunches.stream()
                .map(p -> p.dateTime().toLocalDate())
                .sorted()
                .toList();
        String name = body.fileName() == null ? "" : body.fileName();
        AfdImportDTO.Summary summary = new AfdImportDTO.Summary(
                name.length() > FILE_NAME_MAX ? name.substring(0, FILE_NAME_MAX) : name,
                file.layout(),
                file.serial(),
                file.cnpj(),
                file.companyName(),
                file.punches().size(),
                file.ignored(),
                future,
                beforeCutoff,
                inRange.size() - newPunches.size(),
                newPunches.size(),
                withoutEmployee,
                days.isEmpty() ? null : days.getFirst(),
                days.isEmpty() ? null : days.getLast());
        return new Plan(file, newPunches, width, owners, summary);
    }

    /** who owns each punch: employees (of the caller's companies) with the same PIS or, without PIS, the same CPF */
    private Function<Punch, List<Integer>> owners(CredentialsDTO who) {
        Map<Long, List<Integer>> byPis = new HashMap<>();
        Map<String, List<Integer>> byCpf = new HashMap<>();
        for (RoutinesDAO.EmployeeDocumentRow p : routines.employeeDocuments()) {
            if (!who.canReachCompany(p.companyId())) continue;
            if (p.pis() != null && p.pis() != 0)
                byPis.computeIfAbsent(p.pis(), k -> new ArrayList<>()).add(p.id());
            if (!p.cpf().isEmpty())
                byCpf.computeIfAbsent(p.cpf(), k -> new ArrayList<>()).add(p.id());
        }
        return m -> {
            List<Integer> l = m.pis() != null ? byPis.get(m.pis()) : byCpf.get(m.cpf());
            return l != null ? l : List.of();
        };
    }

    private String run(RoutineJobsService.Job j, Plan plan, boolean calculate, CredentialsDTO who) {
        store(plan, who);
        Map<Integer, Set<LocalDate>> byEmployee = daysByEmployee(plan);
        j.total(byEmployee.size());
        LocalDate today = DateUtils.todayDate();
        for (Map.Entry<Integer, Set<LocalDate>> e : byEmployee.entrySet()) {
            j.message("Importando para os colaboradores (" + (j.done() + 1) + "/" + byEmployee.size() + ")…");
            List<Period> bands = RoutinesTexts.bandsOf(e.getValue(), today);
            try {
                if (calculate) steps.recalculateEmployee(e.getKey(), bands);
                else steps.importEmployee(e.getKey(), bands);
            } catch (RuntimeException ex) {
                j.error(e.getKey(), null, ex);
            }
            j.oneDone();
        }
        return message(plan, byEmployee.size(), calculate, j.errorCount());
    }

    /** stores the new punches (padded NSR), registers the clock and writes the operations log */
    private void store(Plan plan, CredentialsDTO who) {
        AfdFile f = plan.file();
        List<RoutinesDAO.RawPunch> raw = new ArrayList<>();
        for (Punch p : plan.newPunches()) {
            String nsr = String.valueOf(Long.parseLong(p.nsr()));
            String padded = nsr.length() >= plan.width() ? nsr : "0".repeat(plan.width() - nsr.length()) + nsr;
            raw.add(new RoutinesDAO.RawPunch(padded, p.pis(), p.cpf(), p.dateTime()));
        }
        String model = "AFD " + f.layout();
        AfdImportDTO.Summary s = plan.summary();
        // physical clock: the type comes from the layout (671 = REP-C, 1510 = REP 1510)
        String clockType = f.layout().contains("1510") ? "REP-1510" : "REP-C";
        String cnpj = f.cnpj().replaceAll("[^0-9]", "");
        String audit = RoutinesTexts.cut("IMPORTACAO AFD " + f.serial() + " " + s.fileName() + ": "
                + plan.newPunches().size() + " MARCACAO(OES) " + DateUtils.br(s.from()) + " A " + DateUtils.br(s.to()));
        steps.storeAfd(
                new RoutineStepsService.AfdBatch(
                        f.serial(),
                        model.length() > MODEL_MAX ? model.substring(0, MODEL_MAX) : model,
                        raw,
                        clockType,
                        cnpj.length() > CNPJ_MAX ? cnpj.substring(0, CNPJ_MAX) : cnpj,
                        f.companyName().length() > COMPANY_NAME_MAX
                                ? f.companyName().substring(0, COMPANY_NAME_MAX)
                                : f.companyName(),
                        audit),
                who);
    }

    /** employee -> days with a new punch, in the order the employees appear */
    private static Map<Integer, Set<LocalDate>> daysByEmployee(Plan plan) {
        Map<Integer, Set<LocalDate>> m = new LinkedHashMap<>();
        for (Punch p : plan.newPunches())
            for (Integer id : plan.owners().apply(p))
                m.computeIfAbsent(id, k -> new LinkedHashSet<>())
                        .add(p.dateTime().toLocalDate());
        return m;
    }

    private static String message(Plan plan, int employees, boolean calculate, int errors) {
        AfdImportDTO.Summary s = plan.summary();
        return "AFD " + plan.file().serial() + " importado: "
                + plan.newPunches().size() + " marcação(ões) nova(s) de "
                + DateUtils.br(s.from()) + " a " + DateUtils.br(s.to()) + " para " + employees + " colaborador(es)"
                + (calculate ? ", dias recalculados." : " (sem recálculo).")
                + (s.withoutEmployee() != 0
                        ? " " + s.withoutEmployee()
                                + " marcação(ões) sem colaborador com esse PIS/CPF ficaram gravadas e entram quando o"
                                + " cadastro for corrigido."
                        : "")
                + (errors != 0 ? " " + errors + " colaborador(es) com erro." : "");
    }
}
