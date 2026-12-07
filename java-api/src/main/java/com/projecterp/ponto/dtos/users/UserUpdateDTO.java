package com.projecterp.ponto.dtos.users;

import jakarta.validation.constraints.Size;
import java.util.List;

/** tenant/master/manageUsers: master only (null = keep); companyIds replaces the released companies */
public record UserUpdateDTO(
        @Size(max = 50, message = "Base inválida.") String tenant,
        Boolean master,
        Boolean manageUsers,
        @Size(max = 500, message = "Empresas demais.") List<Integer> companyIds) {}
