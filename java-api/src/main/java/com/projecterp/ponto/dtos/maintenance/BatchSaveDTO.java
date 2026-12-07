package com.projecterp.ponto.dtos.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** a batch (saved group of persons) by name, kept with up to 30 characters; a batch with the same name is replaced */
public record BatchSaveDTO(
        @NotBlank(message = "Dê um nome ao lote (até 30 letras).") @Size(max = 200, message = "Nome grande demais.")
                String name,
        @NotEmpty(message = "Marque pelo menos um colaborador.")
                @Size(max = 10000, message = "Colaboradores demais num lote só.")
                List<Integer> personIds) {}
