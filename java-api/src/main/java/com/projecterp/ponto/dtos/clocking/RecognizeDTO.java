package com.projecterp.ponto.dtos.clocking;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * POST /api/clocking/recognize (old descriptor, descriptors, busca): one face descriptor (128 numbers) or several; search
 * = the manager face search of the PPE screen (lists the most similar people; ignored on a device).
 */
public record RecognizeDTO(
        @Size(max = 128, message = "Leitura do rosto inválida.") List<Double> descriptor,
        @Size(max = 20, message = "Leitura do rosto inválida.") List<List<Double>> descriptors,
        Boolean search) {}
