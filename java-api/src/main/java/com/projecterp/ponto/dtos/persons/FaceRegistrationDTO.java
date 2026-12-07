package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * a face registered offline in the app: the person, the grant (from the HR login or from the people manager), the
 * photo, the descriptors, force (twins) and when it was done (log only)
 */
public record FaceRegistrationDTO(
        Integer personId,
        @Size(max = 200, message = "Autorização inválida.") String grant,
        @Size(max = 20_000_000, message = "Foto grande demais.") String imageBase64,
        @Size(max = 64, message = "Amostras demais.") List<List<Double>> descriptors,
        Boolean force,
        @Size(max = 60, message = "Data inválida.") String doneAt) {}
