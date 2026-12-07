package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.exceptions.ExUtils;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/*
 * The model of the Maya runs on this server (Ollama): OLLAMA_URL outside localhost is refused, no data leaves the
 * machine. One round of the conversation streams the text to the browser while it is generated; a GPU that fails moves
 * the model to the processor and the round is tried again. The whole question has a deadline (AI_TIMEOUT_S, min. 10 s).
 */
@Slf4j
@Component
public class OllamaClient {
    private static final double TEMPERATURE = 0.1;
    private static final int CONTEXT_TOKENS = 6144;
    private static final int MIN_TIMEOUT_SECONDS = 10;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration STATUS_TIMEOUT = Duration.ofSeconds(5);
    static final String TIMEOUT = "tempo esgotado";

    /** the model is unavailable or the question ran out of time (the message is for the log only) */
    public static final class UnavailableException extends RuntimeException {
        public UnavailableException(String message) {
            super(message);
        }

        public boolean timedOut() {
            return TIMEOUT.equals(getMessage());
        }
    }

    /** one round: the text and the tool calls the model asked */
    public record Round(String content, List<JsonNode> calls) {}

    private final ApiProperties.Ai settings;
    private final JsonMapper json;
    private final AtomicBoolean cpuOnly;
    /** created on the first call (the bean starts without opening any socket) */
    private volatile HttpClient http;

    public OllamaClient(ApiProperties properties, JsonMapper json) {
        this.settings = properties.ai();
        this.json = json;
        this.cpuOnly = new AtomicBoolean(!settings.gpu());
    }

    public boolean enabled() {
        return settings.enabled();
    }

    /** the time limit of a whole question */
    public long timeoutMillis() {
        return Math.max(MIN_TIMEOUT_SECONDS, settings.timeoutSeconds()) * 1000L;
    }

    /** is the configured model downloaded and ready? (exception = Ollama down) */
    public boolean modelReady() throws IOException, InterruptedException {
        HttpResponse<String> r = http().send(
                        HttpRequest.newBuilder(URI.create(baseUrl() + "/api/tags"))
                                .timeout(STATUS_TIMEOUT)
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String model = settings.model();
        for (JsonNode m : json.readTree(r.body()).path("models").values()) {
            String name = m.path("name").asString("");
            if (name.equals(model) || name.startsWith(model + ":")) return true;
        }
        return false;
    }

    /** loads the model in memory when the API starts (the first question does not wait for it) */
    public void warmUp(String systemPrompt, ArrayNode tools) {
        try {
            ObjectNode options = options();
            options.put("num_predict", 1);
            List<JsonNode> messages = List.of(message("system", systemPrompt));
            HttpResponse<InputStream> r = send(messages, tools, false, options, timeoutMillis());
            r.body().close();
            if (!ok(r) && !cpuOnly.get()) {
                cpuOnly.set(true);
                log.warn("Maya: the GPU failed to load the model, using the processor");
            }
        } catch (IOException | InterruptedException | RuntimeException e) {
            log.info("Maya warm-up skipped (Ollama down): {}", e.getClass().getSimpleName());
        }
    }

    /** one streamed round with the model; the text goes to onText while there is no tool call */
    public Round chat(List<JsonNode> messages, ArrayNode tools, long deadline, Consumer<String> onText)
            throws IOException, InterruptedException {
        checkDeadline(deadline);
        HttpResponse<InputStream> r = send(messages, tools, true, options(), deadline - System.currentTimeMillis());
        if (!ok(r) && !cpuOnly.get()) { // the GPU got stuck: move to the processor and try again
            r.body().close();
            cpuOnly.set(true);
            log.warn("Maya: the GPU failed, using the processor");
            r = send(messages, tools, true, options(), deadline - System.currentTimeMillis());
        }
        if (!ok(r)) throw new UnavailableException(errorOf(r));
        return read(r.body(), deadline, onText);
    }

    /** step: read the streamed lines (JSON per line) until the end or the deadline */
    private Round read(InputStream body, long deadline, Consumer<String> onText) throws IOException {
        StringBuilder content = new StringBuilder();
        List<JsonNode> calls = new ArrayList<>();
        Thread watchdog = Thread.startVirtualThread(() -> closeAtDeadline(body, deadline));
        try (BufferedReader in = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                checkDeadline(deadline);
                JsonNode j = parse(line.strip());
                if (j == null) continue;
                if (!j.path("error").asString("").isEmpty())
                    throw new UnavailableException(j.path("error").asString());
                JsonNode m = j.path("message");
                for (JsonNode call : m.path("tool_calls").values()) calls.add(call);
                String text = m.path("content").asString("");
                if (!text.isEmpty()) {
                    content.append(text);
                    if (calls.isEmpty()) onText.accept(text);
                }
            }
        } catch (IOException e) {
            checkDeadline(deadline);
            throw e;
        } finally {
            watchdog.interrupt();
        }
        checkDeadline(deadline);
        return new Round(content.toString(), calls);
    }

