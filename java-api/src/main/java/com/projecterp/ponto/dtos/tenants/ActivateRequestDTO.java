package com.projecterp.ponto.dtos.tenants;

import com.projecterp.ponto.enums.ActivationReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** activation of a cancelled tenant: the reason, the document that releases it and an optional attachment */
public record ActivateRequestDTO(
        ActivationReason reason,
        @Size(max = 5000, message = "Documentação grande demais.") String document,
        @Valid AttachmentDTO attachment) {}
