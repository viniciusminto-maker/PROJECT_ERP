package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.enums.ClosureJobType;
import com.projecterp.ponto.enums.JobStatus;
import java.util.List;

/*
 * A background job of the closure (old job: id, tipo, empresa "base|id", total, feitos, erros, status, mensagem, inicio).
 *
 * @param type "close" (old fechar) or "auto"
 * @param companyId the company (the old "empresa" also carried the tenant)
 * @param status "running" (old rodando), "ok" or "error" (old erro)
 * @param startedAt epoch milliseconds (old inicio)
 */
public record ClosureJobDTO(
        String id,
        ClosureJobType type,
        Integer companyId,
        int total,
        int done,
        List<JobError> errors,
        JobStatus status,
        String message,
        long startedAt) {

    /** old erros[]: pk, nome, erro */
    public record JobError(Integer employeeId, String name, String error) {}
}
