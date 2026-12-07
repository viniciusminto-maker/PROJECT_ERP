package com.projecterp.ponto.dtos.devices;

import jakarta.validation.constraints.Size;
import java.util.List;

/** a new device: name (required), tenant (master only), location, companies (a restricted user: only theirs) */
public record DeviceCreateDTO(
        @Size(max = 300, message = "Nome grande demais.") String name,
        @Size(max = 50, message = "Base inválida.") String tenant,
        @Size(max = 300, message = "Local grande demais.") String location,
        @Size(max = 500, message = "Empresas demais.") List<Integer> companyIds) {}
