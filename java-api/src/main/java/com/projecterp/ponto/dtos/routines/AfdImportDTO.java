package com.projecterp.ponto.dtos.routines;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Routines -> AFD import: the request and the answer. */
public final class AfdImportDTO {
    private AfdImportDTO() {}

    /*
     * Old body: texto (text), nome (fileName), aPartir (fromDate: only punches from this day on), simular (simulate),
     * calcular (calculate; default true when the engine is installed).
     */
    public record Request(
            @Size(max = 60_000_000, message = "Arquivo grande demais.") String text,
            String fileName,
            String fromDate,
            Boolean simulate,
            Boolean calculate) {}

    /*
     * Old resumo: arquivo, leiaute, serie, cnpj, razao, lidas, ignoradas, futuras, antesDoCorte, jaImportadas, novas,
     * semColaborador, de, ate.
     */
    public record Summary(
            String fileName,
            String layout,
            String serial,
            String cnpj,
            String companyName,
            int read,
            int ignored,
            int future,
            int beforeCutoff,
            int alreadyImported,
            int newPunches,
            int withoutEmployee,
            LocalDate from,
            LocalDate to) {}

    /** old answer: { ok, simulado?, resumo, mensagem?, job? } */
    public record Result(boolean simulated, Summary summary, String message, JobDTO job) {}
}
