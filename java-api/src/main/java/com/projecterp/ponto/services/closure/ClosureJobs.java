package com.projecterp.ponto.services.closure;

import com.projecterp.ponto.dtos.closure.ClosureJobDTO;
import com.projecterp.ponto.enums.ClosureJobType;
import com.projecterp.ponto.enums.JobStatus;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * The background jobs of the closure (close, auto), kept IN MEMORY as before: a job lives until the server restarts
 * (GET /api/closure/job/{id} answers 404 "o servidor pode ter reiniciado"). One running job per tenant and company.
 * The work runs in a virtual thread with the credentials of the user that started it (Credentials.wrap), so the
 * tenant of every query is still his.
 */
@Service
@Slf4j
public class ClosureJobs {

    /** id -> job, in creation order */
    private final Map<String, Job> jobs = new LinkedHashMap<>();

    /** what a job does; returns the final message (an exception = status error with its message) */
    @FunctionalInterface
    public interface Work {
        String run(Job job) throws Exception;
    }

    /** a job; every change is synchronized because the screen reads it while the work runs */
    public static final class Job {
        private final String id;
        private final ClosureJobType type;
        private final String tenant;
        private final int companyId;
        private final long startedAt = System.currentTimeMillis();
        private int total;
        private int done;
        private final List<ClosureJobDTO.JobError> errors = new ArrayList<>();
        private JobStatus status = JobStatus.RUNNING;
        private String message = "Iniciando…";

        Job(ClosureJobType type, String tenant, int companyId) {
            this.id = UUID.randomUUID().toString(); // impossible to guess
            this.type = type;
            this.tenant = tenant;
            this.companyId = companyId;
        }

        public synchronized void total(int n) {
            total = n;
        }

        public synchronized void message(String m) {
            message = m;
        }

        public synchronized void error(Integer employeeId, String name, String error) {
            errors.add(new ClosureJobDTO.JobError(employeeId, name, error));
        }

        public synchronized void oneDone() {
            done++;
        }

        public synchronized List<ClosureJobDTO.JobError> errors() {
            return List.copyOf(errors);
        }

        synchronized void finish(boolean ok, String m) {
            status = ok ? JobStatus.OK : JobStatus.ERROR;
            message = m;
        }

        synchronized boolean runningFor(String t, int company) {
            return status == JobStatus.RUNNING && tenant.equals(t) && companyId == company;
        }

        synchronized ClosureJobDTO snapshot() {
            return new ClosureJobDTO(id, type, companyId, total, done, List.copyOf(errors), status, message, startedAt);
        }
    }

    /** creates the job (refused when the company already has one running) and starts the work in background */
    public ClosureJobDTO start(ClosureJobType type, int companyId, CredentialsDTO who, Work work) {
        Job job;
        synchronized (jobs) {
            requireFree(
                    who.tenant(),
                    companyId,
                    "Já existe um processamento em andamento para esta empresa. Aguarde terminar.");
            job = new Job(type, who.tenant(), companyId);
            jobs.put(job.id, job);
        }
        ClosureJobDTO answer = job.snapshot();
        Job j = job;
        Thread.startVirtualThread(Credentials.wrap(who, () -> {
            try {
                j.finish(true, work.run(j));
            } catch (Exception e) {
                j.finish(false, ClientErrors.message("closure job " + j.id + " company " + j.companyId, e));
            }
        }));
        return answer;
    }

    /** 422 when the company has a job running */
    public void requireFree(String tenant, int companyId, String message) {
        synchronized (jobs) {
            for (Job j : jobs.values()) if (j.runningFor(tenant, companyId)) throw new BusinessException(message);
        }
    }

    /** the job of the tenant (and, for a restricted user, of one of his companies); null = not found */
    public ClosureJobDTO find(String id, CredentialsDTO who) {
        Job j;
        synchronized (jobs) {
            j = jobs.get(id);
        }
        if (j == null || !j.tenant.equals(who.tenant()) || !who.canReachCompany(j.companyId)) return null;
        return j.snapshot();
    }

    /** the last job started for the company in the tenant; null = none */
    public ClosureJobDTO latest(String tenant, int companyId) {
        Job last = null;
        synchronized (jobs) {
            for (Job j : jobs.values())
                if (j.tenant.equals(tenant)
                        && j.companyId == companyId
                        && (last == null || j.startedAt > last.startedAt)) last = j;
        }
        return last == null ? null : last.snapshot();
    }
}
