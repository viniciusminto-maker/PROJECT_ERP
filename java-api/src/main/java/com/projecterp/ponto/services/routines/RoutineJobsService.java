package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.enums.JobStatus;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.jobs.JobRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * The routines running in the background and their progress, kept IN MEMORY of this instance (as before): one routine
 * at a time per tenant, finished ones leave after 6 hours, a restart loses the list (the screen says so). The work runs
 * in a virtual thread with the credentials of the user that started it (Credentials.wrap), so the tenant is his.
 */
@Service
@Slf4j
public class RoutineJobsService {

    /** finished routines stay this long in memory */
    static final Duration KEEP_FINISHED = Duration.ofHours(6);

    static final String NOT_FOUND = "Rotina não encontrada (o servidor pode ter reiniciado).";
    static final String ALREADY_RUNNING = "Já existe uma rotina em andamento nesta base. Aguarde terminar.";

    private final JobRegistry<Job> jobs = new JobRegistry<>(KEEP_FINISHED);

    /** the work of a routine: returns the final message */
    @FunctionalInterface
    public interface Work {
        String run(Job job);
    }

    /** the progress of one routine (synchronized: the work thread writes, the screen reads) */
    public static final class Job implements JobRegistry.Job {
        private final String id;
        private final String type;
        private final String tenant;
        private final long startedAt;
        private int total;
        private int done;
        private final List<JobDTO.JobErrorDTO> errors = new ArrayList<>();
        private JobStatus status = JobStatus.RUNNING;
        private String message = "Iniciando…";

        Job(String id, String type, String tenant, long startedAt) {
            this.id = id;
            this.type = type;
            this.tenant = tenant;
            this.startedAt = startedAt;
        }

        public synchronized void total(int n) {
            total = n;
        }

        public synchronized void message(String m) {
            message = m;
        }

        public synchronized void oneDone() {
            done++;
        }

        public synchronized void allDone() {
            done = total;
        }

        public synchronized int done() {
            return done;
        }

        public synchronized int errorCount() {
            return errors.size();
        }

        public synchronized void error(Integer employeeId, String name, Exception e) {
            errors.add(
                    new JobDTO.JobErrorDTO(employeeId, name, ClientErrors.message("routine person " + employeeId, e)));
        }

        synchronized void finish(JobStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        @Override
        public synchronized boolean running() {
            return status == JobStatus.RUNNING;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public long startedAt() {
            return startedAt;
        }

        public synchronized JobDTO photo() {
            return new JobDTO(id, type, total, done, List.copyOf(errors), status, message, startedAt);
        }
    }

    /** the routine of the caller's tenant; 404 when it is unknown (or of another tenant) */
    public JobDTO find(String id, CredentialsDTO who) {
        Job j = jobs.find(id);
        if (j == null || !j.tenant.equals(who.tenant())) throw new NotFoundException(NOT_FOUND);
        return j.photo();
    }

    /**
     * Registers a new routine (refused when the tenant already has one running), runs "prepare" now and the work in a
     * virtual thread. Returns the progress right after "prepare".
     */
    public JobDTO start(CredentialsDTO who, String type, Consumer<Job> prepare, Work work) {
        Job job = register(who.tenant(), type);
        prepare.accept(job);
        JobDTO photo = job.photo();
        Thread.startVirtualThread(Credentials.wrap(who, () -> run(job, work)));
        return photo;
    }

    private Job register(String tenant, String type) {
        return jobs.register(
                j -> j.tenant.equals(tenant),
                () -> new BusinessException(ALREADY_RUNNING),
                id -> new Job(id, type, tenant, System.currentTimeMillis()));
    }

    private static void run(Job job, Work work) {
        try {
            job.finish(JobStatus.OK, work.run(job));
        } catch (RuntimeException e) {
            job.finish(JobStatus.ERROR, ClientErrors.message("routine job", e));
        }
    }
}
