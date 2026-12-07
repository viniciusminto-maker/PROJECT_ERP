package com.projecterp.ponto.services.tenants;

import com.projecterp.ponto.dtos.tenants.TenantJobDTO;
import com.projecterp.ponto.dtos.tenants.TenantJobStepDTO;
import com.projecterp.ponto.services.jobs.JobRegistry;
import java.util.ArrayList;
import java.util.List;

/** Progress of one tenant creation (TenantCreationService); every method is thread safe. */
final class TenantJob implements JobRegistry.Job {
    static final String RUNNING = "running";
    static final String DONE = "done";
    static final String ERROR = "error";

    private final String id;
    private final String tenant;
    private final String schema;
    private final String origin;
    private final long startedAt;
    private final List<TenantJobStepDTO> steps = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();
    private String status = RUNNING;
    private String stage = "Iniciando…";

    TenantJob(String id, String tenant, String schema, String origin) {
        this.startedAt = System.currentTimeMillis();
        this.id = id;
        this.tenant = tenant;
        this.schema = schema;
        this.origin = origin;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public long startedAt() {
        return startedAt;
    }

    @Override
    public synchronized boolean running() {
        return RUNNING.equals(status);
    }

    /** a step that stays in the history */
    synchronized void step(String text) {
        stage = text;
        steps.add(new TenantJobStepDTO(text, System.currentTimeMillis() - startedAt));
    }

    /** the current stage only (progress inside a long step) */
    synchronized void stage(String text) {
        stage = text;
    }

    synchronized void warnings(List<String> list) {
        warnings.addAll(list);
    }

    synchronized void finish() {
        status = DONE;
        stage = "Base criada.";
    }

    synchronized void fail(String message) {
        status = ERROR;
        stage = message;
    }

    synchronized TenantJobDTO snapshot() {
        return new TenantJobDTO(
                id,
                tenant,
                schema,
                origin,
                status,
                stage,
                List.copyOf(steps),
                startedAt,
                warnings.isEmpty() ? null : List.copyOf(warnings));
    }
}
