package com.projecterp.ponto.configuration;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * Log estruturado (ENG v4 observabilidade): cada linha do System.out / System.err vira um JSON
 *   {"ts":"2026-10-20T21:44:11.123-03:00","nivel":"info|aviso|erro","origem":"maya","msg":"..."}
 * "origem" é a etiqueta entre colchetes do começo da linha ([login], [maya], [auditoria]...).
 * Liga sozinho quando roda pelo systemd (INVOCATION_ID) ou com LOG_FORMATO=json; LOG_FORMATO=texto desliga.
 * No servidor: journalctl -u projecterp-api -o cat | jq 'select(.nivel == "erro")'
 */
public final class JsonLog extends OutputStream {
    private static final Pattern SOURCE =
            Pattern.compile("^\\s*(?:\\S+Z\\s+|\\d{4}-\\d\\d-\\d\\dT\\S+\\s+)?\\[([^\\]\\s]{1,40})");
    private static final Pattern SPRING_LEVEL =
            Pattern.compile("^\\d{4}-\\d\\d-\\d\\dT\\S+\\s+(ERROR|WARN|INFO|DEBUG|TRACE)\\s");
    private final PrintStream target;
    private final String level;
    private final ByteArrayOutputStream line = new ByteArrayOutputStream(256);

    public JsonLog(PrintStream target, String level) {
        this.target = target;
        this.level = level;
    }

    public static void install() {
        String f = EnvAliases.resolve("LOG_FORMAT", System::getenv);
        boolean json = f != null ? f.equalsIgnoreCase("json") : System.getenv("INVOCATION_ID") != null;
        if (!json) return;
        System.setOut(new PrintStream(new JsonLog(System.out, "info"), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new JsonLog(System.err, "erro"), true, StandardCharsets.UTF_8));
    }

    @Override
    public synchronized void write(int b) {
        if (b == '\n') emit();
        else line.write(b);
    }

    @Override
    public synchronized void write(byte[] b, int off, int len) {
        for (int i = off; i < off + len; i++) write(b[i]);
    }

    @Override
    public synchronized void flush() {
        target.flush();
    }

    private void emit() {
        String msg = line.toString(StandardCharsets.UTF_8).replace("\r", "");
        line.reset();
        if (msg.isBlank()) return;
        Matcher m = SOURCE.matcher(msg);
        String source = m.find() ? m.group(1) : null;
        // linha do próprio Spring/Tomcat ("2026-...  WARN 123 --- [main] ..."): o nível vem dela
        Matcher n = SPRING_LEVEL.matcher(msg);
        String lvl =
                n.find() ? (n.group(1).equals("ERROR") ? "erro" : n.group(1).equals("WARN") ? "aviso" : level) : level;
        StringBuilder sb = new StringBuilder(msg.length() + 96)
                .append("{\"ts\":\"")
                .append(OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS))
                .append("\",\"nivel\":\"")
                .append(lvl)
                .append('"');
        if (source != null) {
            sb.append(",\"origem\":");
            writeJsonString(sb, source);
        }
        sb.append(",\"msg\":");
        writeJsonString(sb, msg);
        target.println(sb.append('}'));
    }

    private static void writeJsonString(StringBuilder sb, String s) {
        sb.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }
}
