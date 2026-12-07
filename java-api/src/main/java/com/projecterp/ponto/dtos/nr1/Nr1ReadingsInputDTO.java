package com.projecterp.ponto.dtos.nr1;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** readings sent by the app (only the first 20 are read) and the default source of all of them */
public record Nr1ReadingsInputDTO(
        @Valid @Size(max = 1000, message = "Leituras demais num envio só.") List<Nr1ReadingInputDTO> readings,
        @Size(max = 80, message = "Fonte grande demais.") String source) {

    public List<Nr1ReadingInputDTO> readingsOrEmpty() {
        return readings == null ? List.of() : readings;
    }
}
