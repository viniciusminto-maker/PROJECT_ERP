package com.projecterp.ponto.services.log;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.log.ChangeLogDAO;
import com.projecterp.ponto.dtos.log.LogDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.TextUtils;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * Writes the change log (log_api) of every successful write: who, from where, the module, the action, the person and,
 * on the edit of a registration, ONLY WHAT CHANGED (field: before -> after). The same line goes to the system log
 * (hs_tb_01981) with the module prefix. Never a password, token, photo, signature or file; CPF/PIS masked.
 * Called by the request audit filter for every route and by the spreadsheet import for every row it saves.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeLogWriter {
    private static final int MAX_DATA = 4000;
    private static final String EMPTY_DATA = "{}";
    private static final int MAX_OBSERVATION_DETAIL = 1500;
    private static final int MAX_ROUTE = 200;

    private final ChangeLogDAO changeLogDAO;
    private final AuditDAO auditDAO;
    private final JsonMapper json;

    /** before the write: the record that is going to be changed or deleted (null when the route is not tracked) */
    public record Before(String table, int id, Map<String, Object> row) {}

    /** step 1, before the route runs: the snapshot of the tracked record (needs the request's credentials) */
    public Before before(String method, String path) {
        ChangeLogRules.Tracked t = ChangeLogRules.tracked(method, path);
        if (t == null) return null;
        try {
            Map<String, Object> row = changeLogDAO.snapshot(t.table(), t.id());
            return row == null ? null : new Before(t.table(), t.id(), row);
        } catch (RuntimeException e) {
            log.warn("change log snapshot failed: {}", ExUtils.formatEx(e));
            return null; // logged without the "what changed"
        }
    }

    /** step 2, after the route answered: writes in the background (the answer does not wait) */
    public void after(CredentialsDTO who, String method, String path, int status, JsonNode body, Before before) {
        if (!ChangeLogRules.logged(method, path, status)) return;
        Thread.startVirtualThread(Credentials.wrap(who, () -> write(who, method, path, body, before)));
    }

    /** the same two steps around work done inside the API (the spreadsheet import saves each row this way) */
    public <T> T around(String method, String path, Object body, java.util.function.Supplier<T> work) {
        CredentialsDTO who = Credentials.current();
        Before before = before(method, path);
        T result = work.get();
        after(who, method, path, 200, json.valueToTree(body), before);
        return result;
    }

    void write(CredentialsDTO who, String method, String path, JsonNode body, Before before) {
        try {
            Map<String, List<String>> changes = null;
            if (before != null) {
                Map<String, Object> now =
                        method.equals("DELETE") ? null : changeLogDAO.snapshot(before.table(), before.id());
                changes = ChangeLogRules.diff(before.row(), now);
                if (changes.isEmpty() && now != null) return; // saved without changing anything
            }
            String module = ChangeLogRules.module(path);
            String action = ChangeLogRules.action(method, path);
            Integer person = personOf(path, body);
            // js_dados is always written: "{}" when the changes are shown instead of the data (as always)
            String data = changes != null ? EMPTY_DATA : data(body);
            if (data.length() > MAX_DATA) {
                // the old log cut this text at 4000 characters, which is not JSON any more: the row was never written
                log.warn("change log not written: summary of {} {} over {} characters", method, path, MAX_DATA);
                return;
            }
            changeLogDAO.insert(new LogDTO.ChangeRecord(
                    who.login(),
                    who.clientIp(),
                    module,
                    action,
                    method,
                    TextUtils.truncate(path, MAX_ROUTE),
                    before == null ? null : before.table(),
                    before == null ? null : String.valueOf(before.id()),
                    person,
                    changes,
                    data));
            String line = action + " " + method + " " + path + " por " + who.login() + " (" + who.clientIp() + ")"
                    + (person != null ? " colaborador " + person : "")
                    + (changes != null ? " — mudou: " + String.join(", ", changes.keySet()) : "");
            log.info("[{}] {}", module, line);
            String detail = changes != null && !changes.isEmpty()
                    ? " " + TextUtils.truncate(ChangeLogFormat.json(changes), MAX_OBSERVATION_DETAIL)
                    : data.length() > 2 ? " " + TextUtils.truncate(data, MAX_OBSERVATION_DETAIL) : "";
            auditDAO.log(
                    who,
                    ChangeLogRules.systemType(method, action),
                    TextUtils.truncate(before != null ? before.table() : module, MAX_ROUTE),
                    "[" + module + "] " + line + detail);
        } catch (RuntimeException e) {
            log.warn("change log not written: {}", ExUtils.formatEx(e));
        }
    }

    private Integer personOf(String path, JsonNode body) {
        Integer person = ChangeLogRules.personOf(path, body);
        if (person != null) return person;
        Integer solicitation = ChangeLogRules.decidedSolicitation(path);
        return solicitation == null ? null : changeLogDAO.solicitationPerson(solicitation);
    }

    /** the sanitized body as JSON text ({} when none) */
    private String data(JsonNode body) {
        JsonNode summary = body == null || body.isNull() || body.isMissingNode()
                ? json.createObjectNode()
                : ChangeLogRules.sanitize(body);
        return ChangeLogFormat.json(summary);
    }
}
