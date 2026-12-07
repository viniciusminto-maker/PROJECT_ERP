package com.projecterp.ponto.dtos.users;

import com.projecterp.ponto.dtos.auth.TenantInfo;
import java.util.List;

/** the users the caller may manage, the tenants it may choose and whether it is an administrator (master) */
public record UsersPageDTO(List<UserDTO> items, List<TenantInfo> tenants, boolean admin) {}
