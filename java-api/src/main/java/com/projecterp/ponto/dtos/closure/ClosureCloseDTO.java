package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.enums.SettleMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Body of "close the period" (old { empresa, periodoIni, periodoFim, ini, fim, confirmarPulo, quitar, publicar }).
 *
 * @param periodStart open period the screen showed (old periodoIni): must still be the company's
 * @param periodEnd idem (old periodoFim)
 * @param start chosen start (old ini); empty = the open period's
 * @param end chosen end (old fim); empty = the open period's
 * @param confirmSkip old confirmarPulo
 * @param settle settle the hour bank (old quitar: positivo|negativo|ambos -> positive|negative|both); null = transfer
 * @param publish publish documents to sign in the app (old publicar)
 */
public record ClosureCloseDTO(
        @NotNull(message = "Informe a empresa.") @Positive(message = "Empresa inválida.") Integer companyId,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDate start,
        LocalDate end,
        Boolean confirmSkip,
        SettleMode settle,
        @Valid Publish publish) {

    /** old publicar: espelho (time card of each employee), anexos (at most 10 are published) */
    public record Publish(
            Boolean timeCard, @Valid @Size(max = 100, message = "Anexos demais.") List<Attachment> attachments) {}

    /** old anexos[]: titulo, nome, html, base64 (PDF/DOCX/HTML file) */
    public record Attachment(
            @Size(max = 300, message = "Título grande demais.") String title,
            @Size(max = 300, message = "Nome do arquivo grande demais.") String name,
            String html,
            String base64) {}
}
