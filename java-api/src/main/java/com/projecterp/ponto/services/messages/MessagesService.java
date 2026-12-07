package com.projecterp.ponto.services.messages;

import com.projecterp.ponto.dao.messages.MessagesDAO;
import com.projecterp.ponto.dtos.messages.AppMessageDTO;
import com.projecterp.ponto.dtos.messages.EmployeeMessageDTO;
import com.projecterp.ponto.dtos.messages.MessageCreatedDTO;
import com.projecterp.ponto.dtos.messages.MessageSaveDTO;
import com.projecterp.ponto.enums.MessageMode;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Messages to an employee in the app: the person registration lists, writes and deactivates them (company scope of the
 * caller); the app reads the ones active today (for the person and the other records of the same CPF in a double link)
 * and tells when the employee saw one. Deactivating keeps the history of when it was seen.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MessagesService {
    static final int MAX_TEXT = 600;
    static final int MAX_AUTHOR = 80;
    static final int MIN_DURATION = 3;
    static final int MAX_DURATION = 120;
    static final int DEFAULT_DURATION = 10;

    private final MessagesDAO messages;
    private final CompanyScopeService scope;

    /* ---------------- person registration (panel) ---------------- */
    @Transactional(readOnly = true)
    public List<EmployeeMessageDTO> ofPerson(int personId, CredentialsDTO who) {
        canReachPerson(personId, who);
        return messages.ofPerson(personId).stream().map(MessagesService::toDTO).toList();
    }

    @Transactional
    public MessageCreatedDTO create(int personId, MessageSaveDTO body, CredentialsDTO who) {
        canReachPerson(personId, who);
        String text = TextUtils.trimTo(body.text(), MAX_TEXT);
        if (text.isEmpty()) throw new BusinessException("Escreva a mensagem.");
        LocalDate start = DateUtils.parseIsoOrNull(body.start());
        LocalDate end = DateUtils.parseIsoOrNull(body.end());
        if (start != null && end != null && start.isAfter(end))
            throw new BusinessException("A data inicial não pode ser maior que a final.");
        MessageMode mode = Objects.requireNonNullElse(body.mode(), MessageMode.ALWAYS);
        MessagesDAO.MessageRow saved = messages.insert(
                personId, text, mode.stored(), start, end, author(who), duration(body.durationSeconds()));
        return new MessageCreatedDTO(toDTO(saved), "Mensagem salva: aparece no app antes da confirmação do ponto.");
    }

    /** deactivates (does not delete: the history of when it was seen stays) */
    @Transactional
    public void deactivate(int id, CredentialsDTO who) {
        Integer personId = messages.personOf(id);
        if (personId == null) throw new NotFoundException("Mensagem não encontrada.");
        canReachPerson(personId, who);
        messages.deactivate(id);
    }

    /* ---------------- app (device token) ---------------- */
    /** messages active now for the person (and the other records of the same CPF, in a double link) */
    @Transactional(readOnly = true)
    public List<AppMessageDTO> activeForApp(int personId, CredentialsDTO who) {
        scope.checkEmployee(who, personId);
        return messages.activeForApp(personId, messages.cpfKey(personId)).stream()
                .map(r -> new AppMessageDTO(
                        r.id(),
                        r.text(),
                        MessageMode.fromStored(r.mode()),
                        Objects.requireNonNullElse(r.durationSeconds(), DEFAULT_DURATION)))
                .toList();
    }

    /** the employee saw it (OK, or the window closed by itself) */
    @Transactional
    public void markRead(int id) {
        messages.markRead(id);
    }

    /* ---------------- steps ---------------- */
    /** the person exists and, for a caller restricted to some companies, is in one of them */
    private void canReachPerson(int personId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        MessagesDAO.PersonCompany p = messages.personCompany(personId);
        if (!p.found()) throw new NotFoundException("Colaborador não encontrado.");
        if (who.companyIds() != null && !who.canReachCompany(p.companyId()))
            throw new ForbiddenException("Sem acesso a este colaborador.", "COMPANY_FORBIDDEN");
    }

    /** seconds the window stays open in the app: 3 to 120, 10 when empty */
    static int duration(Integer seconds) {
        int d = seconds == null || seconds == 0 ? DEFAULT_DURATION : seconds;
        return Math.max(MIN_DURATION, Math.min(MAX_DURATION, d));
    }

    private static String author(CredentialsDTO who) {
        String login = TextUtils.trimTo(who.login(), MAX_AUTHOR);
        return login.isEmpty() ? null : login;
    }

    private static EmployeeMessageDTO toDTO(MessagesDAO.MessageRow r) {
        return new EmployeeMessageDTO(
                r.id(),
                r.text(),
                MessageMode.fromStored(r.mode()),
                r.start(),
                r.end(),
                r.active(),
                r.createdAt(),
                r.createdBy(),
                r.readAt(),
                r.views(),
                r.durationSeconds());
    }
}
