package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.routines.CleanupDAO;
import com.projecterp.ponto.dtos.routines.CleanupDTO;
import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> day cleanup (master only): deletes the raw punches, punches, events, allowances, postings, hour bank,
 * closure summary and GPS of a period (or everything before the admission) of a company/employees. Simulate shows the
 * rows per table; deleting needs the word LIMPAR and runs in background, all or nothing.
 */
@Service
@RequiredArgsConstructor
public class CleanupService {
    static final String TYPE = "cleanup";
    static final String CONFIRMATION = "LIMPAR";
    static final String ADMISSION = "admission";

    private final CleanupDAO cleanup;
    private final RoutineJobsService jobs;
    private final RoutineStepsService steps;
    private final CompanyScopeService scope;

    @Transactional(readOnly = true)
    public CleanupDTO.Result clean(CleanupDTO.Request body, CredentialsDTO who) {
        if (!who.master()) throw new ForbiddenException("Somente o usuário master pode apagar dias.", "FORBIDDEN");
        scope.checkCompany(who, body.companyId());
        scope.checkPersons(who, body.employeeIds());
        CleanupDAO.Filter filter = filter(body, who);
        List<CleanupDAO.Item> items = existingItems();
        List<CleanupDTO.Item> counts = new ArrayList<>();
        int total = 0;
        for (CleanupDAO.Item it : items) {
            int n = cleanup.count(it, filter);
            counts.add(new CleanupDTO.Item(it.key(), it.label(), n));
            total += n;
        }
        if (Boolean.TRUE.equals(body.simulate())) return new CleanupDTO.Result(true, total, counts, null, null);
        if (!CONFIRMATION.equals(body.confirmation())) throw new BusinessException("Digite LIMPAR para confirmar.");
        String text = describe(filter);
        if (total == 0) return new CleanupDTO.Result(false, 0, null, "Nada a apagar (" + text + ").", null);
        int rows = total;
        JobDTO job = jobs.start(
                who,
                TYPE,
                j -> {
                    j.total(rows);
                    j.message("Apagando…");
                },
                j -> run(j, items, filter, text, who));
        return new CleanupDTO.Result(false, total, null, null, job);
    }

    /* ------------------------------------------------------------------ steps */

    private static CleanupDAO.Filter filter(CleanupDTO.Request body, CredentialsDTO who) {
        boolean admission = ADMISSION.equals(body.mode());
        if (!admission && body.until() == null) throw new BusinessException("Informe até que dia apagar.");
        java.time.LocalDate from = admission ? null : body.from();
        if (from != null && from.isAfter(body.until()))
            throw new BusinessException("A data inicial não pode ser maior que a final.");
        if (who.companyIds() != null && (body.companyId() == null || !who.canReachCompany(body.companyId())))
            throw new BusinessException("Escolha uma empresa do seu acesso.");
        List<Integer> employees = body.employeeIds() == null
                        || body.employeeIds().isEmpty()
                ? null
                : new ArrayList<>(new LinkedHashSet<>(
                        body.employeeIds().stream().filter(Objects::nonNull).toList()));
        return new CleanupDAO.Filter(admission, from, admission ? null : body.until(), body.companyId(), employees);
    }

    /** the items whose table exists in the tenant schema */
    private List<CleanupDAO.Item> existingItems() {
        Set<String> tables = cleanup.existingTables();
        return CleanupDAO.ITEMS.stream()
                .filter(it -> tables.contains(it.table().getName()))
                .toList();
    }

    /** "anteriores à admissão" or "dd/mm/yyyy a dd/mm/yyyy" / "até dd/mm/yyyy" */
    private static String describe(CleanupDAO.Filter f) {
        if (f.beforeAdmission()) return "anteriores à admissão";
        return (f.from() != null ? DateUtils.br(f.from()) + " a " : "até ") + DateUtils.br(f.until());
    }

    private String run(
            RoutineJobsService.Job j,
            List<CleanupDAO.Item> items,
            CleanupDAO.Filter filter,
            String text,
            CredentialsDTO who) {
        String prefix = "LIMPEZA DE DIAS " + text
                + (filter.companyId() != null ? " EMPRESA " + filter.companyId() : "")
                + (filter.employeeIds() != null
                        ? " COLABORADORES "
                                + filter.employeeIds().stream()
                                        .map(String::valueOf)
                                        .collect(Collectors.joining(","))
                        : "")
                + ": ";
        Map<String, Integer> deleted;
        try {
            deleted = steps.cleanup(items, filter, prefix, who);
        } catch (RuntimeException e) {
            throw new BusinessException("Nada foi apagado: " + ClientErrors.message("cleanup", e));
        }
        j.allDone();
        int sum = 0;
        List<String> parts = new ArrayList<>();
        for (CleanupDAO.Item it : items) {
            int n = deleted.get(it.key());
            sum += n;
            if (n != 0) parts.add(it.label().toLowerCase(Locale.ROOT) + ": " + n);
        }
        return (filter.beforeAdmission() ? "Dados" : "Dias") + " " + text + " apagados: " + sum + " registro(s) ("
                + String.join("; ", parts) + ").";
    }
}