    /** past the deadline the connection is closed and the reading ends */
    private static void closeAtDeadline(InputStream body, long deadline) {
        try {
            Thread.sleep(Math.max(1, deadline - System.currentTimeMillis()));
            body.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // finished before the deadline
        } catch (IOException e) {
            log.debug("Maya stream already closed");
        }
    }

    private HttpResponse<InputStream> send(
            List<JsonNode> messages, ArrayNode tools, boolean stream, ObjectNode options, long timeoutMillis)
            throws IOException, InterruptedException {
        ObjectNode body = json.createObjectNode();
        body.put("model", settings.model());
        body.set("messages", json.valueToTree(messages));
        body.set("tools", tools);
        body.put("stream", stream);
        body.put("keep_alive", -1);
        body.set("options", options);
        return http().send(
                        HttpRequest.newBuilder(URI.create(baseUrl() + "/api/chat"))
                                .header("Content-Type", "application/json")
                                .timeout(Duration.ofMillis(Math.max(1, timeoutMillis)))
                                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                                .build(),
                        HttpResponse.BodyHandlers.ofInputStream());
    }

    private HttpClient http() {
        HttpClient c = http;
        if (c == null)
            http = c = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(CONNECT_TIMEOUT)
                    .build();
        return c;
    }

    private ObjectNode options() {
        ObjectNode o = json.createObjectNode();
        o.put("temperature", TEMPERATURE);
        o.put("num_ctx", CONTEXT_TOKENS);
        if (cpuOnly.get()) o.put("num_gpu", 0);
        return o;
    }

    /** a chat message for the model */
    public ObjectNode message(String role, String content) {
        ObjectNode m = json.createObjectNode();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /** OLLAMA_URL without the trailing slash; only this server (localhost) is accepted */
    private String baseUrl() {
        String url = settings.ollamaUrl().replaceAll("/+$", "");
        String host;
        try {
            host = URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            host = null;
        }
        boolean local = host != null
                && (host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]") || host.equals("::1"));
        if (!local) throw new UnavailableException("OLLAMA_URL precisa ser deste servidor (localhost).");
        return url;
    }

    private String errorOf(HttpResponse<InputStream> r) {
        try (InputStream in = r.body()) {
            String error = json.readTree(in.readAllBytes()).path("error").asString("");
            return error.isEmpty() ? "HTTP " + r.statusCode() : error;
        } catch (IOException | RuntimeException e) {
            log.debug("Maya error body unreadable: {}", ExUtils.formatEx(e));
            return "HTTP " + r.statusCode();
        }
    }

    private JsonNode parse(String line) {
        if (line.isEmpty()) return null;
        try {
            return json.readTree(line);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean ok(HttpResponse<?> r) {
        return r.statusCode() >= 200 && r.statusCode() < 300;
    }

    private static void checkDeadline(long deadline) {
        if (System.currentTimeMillis() >= deadline) throw new UnavailableException(TIMEOUT);
    }
}
