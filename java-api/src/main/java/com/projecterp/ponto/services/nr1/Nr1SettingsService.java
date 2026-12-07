package com.projecterp.ponto.services.nr1;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.nr1.Nr1DAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ActivationDTO;
import com.projecterp.ponto.dtos.nr1.Nr1CompaniesDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TermDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.HashUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The NR-1 key per company (compliance review of 15/10/2026, item 0): OFF BY DEFAULT. Without a row in
 * nr1_empresas_api (or ck_ativo = false) the face at punch time is neither read nor stored for that company and the
 * monitor does not show its employees. Switching on needs the master user, the written legal basis and the responsible
 * person (name + CPF) who accepts the term; every change is recorded (immutable acknowledgement with a SHA-256 of what
 * was accepted, and the operations log, in the same transaction: no change without its log). Also the rules the all-tenants screen (Nr1KeyService) shares.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Nr1SettingsService {
    public static final String TERM_VERSION = "NR1-ATIV-1";
    public static final String TERM =
            "Declaro, como responsável pela ativação do módulo NR-1 nesta empresa, que: (1) existe base legal escrita"
                    + " para o tratamento (LGPD, art. 11) e a avaliação de impacto foi aprovada pelo encarregado de dados"
                    + " (DPO); (2) os colaboradores foram informados antes do início; (3) o índice emocional é dado pessoal"
                    + " SENSÍVEL, de uso restrito, apoio à avaliação de riscos psicossociais e NÃO é diagnóstico; (4) assumo"
                    + " a responsabilidade por esta ativação, registrada com meu nome, CPF, data, hora e endereço de acesso.";

    /** the signed text of a switch-off (no term) */
    static final String SWITCH_OFF = "DESLIGAMENTO";

    /** minimum length of the legal basis to switch on */
    static final int MIN_LEGAL_BASIS = 10;

    /** minimum length of the responsible person's full name */
    static final int MIN_NAME = 5;

    /** stored length of the responsible person's name */
    static final int NAME_LENGTH = 120;

    /** the operations log observation is cut at this length */
    static final int LOG_LENGTH = 4000;

    static final String LOG_TABLE = "NR1_EMPRESAS_API";

    private final Nr1DAO nr1;
    private final AuditDAO audit;

    /** the checked responsible person: name in upper case (up to 120) and the CPF digits */
    public record Responsible(String name, String cpf) {}

    public Nr1TermDTO term() {
        return new Nr1TermDTO(TERM_VERSION, TERM);
    }

    /** the companies the caller reaches, with their key */
    @Transactional(readOnly = true)
    public Nr1CompaniesDTO companies(CredentialsDTO who) {
        return new Nr1CompaniesDTO(who.master(), nr1.companies(who.companyIds()));
    }

    /** switches the NR-1 of one company of the session's tenant (master only) */
    @Transactional
    public MessageDTO saveCompany(int companyId, Nr1ActivationDTO body, CredentialsDTO who) {
        if (!who.master())
            throw new ForbiddenException("Somente o usuário master pode ligar ou desligar o NR-1.", "FORBIDDEN");
        boolean active = body.switchingOn();
        String legalBasis = legalBasis(body);
        Responsible responsible = checkActivation(body, active, legalBasis);
        if (!nr1.companyExists(companyId)) throw new NotFoundException("Empresa não encontrada.");
        nr1.saveCompany(companyId, active, legalBasis, who.login());
        nr1.saveAcknowledgement(acknowledgement(who.tenant(), companyId, active, legalBasis, responsible, who));
        audit.log(who, "U", LOG_TABLE, logText(active, "EMPRESA " + companyId, who.login(), responsible, legalBasis));
        log.info("NR-1 {} for company {} by {}", active ? "on" : "off", companyId, who.login());
        return new MessageDTO(
                active
                        ? "NR-1 ligado para a empresa."
                        : "NR-1 desligado para a empresa: a feição deixa de ser lida e guardada.");
    }

    /* ---------------- rules shared with the all-tenants screen ---------------- */

    /** the legal basis as sent, trimmed like before (JS trim: NBSP and other Unicode spaces too; "" when absent) */
    static String legalBasis(Nr1ActivationDTO body) {
        return TextUtils.trimSpacesOrEmpty(body.legalBasis());
    }

    /**
     * switching on needs the legal basis; on and off need the responsible person identified (full name, valid CPF);
     * on needs the term accepted. The checked responsible person.
     */
    static Responsible checkActivation(Nr1ActivationDTO body, boolean active, String legalBasis) {
        if (active && legalBasis.length() < MIN_LEGAL_BASIS)
            throw new BusinessException("Para ligar o NR-1, informe a base legal e a avaliação de impacto aprovada"
                    + " (mínimo 10 caracteres).");
        String name = TextUtils.trimSpacesOrEmpty(body.responsibleName()).replaceAll("\\s+", " ");
        String cpf = CpfUtils.digits(body.responsibleCpf());
        if (name.length() < MIN_NAME || !name.contains(" "))
            throw new BusinessException(
                    "Informe o nome completo do responsável pela " + (active ? "ativação" : "desativação") + ".");
        if (!CpfUtils.isValid(cpf)) throw new BusinessException("Informe um CPF válido do responsável.");
        if (active && !Boolean.TRUE.equals(body.termAccepted()))
            throw new BusinessException("Para ligar o NR-1, o responsável precisa ler e aceitar o termo de ciência.");
        String upper = name.toUpperCase(Locale.ROOT);
        return new Responsible(upper.length() > NAME_LENGTH ? upper.substring(0, NAME_LENGTH) : upper, cpf);
    }

    /** the immutable acknowledgement row, with the SHA-256 of everything that was accepted */
    static Nr1DAO.Acknowledgement acknowledgement(
            String tenant, int companyId, boolean active, String legalBasis, Responsible r, CredentialsDTO who) {
        LocalDateTime when = LocalDateTime.now(Constants.ZONE).withNano(0);
        String signed = String.join(
                "|",
                TERM_VERSION,
                active ? TERM : SWITCH_OFF,
                r.name(),
                r.cpf(),
                who.login(),
                Integer.toString(companyId),
                tenant,
                legalBasis,
                when.toString());
        return new Nr1DAO.Acknowledgement(
                when,
                tenant,
                companyId,
                active,
                who.login(),
                r.name(),
                r.cpf(),
                legalBasis,
                TERM_VERSION,
                active ? TERM : null,
                HashUtils.sha256Hex(signed),
                who.clientIp());
    }

    /** the operations log text of a switch (target = "EMPRESA 3" or "BASE x EMPRESA 3") */
    static String logText(boolean active, String target, String login, Responsible r, String legalBasis) {
        String text = "NR-1 " + (active ? "LIGADO" : "DESLIGADO") + " " + target + " POR " + login + " - RESPONSAVEL "
                + r.name() + " CPF " + CpfUtils.mask(r.cpf()) + (active ? " - BASE LEGAL: " + legalBasis : "");
        return text.length() > LOG_LENGTH ? text.substring(0, LOG_LENGTH) : text;
    }
}
