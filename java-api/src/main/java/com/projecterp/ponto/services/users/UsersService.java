package com.projecterp.ponto.services.users;

import com.projecterp.ponto.dao.auth.TenantDirectoryDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.auth.TenantInfo;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.users.NewPasswordDTO;
import com.projecterp.ponto.dtos.users.NewPasswordRequestDTO;
import com.projecterp.ponto.dtos.users.UserCreateDTO;
import com.projecterp.ponto.dtos.users.UserCreatedDTO;
import com.projecterp.ponto.dtos.users.UserDTO;
import com.projecterp.ponto.dtos.users.UserUpdateDTO;
import com.projecterp.ponto.dtos.users.UsersPageDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.PasswordPolicy;
import com.projecterp.ponto.security.Passwords;
import com.projecterp.ponto.services.auth.PasswordService;
import com.projecterp.ponto.services.auth.SessionService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Who manages whom (03/11/2026), on top of the role ROLE_USERS_MANAGE (master or "manage users"):
 *   - administrator (master): every tenant; the ONLY one who creates, promotes or changes an administrator;
 *   - a user of a tenant: creates and manages users ONLY of their own tenant, never an administrator nor another
 *     manager;
 *   - a user restricted to companies: only people of their companies, and only releases companies they reach.
 * Every change of tenant, administrator flag or companies ends the sessions of the changed user.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UsersService {
    static final String ADMIN_ONLY = "Somente administradores criam ou alteram administradores.";
    static final String ADMIN_LOGIN = "admin";
    static final int GENERATED_PASSWORD_LENGTH = 12;
    private static final Pattern LOGIN = Pattern.compile("^[a-z0-9._-]{3,100}\\z");

    private final UsersDAO users;
    private final TenantDirectoryDAO tenants;
    private final SessionService sessions;
    private final PasswordService passwords;

    /** a user to manage: the row plus the companies released in its tenant */
    record Target(UsersDAO.UserRow user, List<Integer> companyIds) {}

    /* ---------------------------------------------------------------- list */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public UsersPageDTO list(CredentialsDTO who) {
        List<UsersDAO.UserRow> rows = users.list(who.master() ? null : who.tenant());
        Map<Integer, List<Integer>> companies = companiesInOwnTenant(rows);
        List<UserDTO> items = new ArrayList<>();
        for (UsersDAO.UserRow u : rows) {
            List<Integer> released = companies.getOrDefault(u.id(), List.of());
            if (who.companyIds() != null
                    && (released.isEmpty() || !who.companyIds().containsAll(released)))
                continue; // restricted: only people of their companies
            items.add(new UserDTO(
                    u.id(),
                    u.login(),
                    u.tenant(),
                    u.active(),
                    u.master(),
                    u.manageUsers(),
                    u.createdAt(),
                    u.lastLoginAt(),
                    released));
        }
        return new UsersPageDTO(items, choosableTenants(who), who.master());
    }

    private Map<Integer, List<Integer>> companiesInOwnTenant(List<UsersDAO.UserRow> rows) {
        Map<Integer, String> tenantOf = new LinkedHashMap<>();
        for (UsersDAO.UserRow u : rows) tenantOf.put(u.id(), u.tenant());
        Map<Integer, List<Integer>> out = new LinkedHashMap<>();
        if (tenantOf.isEmpty()) return out;
        for (UsersDAO.UserCompanyRow c : users.companiesOf(tenantOf.keySet()))
            if (c.tenant().equals(tenantOf.get(c.userId())))
                out.computeIfAbsent(c.userId(), k -> new ArrayList<>()).add(c.companyId());
        return out;
    }

    private List<TenantInfo> choosableTenants(CredentialsDTO who) {
        if (who.master()) return tenants.list();
        TenantInfo own = tenants.find(who.tenant());
        return List.of(new TenantInfo(who.tenant(), own == null ? who.tenant() : own.label()));
    }

    /* ---------------------------------------------------------------- create */
    @Transactional(transactionManager = "masterTransactionManager")
    public UserCreatedDTO create(UserCreateDTO body, CredentialsDTO who) {
        String login = body.login() == null ? "" : body.login().trim().toLowerCase(Locale.ROOT);
        String tenant = who.master() ? trim(body.tenant()) : who.tenant();
        boolean askedMaster = Boolean.TRUE.equals(body.master());
        if (!who.master() && askedMaster) throw new ForbiddenException(ADMIN_ONLY, "ADMIN_ONLY");
        checkCompaniesInReach(who, body.companyIds());
        String typed = body.password() == null ? "" : body.password();
        if (!typed.isEmpty()) passwords.checkNew(typed);
        String password = typed.isEmpty() ? PasswordPolicy.generate(GENERATED_PASSWORD_LENGTH) : typed;
        if (!LOGIN.matcher(login).find())
            throw new BusinessException(
                    "Login inválido: use de 3 a 100 letras minúsculas, números, ponto, hífen ou sublinhado.");
        if (!tenants.exists(tenant)) throw new BusinessException("Escolha a base do usuário.");
        if (users.existsByLogin(login)) throw new ConflictException("Esse login já existe.", "LOGIN_TAKEN");
        boolean isMaster = who.master() && askedMaster;
        boolean manage = who.master() && Boolean.TRUE.equals(body.manageUsers());
        int id = users.insert(login, Passwords.hash(password), Passwords.off(password), tenant, isMaster, manage);
        List<Integer> companies = isMaster ? List.of() : validCompanies(body.companyIds());
        users.replaceCompanies(id, tenant, companies);
        log.info("User {} ({}) created by {}", login, tenant, who.login());
        return new UserCreatedDTO(id, login, typed.isEmpty() ? password : null, !typed.isEmpty(), companies.size());
    }

    /* ---------------------------------------------------------------- update */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO update(int id, UserUpdateDTO body, CredentialsDTO who) {
        Target t = target(id, "Usuário não encontrado.");
        checkInReach(who, t);
        if (!who.master() && Boolean.TRUE.equals(body.master())) throw new ForbiddenException(ADMIN_ONLY, "ADMIN_ONLY");
        checkCompaniesInReach(who, body.companyIds());
        String tenant = who.master() && !trim(body.tenant()).isEmpty()
                ? body.tenant().trim()
                : t.user().tenant();
        if (!tenants.exists(tenant)) throw new BusinessException("Base inválida.");
        boolean isMaster = who.master() && (body.master() == null ? t.user().master() : body.master());
        if (ADMIN_LOGIN.equals(t.user().login()) && !isMaster)
            throw new BusinessException("O usuário admin é o master de todas as bases e não pode perder esse acesso.");
        users.updateTenantAndMaster(id, tenant, isMaster);
        if (who.master() && body.manageUsers() != null) users.updateManageUsers(id, body.manageUsers());
        List<Integer> companies = isMaster ? List.of() : validCompanies(body.companyIds());
        users.replaceCompanies(id, tenant, companies);
        sessions.revokeAllOf(t.user().login());
        log.info("User {} changed by {}", t.user().login(), who.login());
        return new MessageDTO(
                isMaster
                        ? "Usuário é master: acessa todas as bases e empresas."
                        : !companies.isEmpty()
                                ? "Acesso liberado a " + companies.size() + " empresa(s) da base."
                                : "Acesso a todas as empresas da base.");
    }

    /* ---------------------------------------------------------------- someone else's password */
    @Transactional(transactionManager = "masterTransactionManager", noRollbackFor = ForbiddenException.class)
    public NewPasswordDTO newPassword(int id, NewPasswordRequestDTO body, CredentialsDTO who) {
        Target t = target(id, "não encontrado");
        checkInReach(who, t);
        String typed = body.password() == null ? "" : body.password();
        // whoever is not an administrator confirms their own password and types the temporary one (the API never
        // generates nor returns someone else's password for them)
        if (!who.master()) {
            passwords.confirmOwnPassword(who.login(), who.clientIp(), body.myPassword());
            if (typed.isEmpty())
                throw new BusinessException("Digite a senha provisória do usuário (ela não é gerada nem mostrada).");
        }
        log.info("NEW PASSWORD of {} set by {}", t.user().login(), who.login());
        if (!typed.isEmpty()) passwords.checkNew(typed);
        String password = typed.isEmpty() ? PasswordPolicy.generate(GENERATED_PASSWORD_LENGTH) : typed;
        users.setTemporaryPassword(id, Passwords.hash(password), Passwords.off(password));
        passwords.storePrevious(id, t.user().passwordHash());
        sessions.revokeAllOf(t.user().login());
        return new NewPasswordDTO(typed.isEmpty() ? password : null, !typed.isEmpty());
    }

    /* ---------------------------------------------------------------- deactivate / reactivate */
    @Transactional(transactionManager = "masterTransactionManager")
    public void deactivate(int id, CredentialsDTO who) {
        UsersDAO.UserRow u = users.byId(id);
        if (u == null) return; // nothing to deactivate: same answer as a success
        if (ADMIN_LOGIN.equals(u.login()))
            throw new BusinessException("O usuário admin (master) não pode ser desativado.");
        checkInReach(who, new Target(u, users.companiesIn(id, u.tenant())));
        if (u.login().equals(who.login())) throw new BusinessException("Você não pode desativar o próprio usuário.");
        users.setActive(id, false);
        sessions.revokeAllOf(u.login());
        log.info("User {} deactivated by {}", u.login(), who.login());
    }

    /** the user enters again with the password it had (the old sessions stay ended) */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO reactivate(int id, CredentialsDTO who) {
        Target t = target(id, "Usuário não encontrado.");
        checkInReach(who, t);
        UsersDAO.UserRow u = users.setActive(id, true);
        if (u == null) throw new NotFoundException("Usuário não encontrado.");
        log.info("User {} ({}) reactivated by {}", u.login(), u.tenant(), who.login());
        return new MessageDTO("Usuário " + u.login() + " reativado: já pode entrar com a senha que tinha.");
    }

    /* ---------------------------------------------------------------- rules */
    private Target target(int id, String notFound) {
        UsersDAO.UserRow u = users.byId(id);
        if (u == null) throw new NotFoundException(notFound);
        return new Target(u, users.companiesIn(id, u.tenant()));
    }

    /** IDOR check: can the caller manage this user? (403 with the reason) */
    static void checkInReach(CredentialsDTO who, Target t) {
        if (who.master()) return;
        UsersDAO.UserRow u = t.user();
        if (!u.tenant().equals(who.tenant())) throw new ForbiddenException("Usuário de outra base.", "OTHER_TENANT");
        if (u.master()) throw new ForbiddenException(ADMIN_ONLY, "ADMIN_ONLY");
        if (u.manageUsers())
            throw new ForbiddenException("Somente administradores alteram quem gerencia usuários.", "ADMIN_ONLY");
        if (who.companyIds() != null
                && (t.companyIds().isEmpty() || !who.companyIds().containsAll(t.companyIds())))
            throw new ForbiddenException("Usuário de empresa fora do seu acesso.", "COMPANY_FORBIDDEN");
    }

    /** companies asked by a restricted user: only theirs, and at least one */
    static void checkCompaniesInReach(CredentialsDTO who, List<Integer> asked) {
        if (who.master() || who.companyIds() == null) return;
        List<Integer> list = validCompanies(asked);
        if (list.isEmpty())
            throw new ForbiddenException(
                    "Escolha as empresas do novo usuário (só as que você acessa).", "COMPANY_REQUIRED");
        if (!who.companyIds().containsAll(list))
            throw new ForbiddenException("Empresa fora do seu acesso.", "COMPANY_FORBIDDEN");
    }

    /** without repetitions, zeros or nulls */
    static List<Integer> validCompanies(List<Integer> asked) {
        LinkedHashSet<Integer> out = new LinkedHashSet<>();
        if (asked != null) for (Integer c : asked) if (c != null && c != 0) out.add(c);
        return List.copyOf(out);
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
