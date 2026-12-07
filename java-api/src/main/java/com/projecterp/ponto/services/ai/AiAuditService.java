package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.dao.ai.AiAuditDAO;
import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.TextUtils;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/*
 * The audit of the Maya: every question, the answer (or the error), the tools used and the actions proposed are kept in
 * ia_auditoria_api, without CPF, PIS, phones or long numbers (LGPD minimization). Written in the background: the answer
 * does not wait for the database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAuditService {
    private static final int MAX_QUESTION = 4000;
    private static final int MAX_ANSWER = 8000;

    private final AiAuditDAO aiAuditDAO;
    private final JsonMapper json;

    /** a finished turn: the question, the screen, the last event (end or error) and the tools used */
    public void save(CredentialsDTO who, String question, String screen, AiDTO.ChatEvent last, List<String> tools) {
        boolean error = "error".equals(last.type());
        String answer = error ? last.message() : last.answer();
        String actions = last.actions() == null ? null : json.writeValueAsString(storedActions(last.actions()));
        AiAuditDAO.Turn turn = new AiAuditDAO.Turn(
                who.login(),
                who.tenant(),
                screen,
                AiTexts.mask(TextUtils.truncate(question, MAX_QUESTION)),
                AiTexts.mask(TextUtils.truncate(answer, MAX_ANSWER)),
                tools.isEmpty() ? null : String.join("\n", tools),
                actions,
                error);
        Thread.startVirtualThread(() -> {
            try {
                aiAuditDAO.insert(turn);
            } catch (RuntimeException e) {
                log.warn("Maya audit not written: {}", ExUtils.formatEx(e));
            }
        });
    }

    /**
     * The actions as stored in ia_auditoria_api: the AiDTO.Action records themselves (type, screen, description, method,
     * route, body), the same shape the API returns. Rows written before 24/11/2026 keep the Portuguese keys (tipo, tela,
     * descricao, metodo, rota, corpo); the audit screen shows the stored JSON as it is.
     */
    public static List<AiDTO.Action> storedActions(List<AiDTO.Action> actions) {
        return List.copyOf(actions);
    }

    /** the last 200 conversations (master only, checked by the role of the route) */
    public List<AiDTO.AuditEntry> list() {
        return aiAuditDAO.list();
    }
}
