package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_AI_AUDIT;
import static com.projecterp.ponto.utils.Roles.ROLE_AI_USE;

import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.ai.AiAuditService;
import com.projecterp.ponto.services.ai.AiChatService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/*
 * The Maya assistant (chat in the panel): status, the conversation streamed as JSON lines and the audit (master).
 * Contract old -> new: docs/contrato/ai.md.
 */
@RestController
@RequestMapping("/api/ai")
@Log4j2
@RequiredArgsConstructor
public class AiController {
    private static final MediaType NDJSON = new MediaType("application", "x-ndjson", StandardCharsets.UTF_8);

    private final AiChatService chatService;
    private final AiAuditService auditService;

    @Operation(summary = "Is the Maya ready on this server (model loaded, not turned off)?")
    @GetMapping("/status")
    @Secured(ROLE_AI_USE)
    public AiDTO.Status status() {
        return chatService.status();
    }

    @Operation(summary = "The last 200 conversations with the Maya (master only)")
    @GetMapping("/audit")
    @Secured(ROLE_AI_AUDIT)
    public List<AiDTO.AuditEntry> audit() {
        return auditService.list();
    }

    @Operation(summary = "A question to the Maya; the answer comes in JSON lines (text, clear, step, end, error)")
    @PostMapping("/chat")
    @Secured(ROLE_AI_USE)
    public ResponseEntity<StreamingResponseBody> chat(@RequestBody @Valid AiDTO.ChatRequest body) {
        CredentialsDTO who = Credentials.current();
        AiChatService.Prepared question = chatService.prepare(body, who);
        StreamingResponseBody stream = out -> Credentials.runAs(who, () -> {
            chatService.stream(question, out);
            return null;
        });
        return ResponseEntity.ok()
                .contentType(NDJSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(stream);
    }
}
