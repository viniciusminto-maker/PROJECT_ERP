package com.projecterp.ponto.components.http;

import com.projecterp.ponto.dao.log.AuditLogDAO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.log.ChangeLogWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * The audit steps of every authenticated route (runs in the security chain, after authorization):
 *   - the actor (login, IP) of the operations log hs_tb_01981 written during the request (AuditLogDAO);
 *   - the change log (ChangeLogWriter -> log_api): snapshot before PUT/PATCH/DELETE and, after a successful write, who,
 *     module, action and only what changed.
 */
public final class MvcAuditFilter extends OncePerRequestFilter {
    private static final int MAX_LOGGED_BODY = 1024 * 1024;

    private final ChangeLogWriter changeLog;
    private final JsonMapper json;

    public MvcAuditFilter(ChangeLogWriter changeLog, JsonMapper json) {
        this.changeLog = changeLog;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CredentialsDTO credentials = Credentials.find().orElse(null);
        if (credentials == null) {
            chain.doFilter(request, response);
            return;
        }
        ContentCachingRequestWrapper wrapped = new ContentCachingRequestWrapper(request, MAX_LOGGED_BODY);
        String method = request.getMethod();
        String path = request.getRequestURI();
        AuditLogDAO.enter(() -> new String[] {credentials.login(), credentials.clientIp()});
        try {
            ChangeLogWriter.Before before = changeLog.before(method, path);
            chain.doFilter(wrapped, response);
            changeLog.after(credentials, method, path, response.getStatus(), body(wrapped), before);
        } finally {
            AuditLogDAO.exit();
        }
    }

    /** the JSON body the controller read (null when none or not JSON), for the log summary (secrets are cut there) */
    private JsonNode body(ContentCachingRequestWrapper wrapped) {
        byte[] b = wrapped.getContentAsByteArray();
        if (b.length == 0) return null;
        try {
            return json.readTree(b);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
