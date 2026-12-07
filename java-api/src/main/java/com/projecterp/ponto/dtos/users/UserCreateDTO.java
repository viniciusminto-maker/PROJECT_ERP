package com.projecterp.ponto.dtos.users;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * A new panel user. tenant only counts for the master (the others create in their own tenant); password empty = the API
 * generates one (master only); master/manageUsers only the master grants.
 */
public record UserCreateDTO(
        @Size(max = 100, message = "Login inválido.") String login,
        @Size(max = 50, message = "Base inválida.") String tenant,
        @Size(max = 200, message = "Senha grande demais.") String password,
        Boolean master,
        Boolean manageUsers,
        @Size(max = 500, message = "Empresas demais.") List<Integer> companyIds) {}
