package com.projecterp.ponto.services.registrations;

import static com.projecterp.ponto.services.registrations.RegistrationRules.digits;
import static com.projecterp.ponto.services.registrations.RegistrationRules.invalid;
import static com.projecterp.ponto.services.registrations.RegistrationRules.text;

import com.projecterp.ponto.dao.registrations.CompaniesDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.registrations.CompanyDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveResultDTO;
import com.projecterp.ponto.dtos.registrations.FileDTO;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Companies (Registrations -> Companies): list (the caller's companies), detail, logo, create, save and delete (only
 * without active employees). Documents and CEP are stored with digits only (AFD/AEJ read them like that); another
 * company with the same CNPJ/CPF is allowed (works, branches) and only warned. A caller restricted to some companies
 * reaches only those and cannot create companies (the legacy escopo.js rules).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CompaniesService {
    /** the largest logo accepted */
    static final int MAX_LOGO_BYTES = 5 * 1024 * 1024;

    /** the address is stored as "street, number" */
    private static final Pattern ADDRESS = Pattern.compile("^(.*?),\\s*([^,]*)\\z");

    private final CompaniesDAO companies;
    private final RegistrationLookupsDAO lookups;
    private final CompanyScopeService scope;

    /** what is stored after the checks (the logo: null = keep, empty = remove) */
    record ValidCompany(CompaniesDAO.CompanyValues values, byte[] logo, boolean cnpj, String document) {}

    @Transactional(readOnly = true)
    public List<CompanyDTO> list(CredentialsDTO who) {
        return companies.list(who.companyIds()).stream()
                .map(CompaniesService::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public CompanyDTO getById(int id, CredentialsDTO who) {
        scope.checkCompany(who, id);
        CompaniesDAO.CompanyRow r = companies.find(id);
        if (r == null) throw new NotFoundException("Empresa não encontrada.");
        return toDTO(r);
    }

    /** the logo (PNG or JPEG, by its first bytes) */
    @Transactional(readOnly = true)
    public FileDTO logo(int id, CredentialsDTO who) {
        scope.checkCompany(who, id);
        byte[] b = companies.logo(id);
        if (b == null || b.length == 0) throw new NotFoundException("Logo não encontrado.");
        boolean png = b.length > 1 && (b[0] & 255) == 0x89 && (b[1] & 255) == 0x50;
        return new FileDTO("logo", png ? "image/png" : "image/jpeg", b);
    }

    @Transactional
    public CompanySaveResultDTO create(CompanySaveDTO body, CredentialsDTO who) {
        scope.checkCanCreateCompany(who);
        ValidCompany v = validate(body, 0);
        CompaniesDAO.CompanyValues values = withDefaultPeriod(v.values());
        int id = companies.insert(values, v.logo() == null || v.logo().length == 0 ? null : v.logo());
        log.info("Company {} created by {}", id, who.login());
        return new CompanySaveResultDTO(id, "Empresa cadastrada com sucesso.", sameDocumentWarning(v, id));
    }

    @Transactional
    public CompanySaveResultDTO update(int id, CompanySaveDTO body, CredentialsDTO who) {
        scope.checkCompany(who, id);
        if (!companies.exists(id)) throw new NotFoundException("Empresa não encontrada.");
        ValidCompany v = validate(body, id);
        companies.update(id, v.values());
        if (v.logo() != null) companies.updateLogo(id, v.logo().length == 0 ? null : v.logo());
        return new CompanySaveResultDTO(id, "Empresa atualizada com sucesso.", sameDocumentWarning(v, id));
    }

    @Transactional
    public MessageDTO delete(int id, CredentialsDTO who) {
        scope.checkCompany(who, id);
        int n = lookups.countActiveEmployees(RegistrationType.COMPANY, id);
        if (n != 0)
            throw new BusinessException(
                    "Não é possível excluir: " + n + " pessoa(s) ativa(s) estão nesta empresa. Transfira-as antes.");
        companies.markDeleted(id);
        return new MessageDTO("Empresa excluída.");
    }

    /* ---------------- steps ---------------- */

    static CompanyDTO toDTO(CompaniesDAO.CompanyRow r) {
        String cnpj = RegistrationRules.cnpjChars(r.cnpj());
        String cpf = digits(r.cpf());
        String address = r.address() == null ? "" : r.address();
        Matcher m = ADDRESS.matcher(address);
        boolean split = m.find();
        return new CompanyDTO(
                r.id(),
                r.code(),
                orEmpty(r.legalName()),
                orEmpty(r.tradeName()),
                !cnpj.isEmpty() ? "CNPJ" : !cpf.isEmpty() ? "CPF" : "CNPJ",
                !cnpj.isEmpty()
                        ? RegistrationRules.formatCnpj(cnpj)
                        : !cpf.isEmpty() ? RegistrationRules.formatCpf(cpf) : "",
                orEmpty(r.cei()),
                digits(r.caepf()),
                digits(r.cno()),
                orEmpty(r.stateRegistration()),
                digits(r.zipCode()),
                split ? m.group(1) : address,
                split ? m.group(2) : "",
                orEmpty(r.complement()),
                orEmpty(r.district()),
                r.cityId(),
                orEmpty(r.city()),
                orEmpty(r.state()),
                r.phone() == null ? "" : r.phone().trim(),
                orEmpty(r.receiptMessage()),
                r.periodStart() == null ? null : r.periodStart().toLocalDate(),
                r.periodEnd() == null ? null : r.periodEnd().toLocalDate(),
                r.hasLogo(),
                r.activeEmployees());
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    /** the checks of the screen, in the same order and with the same messages */
    ValidCompany validate(CompanySaveDTO b, int id) {
        if (!RegistrationRules.validCode(b.code()))
            throw invalid("Informe o código da empresa (número maior que zero).", "code");
        String legalName = text(b.legalName(), 200);
        if (legalName == null) throw invalid("Informe a razão social.", "legalName");
        boolean cnpj = !"CPF".equals(b.documentType());
        String type = cnpj ? "CNPJ" : "CPF";
        String doc = cnpj ? RegistrationRules.cnpjChars(b.document()) : digits(b.document());
        if (doc.isEmpty()) throw invalid("Informe o " + type + ".", "document");
        String caepf = digits(b.caepf());
        String cno = digits(b.cno());
        if (!caepf.isEmpty() && caepf.length() != 14) throw invalid("O CAEPF tem 14 números.", "caepf");
        if (!cno.isEmpty() && cno.length() != 12) throw invalid("O CNO tem 12 números.", "cno");
        if (cnpj && !RegistrationRules.isValidCnpj(doc))
            throw invalid("CNPJ inválido. Confira os números digitados.", "document");
        if (!cnpj && !CpfUtils.isValid(doc)) throw invalid("CPF inválido. Confira os números digitados.", "document");
        String zip = digits(b.zipCode());
        if (!zip.isEmpty() && zip.length() != 8) throw invalid("CEP deve ter 8 números.", "zipCode");
        if (companies.codeInUse(b.code(), id))
            throw invalid("Já existe outra empresa com o código " + b.code() + ".", "code");
        if (b.periodStart() != null && b.periodEnd() != null && b.periodStart().isAfter(b.periodEnd()))
            throw invalid("A data inicial do período não pode ser maior que a final.", "periodStart", "periodEnd");
        byte[] logo = logo(b);
        String message = text(b.hourBankReceiptMessage(), 300);
        CompaniesDAO.CompanyValues values = new CompaniesDAO.CompanyValues(
                cityId(b),
                b.code(),
                legalName,
                text(b.tradeName(), 200),
                address(b),
                text(b.district(), 200),
                text(b.complement(), 100),
                text(digits(b.phone()), 9),
                zip.isEmpty() ? null : zip,
                cnpj ? doc : null,
                text(b.stateRegistration(), 30),
                cnpj ? null : doc,
                text(b.cei(), 30),
                message == null ? "" : message,
                b.periodStart(),
                b.periodEnd(),
                caepf.isEmpty() ? null : caepf,
                cno.isEmpty() ? null : cno);
        return new ValidCompany(values, logo, cnpj, doc);
    }

    /** the city chosen or, without it, the one with the typed name in the state; 0 without a name stays 0 (legacy) */
    private Integer cityId(CompanySaveDTO b) {
        if (b.cityId() != null && b.cityId() != 0) return b.cityId();
        String city = b.city() == null ? "" : b.city().trim();
        String state = b.state() == null ? "" : b.state().toUpperCase(Locale.ROOT);
        if (city.isEmpty() || state.isEmpty()) return b.cityId();
        return companies.cityIdByName(state.length() > 2 ? state.substring(0, 2) : state, city);
    }

    /** "street, number" */
    private static String address(CompanySaveDTO b) {
        List<String> parts = new ArrayList<>();
        String street = text(b.address(), 180);
        String number = text(b.number(), 15);
        if (street != null) parts.add(street);
        if (number != null) parts.add(number);
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    /** null = keep the logo; empty = remove it; else the new logo (up to 5 MB) */
    private static byte[] logo(CompanySaveDTO b) {
        if (Boolean.TRUE.equals(b.removeLogo())) return new byte[0];
        if (b.logoBase64() == null || b.logoBase64().isEmpty()) return null;
        byte[] x = EncryptUtils.decodeLenient(b.logoBase64().replaceFirst("^data:[^;]+;base64,", ""));
        if (x.length > MAX_LOGO_BYTES) throw invalid("O logo deve ter no máximo 5 MB.", "logo");
        return x.length == 0 ? null : x;
    }

    /** a new company without a period: the current month */
    private static CompaniesDAO.CompanyValues withDefaultPeriod(CompaniesDAO.CompanyValues v) {
        LocalDate today = DateUtils.todayDate();
        LocalDate start = v.periodStart() != null ? v.periodStart() : today.withDayOfMonth(1);
        LocalDate end = v.periodEnd() != null ? v.periodEnd() : today.withDayOfMonth(today.lengthOfMonth());
        return new CompaniesDAO.CompanyValues(
                v.cityId(),
                v.code(),
                v.legalName(),
                v.tradeName(),
                v.address(),
                v.district(),
                v.complement(),
                v.phone(),
                v.zipCode(),
                v.cnpj(),
                v.stateRegistration(),
                v.cpf(),
                v.cei(),
                v.receiptMessage(),
                start,
                end,
                v.caepf(),
                v.cno());
    }

    /** another active company with the same CNPJ/CPF is allowed: only a warning */
    private String sameDocumentWarning(ValidCompany v, int id) {
        List<String> names = companies.sameDocument(v.cnpj(), id, v.document());
        if (names.isEmpty()) return null;
        String type = v.cnpj() ? "CNPJ" : "CPF";
        return "Atenção: o mesmo " + type + " também está na(s) empresa(s) " + String.join("; ", names)
                + ". Foi gravado assim mesmo; para diferenciar no AFD/AEJ use o CAEPF ou o CNO.";
    }
}
