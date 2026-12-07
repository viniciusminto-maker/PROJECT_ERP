package com.projecterp.ponto.dtos.ai;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** The Maya assistant: status, the conversation (request and streamed events) and the audit. */
public final class AiDTO {
    private AiDTO() {}

    /** is the Maya ready on this server? warning: the text the panel shows when it is not */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Status(boolean ready, boolean disabled, String warning) {}

    /** a message of the conversation; only "user" and "assistant" are used, the last one must be the user's question */
    public record Message(@Size(max = 20, message = "Mensagem inválida.") String role, String content) {}

    /**
     * The conversation: the last 8 messages are used.
     *
     * @param screen id of the panel screen that is open (the Maya knows where the user is)
     * @param origin where the person talks from: "site" (default) or "app"
     */
    public record ChatRequest(
            @Valid @Size(max = 200, message = "Conversa grande demais.") List<Message> messages,
            @Size(max = 60, message = "Tela inválida.") String screen,
            @Size(max = 10, message = "Origem inválida.") String origin) {}

    /**
     * Something the browser does after the answer: "navigate" opens a screen; "confirm" shows a card that runs the route
     * only after the user clicks Confirm (the Maya never writes by itself).
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Action(String type, String screen, String description, String method, String route, JsonNode body) {}

    /**
     * A line of the streamed answer (application/x-ndjson): "text" (a piece of the answer, value), "clear" (drop the
     * pieces shown so far), "step" (what the Maya is doing, value), "end" (answer and actions) or "error" (message).
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatEvent(String type, String value, String answer, List<Action> actions, String message) {
        public static ChatEvent text(String value) {
            return new ChatEvent("text", value, null, null, null);
        }

        public static ChatEvent clear() {
            return new ChatEvent("clear", null, null, null, null);
        }

        public static ChatEvent step(String value) {
            return new ChatEvent("step", value, null, null, null);
        }

        public static ChatEvent end(String answer, List<Action> actions) {
            return new ChatEvent("end", null, answer, actions, null);
        }

        public static ChatEvent error(String message) {
            return new ChatEvent("error", null, null, null, message);
        }
    }

    /** a conversation in the audit (master only, the last 200) */
    public record AuditEntry(
            long id,
            LocalDateTime at,
            String login,
            String tenant,
            String screen,
            String question,
            String answer,
            String tools,
            JsonNode actions,
            boolean error) {}
}
