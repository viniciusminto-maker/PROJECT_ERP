package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.FeatureDisabledException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.TextUtils;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/*
 * MAYA, the assistant of PROJECT_ERP (chat):
 *   - instructs: finds in the manual and the screen maps the part that answers the question;
 *   - reads (only with AI_DATA=1): the data of the modules through their services, with the caller's permissions;
 *   - navigates: tells the browser which screen to open;
 *   - never writes by itself: a change is proposed and the browser runs it only after the user confirms.
 * A question is answered in rounds with the model (at most 6), streamed to the browser as events; the turn is audited.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {
    private static final int MAX_STEPS = 6;
    private static final int HISTORY = 8;
    private static final int MAX_MESSAGE = 2500;
    private static final int MAX_SUBJECT = 200;
    private static final int MAX_AUDITED_ARGS = 300;
    private static final long WARM_UP_DELAY_MS = 3000;
    static final String DISABLED = "A Maya está desligada neste servidor.";

    private final OllamaClient ollama;
    private final AiKnowledgeBase knowledgeBase;
    private final AiToolExecutor tools;
    private final AiAuditService auditService;
    private final JsonMapper json;

    /** a question ready to be answered: who asks, the messages for the model and what the audit keeps */
    public record Prepared(
            CredentialsDTO who, List<JsonNode> messages, String question, String screen, String origin) {}

    /* ---------------- status ---------------- */

    public AiDTO.Status status() {
        if (!ollama.enabled()) return new AiDTO.Status(false, true, DISABLED);
        try {
            boolean ready = ollama.modelReady();
            return new AiDTO.Status(ready, false, ready ? null : "A Maya está sendo preparada neste servidor.");
        } catch (IOException | RuntimeException e) {
            return new AiDTO.Status(false, false, "A Maya está indisponível no momento.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AiDTO.Status(false, false, "A Maya está indisponível no momento.");
        }
    }

    /** the model always in memory: loaded a few seconds after the API starts */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        if (!ollama.enabled()) return;
        Thread.startVirtualThread(() -> {
            try {
                Thread.sleep(WARM_UP_DELAY_MS);
                ollama.warmUp(AiPrompt.system(tools.withData()), AiPrompt.tools(tools.withData()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    /* ---------------- a question ---------------- */

    /** step 1 (before the answer starts): checks the Maya is on and there is a question; builds the messages */
    public Prepared prepare(AiDTO.ChatRequest request, CredentialsDTO who) {
        if (!ollama.enabled()) throw new FeatureDisabledException(DISABLED, "AI_DISABLED");
        List<AiDTO.Message> all = request.messages() == null ? List.of() : request.messages();
        List<ObjectNode> history = history(all);
        if (history.isEmpty() || !"user".equals(history.getLast().path("role").asString()))
            throw new InvalidRequestException("Escreva uma pergunta.");
        String screen = AiPrompt.SCREENS.getOrDefault(request.screen() == null ? "" : request.screen(), "nenhuma");
        ObjectNode last = history.getLast();
        last.put("content", last.path("content").asString() + "\n\n(tela aberta: " + screen + ")");
        List<JsonNode> messages = new ArrayList<>();
        messages.add(ollama.message("system", AiPrompt.system(tools.withData())));
        messages.addAll(history);
        String question = all.getLast().content();
        String origin = "app".equals(request.origin()) ? "app" : "site";
        return new Prepared(who, messages, question == null ? "" : question, screen, origin);
    }

    /** the last 8 messages of the user and the assistant, each cut at 2500 characters */
    private List<ObjectNode> history(List<AiDTO.Message> all) {
        List<ObjectNode> out = new ArrayList<>();
        for (AiDTO.Message m : all.subList(Math.max(0, all.size() - HISTORY), all.size())) {
            if (m == null || m.content() == null) continue;
            if (!"user".equals(m.role()) && !"assistant".equals(m.role())) continue;
            out.add(ollama.message(m.role(), TextUtils.truncate(m.content(), MAX_MESSAGE)));
        }
        return out;
    }

    /** step 2: answers in rounds with the model, sending each event to the browser; the turn is audited at the end */
    public void answer(Prepared p, Consumer<AiDTO.ChatEvent> out) {
        List<String> usedTools = new ArrayList<>();
        Consumer<AiDTO.ChatEvent> send = event -> {
            out.accept(event);
            if ("end".equals(event.type()) || "error".equals(event.type()))
                auditService.save(p.who(), p.question(), p.screen(), event, usedTools);
        };
        try {
            List<AiDTO.Action> actions = new ArrayList<>();
            AiToolExecutor.Conversation conversation =
                    new AiToolExecutor.Conversation(p.who(), p.origin(), p.question(), actions);
            List<JsonNode> messages = new ArrayList<>(p.messages());
            addManualForHowTo(messages, p);
            addPreReads(messages, conversation, usedTools);
            rounds(messages, conversation, usedTools, send);
        } catch (UncheckedIOException e) {
            log.info("Maya answer stopped: the browser closed the connection");
        } catch (RuntimeException e) {
            log.warn("Maya failed: {}", ExUtils.formatEx(e));
            send.accept(AiDTO.ChatEvent.error("A Maya teve um problema. Tente de novo em instantes."));
        }
    }

    /** step 2 written as JSON lines (application/x-ndjson), each flushed at once; a closed connection stops it */
    public void stream(Prepared p, OutputStream out) {
        answer(p, event -> {
            try {
                out.write(json.writeValueAsBytes(event));
                out.write('\n');
                out.flush();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** a "how to" question: the manual section goes along before the model is asked */
    private void addManualForHowTo(List<JsonNode> messages, Prepared p) {
        if (!AiQuestionReader.isHowTo(p.question())) return;
        ObjectNode args = json.createObjectNode().put("assunto", TextUtils.truncate(p.question(), MAX_SUBJECT));
        addToolTurn(
                messages,
                AiPrompt.SEARCH_MANUAL,
                args,
                knowledgeBase.search(args.path("assunto").asString(), p.origin()));
    }

    /** common data questions (pending requests, someone's timesheet or PPE, the PPE panel): the data goes along */
    private void addPreReads(List<JsonNode> messages, AiToolExecutor.Conversation c, List<String> usedTools) {
        if (!tools.withData()) return; // restricted to the manual: nothing is read before asking the model
        for (AiQuestionReader.PreRead r : AiQuestionReader.preReads(c.lastQuestion(), json)) {
            usedTools.add(r.tool());
            addToolTurn(messages, r.tool(), r.args(), tools.execute(r.tool(), r.args(), c));
        }
    }

    private void addToolTurn(List<JsonNode> messages, String tool, JsonNode args, String result) {
        ObjectNode call = json.createObjectNode();
        call.putObject("function").put("name", tool).set("arguments", args);
        ObjectNode assistant = ollama.message("assistant", "");
        assistant.putArray("tool_calls").add(call);
        messages.add(assistant);
        messages.add(toolMessage(tool, result));
    }

    private ObjectNode toolMessage(String tool, String result) {
        ObjectNode m = json.createObjectNode();
        m.put("role", "tool");
        m.put("tool_name", tool);
        m.put("content", result);
        return m;
    }

    /** step 3: up to 6 rounds; a round without tool calls is the answer */
    private void rounds(
            List<JsonNode> messages,
            AiToolExecutor.Conversation c,
            List<String> usedTools,
            Consumer<AiDTO.ChatEvent> send) {
        long deadline = System.currentTimeMillis() + ollama.timeoutMillis();
        ArrayNode offered = AiPrompt.tools(tools.withData());
        for (int step = 0; step < MAX_STEPS; step++) {
            boolean[] streamed = {false};
            OllamaClient.Round round;
            try {
                round = ollama.chat(messages, offered, deadline, text -> {
                    streamed[0] = true;
                    send.accept(AiDTO.ChatEvent.text(text));
                });
            } catch (UncheckedIOException e) {
                throw e; // the browser is gone
            } catch (IOException | RuntimeException e) {
                send.accept(AiDTO.ChatEvent.error(unavailableText(e)));
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                send.accept(AiDTO.ChatEvent.error(unavailableText(e)));
                return;
            }
            String content = round.content();
            List<JsonNode> calls = round.calls();
            if (calls.isEmpty() && !(calls = AiPrompt.callsInText(content)).isEmpty()) content = "";
            ObjectNode assistant = ollama.message("assistant", content);
            if (!calls.isEmpty()) assistant.set("tool_calls", json.valueToTree(calls));
            messages.add(assistant);
            if (calls.isEmpty()) {
                String answer = AiPrompt.cleanAnswer(content);
                send.accept(AiDTO.ChatEvent.end(answer.isEmpty() ? "Pronto." : answer, c.actions()));
                return;
            }
            if (streamed[0]) send.accept(AiDTO.ChatEvent.clear());
            List<String> called = runCalls(calls, messages, c, usedTools, send);
            if (endsTheTurn(called, c)) {
                send.accept(AiDTO.ChatEvent.end(preparedAnswer(c.actions()), c.actions()));
                return;
            }
        }
        send.accept(AiDTO.ChatEvent.end("Não consegui concluir. Pode detalhar o que precisa?", c.actions()));
    }

    /** runs the tool calls of a round; their results go back to the model */
    private List<String> runCalls(
            List<JsonNode> calls,
            List<JsonNode> messages,
            AiToolExecutor.Conversation c,
            List<String> usedTools,
            Consumer<AiDTO.ChatEvent> send) {
        List<String> called = new ArrayList<>();
        for (JsonNode call : calls) {
            JsonNode function = call.path("function");
            String name = function.path("name").asString("");
            JsonNode args = arguments(function.path("arguments"));
            send.accept(AiDTO.ChatEvent.step(AiPrompt.STEPS.getOrDefault(name, "preparando")));
            String argsText = json.writeValueAsString(args);
            usedTools.add(name + TextUtils.truncate(argsText, MAX_AUDITED_ARGS));
            String result = tools.execute(name, args, c);
            // only the tool and the size: the arguments may carry a name, CPF or payroll number (LGPD)
            log.info("Maya {} -> {} ({} chars of arguments)", c.who().login(), name, argsText.length());
            messages.add(toolMessage(name, result));
            called.add(name);
        }
        return called;
    }

    /** the arguments come as an object or as a JSON text */
    private JsonNode arguments(JsonNode raw) {
        if (raw.isString()) {
            try {
                return json.readTree(raw.stringValue());
            } catch (RuntimeException e) {
                return json.createObjectNode();
            }
        }
        return raw.isObject() ? raw : json.createObjectNode();
    }

    /** only opened a screen / prepared a change: the turn ends right away */
    private static boolean endsTheTurn(List<String> called, AiToolExecutor.Conversation c) {
        return called.stream().allMatch(AiPrompt.FINAL_TOOLS::contains)
                && !c.actions().isEmpty();
    }

    private static String preparedAnswer(List<AiDTO.Action> actions) {
        long confirmations =
                actions.stream().filter(a -> "confirm".equals(a.type())).count();
        List<String> opened = actions.stream()
                .filter(a -> "navigate".equals(a.type()))
                .map(AiDTO.Action::description)
                .toList();
        if (confirmations == 0) return String.join("; ", opened) + ".";
        return "Preparei isso para você: confira os dados no cartão abaixo e clique em **Confirmar** para gravar."
                + (opened.isEmpty() ? "" : " " + String.join("; ", opened) + ".");
    }

    private static String unavailableText(Exception e) {
        log.warn("Maya unavailable: {}", ExUtils.formatEx(e));
        return e instanceof OllamaClient.UnavailableException u && u.timedOut()
                ? "A Maya demorou demais e a pergunta foi interrompida. Tente uma pergunta mais curta."
                : "A Maya está indisponível no momento. Tente de novo em instantes.";
    }
}
