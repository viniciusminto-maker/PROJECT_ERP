package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.Roles;
import java.util.List;

/**
 * Who does a PPE operation: the session credentials and the login written in the movements, stock transactions and
 * inventories ("gestor <name>" in the manager app, as before).
 */
public record PpeCaller(CredentialsDTO credentials, String login) {

    /** the session's own login (cut to 80; "sistema" without one) */
    public static PpeCaller of(CredentialsDTO credentials) {
        String login = credentials.login() == null || credentials.login().isBlank() ? "sistema" : credentials.login();
        return new PpeCaller(credentials, PpeRules.clip(login, PpeRules.LOGIN_MAX));
    }

    /** the manager app: the same credentials, the manager's name as the login */
    public PpeCaller asManager(String managerName) {
        return new PpeCaller(
                credentials, PpeRules.clip("gestor " + (managerName == null ? "" : managerName), PpeRules.LOGIN_MAX));
    }

    /** null = every company of the tenant */
    public List<Integer> companyIds() {
        return credentials.companyIds();
    }

    public boolean canReachCompany(Integer companyId) {
        return credentials.canReachCompany(companyId);
    }

    public boolean device() {
        return credentials.device();
    }

    /** a device logged with the warehouse credential (X-Almox) */
    public boolean warehouseLogin() {
        return credentials.device()
                && credentials.roles() != null
                && credentials.roles().contains(Roles.ROLE_WAREHOUSE);
    }

    public String clientIp() {
        return credentials.clientIp();
    }
}
