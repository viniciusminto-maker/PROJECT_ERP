package com.projecterp.ponto.services.jobs;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/*
 * The background jobs of this instance, IN MEMORY (a restart loses the list; the screens say so): routines
 * (RoutineJobsService) and tenant creation (TenantCreationService). One lifecycle in one place: the id, the "one at a
 * time" check and the cleanup of finished jobs (before, only the routines were cleaned and the tenant jobs grew without
 * limit). The job classes keep their own progress and status values (the screens read them).
 */
public final class JobRegistry<T extends JobRegistry.Job> {

    /** what the registry needs from a job */
    public interface Job {
        String id();

        long startedAt();

        boolean running();
    }

    private final Map<String, T> jobs = new LinkedHashMap<>();
    private final Duration keepFinished;

    public JobRegistry(Duration keepFinished) {
        this.keepFinished = keepFinished;
    }

    /** a new id: the start time in base 36 + 4 random characters */
    public static String newId(long now) {
        return Long.toString(now, 36)
                + (Long.toString(ThreadLocalRandom.current().nextLong(Long.MAX_VALUE), 36) + "0000").substring(0, 4);
    }

    /**
     * Registers a job: drops the finished ones older than keepFinished, refuses (refusal.get() is thrown) when a running
     * job matches "conflicts", and keeps the new one.
     */
    public T register(
            Predicate<T> conflicts, Supplier<? extends RuntimeException> refusal, Function<String, T> create) {
        long now = System.currentTimeMillis();
        synchronized (jobs) {
            jobs.values().removeIf(j -> !j.running() && now - j.startedAt() > keepFinished.toMillis());
            for (T j : jobs.values()) if (j.running() && conflicts.test(j)) throw refusal.get();
            T job = create.apply(newId(now));
            jobs.put(job.id(), job);
            return job;
        }
    }

    /** the job with this id, or null */
    public T find(String id) {
        synchronized (jobs) {
            return jobs.get(id);
        }
    }
}
