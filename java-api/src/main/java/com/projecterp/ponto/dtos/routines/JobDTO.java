package com.projecterp.ponto.dtos.routines;

import com.projecterp.ponto.enums.JobStatus;
import java.util.List;

/*
 * A routine running in the background (recalculation, AFD import, cleanup), as GET /api/routines/job/{id} answers.
 * Old fields: id, tipo (recalculo|afd|limpeza -> type recalculation|afd|cleanup), total, feitos (done), erros (errors),
 * status (rodando|ok|erro -> running|ok|error), mensagem (message), inicio (startedAt, epoch ms). The old "base" (tenant)
 * is no longer sent.
 */
public record JobDTO(
        String id,
        String type,
        int total,
        int done,
        List<JobErrorDTO> errors,
        JobStatus status,
        String message,
        long startedAt) {

    /** an employee that failed (old erros[]: pk, nome, erro) */
    public record JobErrorDTO(Integer employeeId, String name, String error) {}
}
