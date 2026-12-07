package com.projecterp.ponto.dtos.credential;

import jakarta.validation.constraints.Size;
import java.util.List;

/** the employee just recognized, the other links of the same person (double link by CPF) and the face read now */
public record CredentialRequestDTO(
        Long employeeId,
        @Size(max = 20, message = "Vínculos demais.") List<Long> linkedEmployeeIds,
        @Size(max = 200, message = "Leitura do rosto inválida.") List<Double> faceDescriptor) {}
