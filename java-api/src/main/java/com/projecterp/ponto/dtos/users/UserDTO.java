package com.projecterp.ponto.dtos.users;

import java.time.LocalDateTime;
import java.util.List;

/** a panel user in the management screen; companyIds = companies released in the user's tenant (empty = all) */
public record UserDTO(
        Integer id,
        String login,
        String tenant,
        boolean active,
        boolean master,
        boolean manageUsers,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        List<Integer> companyIds) {}
