package com.projecterp.ponto.services.nr1;

import com.projecterp.ponto.dao.nr1.Nr1KeysDAO;
import com.projecterp.ponto.dtos.nr1.Nr1ActivationDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyChangeDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyCompanyDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyTenantDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Settings -> NR-1 (master only, @Secured on the controller): the NR-1 key of EVERY tenant on one screen. Tenants that
 * share the same database/schema are shown together; a change switches one company or every company of a tenant, with
 * the same rules and records as the per-company switch (Nr1SettingsService).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Nr1KeyService {
    /** the path value that means "every company of the tenant" */
    public static final String ALL_COMPANIES = "all";

    private final Nr1KeysDAO keys;

    /** a group of tenants of the same database/schema, in the configured order */
    private record Group(String key, List<String> ids, List<String> names) {}

    /** every tenant group with its companies; a database that cannot be read shows the error and no companies */
    public List<Nr1KeyTenantDTO> tenants(CredentialsDTO who) {
        List<Nr1KeyTenantDTO> out = new ArrayList<>();
        for (Group g : groups()) {
            String first = g.ids().getFirst();
            List<Nr1KeyCompanyDTO> companies = List.of();
            String error = null;
            try {
                companies = keys.companiesWithCounts(first);
            } catch (RuntimeException e) {
                log.warn("NR-1 keys: tenant {} unreachable: {}", first, ExUtils.formatEx(e));
                error = "base inacessível";
            }
            out.add(new Nr1KeyTenantDTO(
                    first,
                    List.copyOf(g.ids()),
                    String.join(" / ", g.names()),
                    g.key().replace("|", " / "),
                    g.ids().contains(who.tenant()),
                    companies,
                    error));
        }
        return out;
    }

    private List<Group> groups() {
        Map<String, Group> m = new LinkedHashMap<>();
        for (Nr1KeysDAO.TenantRow t : keys.tenants()) {
            Group g =
                    m.computeIfAbsent(keys.tenantKey(t.id()), k -> new Group(k, new ArrayList<>(), new ArrayList<>()));
            g.ids().add(t.id());
            g.names().add(t.label());
        }
        return new ArrayList<>(m.values());
    }

    /** switches one company (company = its id) or every company (company = "all") of a tenant */
    public Nr1KeyChangeDTO save(String tenantId, String company, Nr1ActivationDTO body, CredentialsDTO who) {
        if (!keys.tenantExists(tenantId)) throw new NotFoundException("Base não encontrada.");
        boolean all = ALL_COMPANIES.equals(company);
        boolean active = body.switchingOn();
        String legalBasis = Nr1SettingsService.legalBasis(body);
        Nr1SettingsService.Responsible responsible = Nr1SettingsService.checkActivation(body, active, legalBasis);
        List<Integer> ids = keys.activeCompanyIds(tenantId, all ? null : companyId(company));
        if (ids.isEmpty()) throw new NotFoundException("Empresa não encontrada.");
        keys.saveCompanies(
                tenantId,
                ids,
                active,
                legalBasis,
                who.login(),
                who.clientIp(),
                id -> Nr1SettingsService.acknowledgement(tenantId, id, active, legalBasis, responsible, who),
                id -> Nr1SettingsService.logText(
                        active, "BASE " + tenantId + " EMPRESA " + id, who.login(), responsible, legalBasis));
        log.info("NR-1 {} for {} company(ies) of {} by {}", active ? "on" : "off", ids.size(), tenantId, who.login());
        String target = all ? ids.size() + " empresa(s) da base" : "a empresa";
        return new Nr1KeyChangeDTO(
                ids.size(),
                active
                        ? "NR-1 ligado para " + target + ". As próximas batidas com rosto passam a gerar leitura."
                        : "NR-1 desligado para " + target + ": a feição deixa de ser lida e guardada.");
    }

    /** the company of the path (digits; too large = not found) */
    private static Integer companyId(String company) {
        try {
            return Integer.valueOf(company);
        } catch (NumberFormatException e) {
            throw new NotFoundException("Empresa não encontrada.");
        }
    }
}
