package com.projecterp.ponto.dtos.routines;

import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;

/** Routines -> day cleanup (master only): the request and the answer. */
public final class CleanupDTO {
    private CleanupDTO() {}

    /*
     * Old body: modo (dias|admissao -> mode days|admission), de (from), ate (until), empresa (companyId), pessoas
     * (employeeIds), simular (simulate), confirmacao (confirmation: "LIMPAR").
     */
    public record Request(
            @Pattern(regexp = "days|admission", message = "Modo inválido.") String mode,
            LocalDate from,
            LocalDate until,
            Integer companyId,
            List<Integer> employeeIds,
            Boolean simulate,
            String confirmation) {}

    /** a table to clean (old itens[]: item, rotulo, linhas) */
    public record Item(String item, String label, int rows) {}

    /** old answer: { ok, simulado?, total, itens?, mensagem?, job? } */
    public record Result(boolean simulated, int total, List<Item> items, String message, JobDTO job) {}
}
