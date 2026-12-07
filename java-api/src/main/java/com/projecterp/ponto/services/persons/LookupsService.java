package com.projecterp.ponto.services.persons;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.persons.LookupsDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.JustificationSaveDTO;
import com.projecterp.ponto.dtos.persons.JustificationSavedDTO;
import com.projecterp.ponto.dtos.persons.LookupCreateDTO;
import com.projecterp.ponto.dtos.persons.LookupCreatedDTO;
import com.projecterp.ponto.dtos.persons.LookupsDTO;
import com.projecterp.ponto.enums.JustificationType;
import com.projecterp.ponto.enums.LookupType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.TextUtils;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The lists of the person form (Registrations -> Persons) and the justifications (Registrations -> Justifications):
 * read, add an item from the person form, create/rename/delete a justification. Rules only; the DAO does the database.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LookupsService {
    /** a list item description keeps up to this many characters */
    static final int LOOKUP_DESCRIPTION_MAX = 200;

    /** a justification is stored in upper case with up to this many characters... */
    static final int JUSTIFICATION_MAX = 100;

    /** ...and needs at least this many */
    static final int JUSTIFICATION_MIN = 3;

    static final String JUSTIFICATION_TOO_SHORT = "Digite a descrição da justificativa (pelo menos 3 letras).";
    static final String JUSTIFICATION_NOT_FOUND = "Justificativa não encontrada.";

    private final LookupsDAO lookups;
    private final AuditDAO audit;

    @Transactional(readOnly = true)
    public LookupsDTO lookups(CredentialsDTO who) {
        return new LookupsDTO(
                lookups.companies(who.companyIds()),
                lookups.list(LookupType.DEPARTMENTS),
                lookups.list(LookupType.COST_CENTERS),
                lookups.list(LookupType.JOB_TITLES),
                lookups.list(LookupType.SCHEDULES),
                lookups.list(LookupType.PARAMETERS),
                lookups.list(LookupType.CALENDARS),
                lookups.list(LookupType.LATE_TOLERANCES),
                lookups.list(LookupType.OVERTIME_TOLERANCES),
                lookups.list(LookupType.LOCATIONS));
    }

    /** adds an item to a list from the person form (departments, cost centers, job titles, tolerances...) */
    @Transactional
    public LookupCreatedDTO create(String typePath, LookupCreateDTO body, CredentialsDTO who) {
        LookupType type = LookupType.fromPath(typePath)
                .filter(LookupType::creatable)
                .orElseThrow(() -> new NotFoundException("tipo desconhecido"));
        String description = TextUtils.trimTo(body.description(), LOOKUP_DESCRIPTION_MAX);
        if (body.code() == null || description.isEmpty())
            throw new InvalidRequestException("código e descrição obrigatórios");
        Integer id = lookups.insert(type, body.code(), description);
        log.info("Lookup {} {} created by {}", type, body.code(), who.login());
        return new LookupCreatedDTO(id, body.code(), description);
    }

    @Transactional(readOnly = true)
    public List<JustificationDTO> justifications(String typePath) {
        return lookups.justifications(type(typePath));
    }

    /** creates a justification; one with the same description is returned instead of repeated */
    @Transactional
    public JustificationSavedDTO createJustification(String typePath, JustificationSaveDTO body, CredentialsDTO who) {
        JustificationType type = type(typePath);
        String description = justificationText(body.description());
        JustificationDTO existing = lookups.findJustification(type, description);
        if (existing != null)
            return new JustificationSavedDTO(existing.id(), existing.code(), existing.description(), true, null);
        int code = lookups.nextJustificationCode(type);
        Integer id = lookups.insertJustification(type, description, code);
        audit.log(who, "I", table(type), "JUSTIFICATIVA " + description);
        return new JustificationSavedDTO(id, code, description, false, "Justificativa criada.");
    }

    @Transactional
    public MessageDTO updateJustification(String typePath, int id, JustificationSaveDTO body, CredentialsDTO who) {
        JustificationType type = type(typePath);
        String description = justificationText(body.description());
        if (!lookups.updateJustification(type, id, description)) throw new NotFoundException(JUSTIFICATION_NOT_FOUND);
        audit.log(who, "U", table(type), "JUSTIFICATIVA " + id + ": " + description);
        return new MessageDTO("Justificativa alterada.");
    }

    /** only marks it deleted: what was already posted with it keeps showing the reason */
    @Transactional
    public MessageDTO deleteJustification(String typePath, int id, CredentialsDTO who) {
        JustificationType type = type(typePath);
        if (!lookups.deleteJustification(type, id)) throw new NotFoundException(JUSTIFICATION_NOT_FOUND);
        audit.log(who, "D", table(type), "JUSTIFICATIVA " + id);
        return new MessageDTO("Justificativa excluída (o que já foi lançado com ela continua mostrando o motivo).");
    }

    static JustificationType type(String typePath) {
        return JustificationType.fromPath(typePath)
                .orElseThrow(() -> new NotFoundException("Tipo de justificativa desconhecido."));
    }

    private static String table(JustificationType type) {
        return type == JustificationType.PUNCH ? "HS_TB_01210" : "HS_TB_01180";
    }

    static String justificationText(String value) {
        String d = TextUtils.trimTo(value == null ? "" : value.trim().toUpperCase(Locale.ROOT), JUSTIFICATION_MAX);
        if (d.length() < JUSTIFICATION_MIN) throw new BusinessException(JUSTIFICATION_TOO_SHORT);
        return d;
    }
}
