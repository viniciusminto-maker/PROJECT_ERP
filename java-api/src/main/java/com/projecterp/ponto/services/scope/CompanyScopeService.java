package com.projecterp.ponto.services.scope;

import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The company scope of the migrated modules (the legacy Auth.scope, "escopo.js"), checked in the service because the
 * Spring filter only checks ?companyId=. Same rules and messages as before:
 *   - a company sent in the body has to be one of the caller's companies;
 *   - a restricted caller cannot create companies;
 *   - every person (pk in the path, in the body or in a list) has to belong to one of the caller's companies;
 *   - a device asking for an employee's data needs the employee credential (X-Colaborador) covering that person.
 * A caller with every company of the tenant (companyIds == null) passes the company checks.
 */
@Service
public class CompanyScopeService {
    public static final String COMPANY_DENIED = "Seu usuário não tem acesso a esta empresa.";
    public static final String PERSON_DENIED = "Seu usuário não tem acesso a este colaborador (é de outra empresa).";
    public static final String CREATE_COMPANY_DENIED =
            "Seu usuário é restrito a algumas empresas e não pode criar empresas novas.";
    public static final String EMPLOYEE_CREDENTIAL_DENIED =
            "Reconheça o rosto de novo para ver ou pedir algo deste colaborador.";

    private final CompanyScopeDAO scope;

    public CompanyScopeService(CompanyScopeDAO scope) {
        this.scope = scope;
    }

    /** a company id (body) the caller has to reach; null = nothing asked */
    public void checkCompany(CredentialsDTO who, Integer companyId) {
        if (companyId != null && !who.canReachCompany(companyId))
            throw new ForbiddenException(COMPANY_DENIED, "COMPANY_FORBIDDEN");
    }

    /** a company CODE sent in a person's body (empresa = cd_cod_tb_01050); an unknown code is the service's 422 */
    @Transactional(readOnly = true)
    public void checkCompanyCode(CredentialsDTO who, Integer companyCode) {
        if (who.companyIds() == null || companyCode == null) return;
        Integer id = scope.companyIdByCode(companyCode == 0 ? -1 : companyCode);
        if (id != null) checkCompany(who, id);
    }

    /** a restricted caller cannot create a company */
    public void checkCanCreateCompany(CredentialsDTO who) {
        if (who.companyIds() != null) throw new ForbiddenException(CREATE_COMPANY_DENIED, "COMPANY_FORBIDDEN");
    }

    public void checkPerson(CredentialsDTO who, Integer personId) {
        if (personId != null) checkPersons(who, Set.of(personId));
    }

    /** every person has to be in the caller's companies (non-positive and null ids are ignored, like before) */
    @Transactional(readOnly = true)
    public void checkPersons(CredentialsDTO who, Collection<Integer> personIds) {
        if (who.companyIds() == null || personIds == null) return;
        Set<Integer> ids = new LinkedHashSet<>();
        for (Integer id : personIds) if (id != null && id > 0) ids.add(id);
        if (ids.isEmpty()) return;
        if (scope.countOutside(ids, who.companyIds()) != 0)
            throw new ForbiddenException(PERSON_DENIED, "COMPANY_FORBIDDEN");
    }

    /**
     * A device reading or writing one employee's data: the employee credential has to cover the person. employeeIds
     * null = not enforced (EMPLOYEE_CREDENTIAL_MODE=aviso); a panel session is not a device and passes.
     */
    public void checkEmployeeCredential(CredentialsDTO who, Integer personId) {
        if (!who.device() || personId == null || personId <= 0 || who.employeeIds() == null) return;
        if (!who.employeeIds().contains(personId.longValue()))
            throw new ForbiddenException(EMPLOYEE_CREDENTIAL_DENIED, "EMPLOYEE_CREDENTIAL");
    }

    /** person scope + employee credential, the usual pair of an app route */
    public void checkEmployee(CredentialsDTO who, Integer personId) {
        checkEmployeeCredential(who, personId);
        checkPerson(who, Objects.requireNonNullElse(personId, 0));
    }

    /** the employee of a punch row has to be in the caller's companies (unknown punch: the service answers 404) */
    @Transactional(readOnly = true)
    public void checkPunch(CredentialsDTO who, long punchId) {
        if (who.companyIds() == null) return;
        Integer employee = scope.employeeOfPunch(punchId);
        if (employee != null) checkPerson(who, employee);
    }
}
