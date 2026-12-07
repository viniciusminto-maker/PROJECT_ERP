package com.projecterp.ponto.services.log;

import com.projecterp.ponto.utils.TextUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/*
 * The rules of the change log, without database or HTTP: which writes are logged, the module and the action of a route,
 * the person involved, the registrations compared field by field (route -> table) and what is never written (secrets,
 * files; CPF/PIS masked). The module and action values stay the ones already stored (API_CADASTRO, ALTERAR...), so the old
 * rows and the screen filters keep working.
 */
public final class ChangeLogRules {
    private ChangeLogRules() {}

    /** a registration compared field by field: the route of its edit/delete and its table */
    public record TrackedRoute(Pattern path, String table) {}

    /** routes (PUT/PATCH/DELETE) whose record is compared field by field; RouteTablesTest checks them against the API */
    public static final List<TrackedRoute> TRACKED = List.of(
            new TrackedRoute(Pattern.compile("^/api/persons/(\\d+)$"), "hs_tb_01170"),
            new TrackedRoute(Pattern.compile("^/api/registrations/companies/(\\d+)$"), "hs_tb_01050"),
            new TrackedRoute(Pattern.compile("^/api/registrations/schedules/(\\d+)$"), "hs_tb_01140"),
            new TrackedRoute(Pattern.compile("^/api/registrations/parameters/(\\d+)(/simple)?$"), "hs_tb_01120"),
            new TrackedRoute(Pattern.compile("^/api/registrations/eventRegistrations/(\\d+)$"), "hs_tb_01100"),
            new TrackedRoute(Pattern.compile("^/api/registrations/classHours/(\\d+)$"), "hs_tb_02020"),
            new TrackedRoute(Pattern.compile("^/api/registrations/calendars/(\\d+)$"), "hs_tb_01130"),
            new TrackedRoute(Pattern.compile("^/api/ppe/materials/(\\d+)$"), "epi_material_api"));

    /*
     * left out: what only reads (reports by POST, recognition), the device sync, the Maya conversation (it has its own
     * audit), the log itself and the automatic closure check (the closure it makes goes to hs_tb_01981)
     */
    private static final Pattern EXCLUDED = Pattern.compile(
            "^/api/(sync/|clocking/recognize|auth/(login|refresh|logout)|ai/chat|log(/|$)|reports/|closure/auto)");
    private static final Pattern SECRET = Pattern.compile(
            "(?i)senha|password|token|base64|imagem|foto|descri(tor|ptor)|assinatura|anexo|arquivo|conteudo|csv|segredo|codigo_mfa|^codigo$"
                    + "|photo|image|signature|attachment|^file|content|secret|sample");
    private static final Pattern PERSONAL_DOC = Pattern.compile("(?i)cpf|pis|rg\\b|_rg_|ctps");
    private static final Pattern NO_DIFF =
            Pattern.compile("(?i)img|foto|descri|bytea|hash|senha|token|dt_(criacao|alteracao|ultimo)|_ultimo_uso");
    private static final Pattern PERSON_IN_PATH =
            Pattern.compile("^/api/(persons|ppe/employees|app/ppe/manager/employees)/(\\d+)");
    private static final Pattern SOLICITATION_DECISION =
            Pattern.compile("^/api/solicitations/(\\d+)/(approve|reject)/?$");
    private static final Pattern ACTION_IN_PATH = Pattern.compile(
            "/(excluir|delete|cancel|activate|reactivate|undo|apply|close|reopen|recalculate|import(?=$)|lancar|complete|sign|publicar|new-password|newPassword|mfa-disable|disableMfa|qr|approve|reject)(/|$)");
    private static final Pattern LEADING_INT = Pattern.compile("^\\s*([+-]?\\d+)");
    private static final String[] PERSON_KEYS = {"pk", "pessoa", "colaborador", "personId", "employeeId"};
    private static final int MAX_DEPTH = 4;
    private static final int MAX_LIST = 50;
    private static final int MAX_TEXT = 300;
    private static final int MAX_VALUE = 200;

    /** the module stored for a path segment (the routes moved to English, the stored module did not) */
    private static final Map<String, String> MODULE_BY_SEGMENT = Map.of(
            "solicitations", "SOLICITACOES",
            "locations", "LOCAIS",
            "spreadsheets", "PLANILHAS",
            "ai", "IA",
            "dashboard", "DASH",
            "reports", "REL");

    private static final Map<String, String> ACTION_BY_SEGMENT = Map.ofEntries(
            Map.entry("delete", "EXCLUIR"),
            Map.entry("cancel", "CANCELAR"),
            Map.entry("activate", "ATIVAR"),
            Map.entry("reactivate", "REATIVAR"),
            Map.entry("undo", "DESFAZER"),
            Map.entry("apply", "APLICAR"),
            Map.entry("close", "FECHAR"),
            Map.entry("reopen", "REABRIR"),
            Map.entry("recalculate", "RECALCULAR"),
            Map.entry("import", "IMPORTAR"),
            Map.entry("complete", "CONCLUIR"),
            Map.entry("sign", "ASSINAR"),
            Map.entry("new-password", "NOVA_SENHA"),
            Map.entry("newPassword", "NOVA_SENHA"), // the camelCase route keeps the stored action
            Map.entry("mfa-disable", "MFA_DESLIGAR"),
            Map.entry("disableMfa", "MFA_DESLIGAR"),
            Map.entry("approve", "APROVAR"),
            Map.entry("reject", "RECUSAR"));

    /** a successful write that the log keeps (GET/HEAD/OPTIONS, errors and the excluded routes are not logged) */
    public static boolean logged(String method, String path, int status) {
        boolean write = !(method.equals("GET") || method.equals("HEAD") || method.equals("OPTIONS"));
        return write && status < 400 && !EXCLUDED.matcher(path).find();
    }

    /** the table compared field by field for this write, with the record id; null when the route is not tracked */
    public static Tracked tracked(String method, String path) {
        if (!(method.equals("PUT") || method.equals("PATCH") || method.equals("DELETE"))) return null;
        for (TrackedRoute t : TRACKED) {
            Matcher m = t.path().matcher(path);
            if (m.find()) return new Tracked(t.table(), Integer.parseInt(m.group(1)));
        }
        return null;
    }

    /** a tracked record: table and id */
    public record Tracked(String table, int id) {}

    public static String module(String path) {
        if (path.startsWith("/api/persons")
                || path.startsWith("/api/registrations")
                || path.startsWith("/api/justifications")
                || path.startsWith("/api/routines/maintenance")) return "API_CADASTRO";
        if (path.startsWith("/api/closure")) return "API_FECHAMENTO";
        if (path.startsWith("/api/timesheet") || path.startsWith("/api/clocking")) return "API_TRATAMENTO";
        if (path.startsWith("/api/routines")) return "API_ROTINAS";
        if (path.startsWith("/api/ppe") || path.startsWith("/api/app/ppe")) return "API_EPI";
        if (path.startsWith("/api/users") || path.startsWith("/api/devices") || path.startsWith("/api/auth"))
            return "API_ACESSO";
        if (path.startsWith("/api/admin")) return "API_BASES";
        if (path.startsWith("/api/documents")) return "API_DOCUMENTOS";
        if (path.startsWith("/api/fiscal")) return "API_FISCAL";
        if (path.startsWith("/api/nr1")) return "API_NR1";
        if (path.startsWith("/api/app")) return "API_APP";
        String[] segments = path.split("/");
        if (segments.length <= 2) return "API_GERAL";
        String known = MODULE_BY_SEGMENT.get(segments[2]);
        return "API_"
                + (known != null
                        ? known
                        : segments[2].replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT));
    }

    public static String action(String method, String path) {
        if (method.equals("DELETE")) return "EXCLUIR";
        if (method.equals("PUT") || method.equals("PATCH")) return "ALTERAR";
        Matcher m = ACTION_IN_PATH.matcher(path);
        if (!m.find()) return "CRIAR";
        return ACTION_BY_SEGMENT.getOrDefault(
                m.group(1), m.group(1).toUpperCase(Locale.ROOT).replace('-', '_'));
    }

    /** the operation type of the system log: I insert, U update, D delete, C command */
    public static String systemType(String method, String action) {
        if (method.equals("DELETE") || action.equals("EXCLUIR")) return "D";
        if (method.equals("PUT") || method.equals("PATCH")) return "U";
        return action.equals("CRIAR") ? "I" : "C";
    }

    /** the solicitation decided by this path (its person is read from the solicitation), or null */
    public static Integer decidedSolicitation(String path) {
        Matcher m = SOLICITATION_DECISION.matcher(path);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    /** the person of the write: in the path, or pk/pessoa/colaborador/personId/employeeId, or a single pessoas/personIds */
    public static Integer personOf(String path, JsonNode body) {
        Matcher m = PERSON_IN_PATH.matcher(path);
        if (m.find()) return Integer.valueOf(m.group(2));
        if (body == null || !body.isObject()) return null;
        for (String k : PERSON_KEYS) {
            Integer id = intOf(body.get(k));
            if (id != null && id > 0) return id;
        }
        for (String k : new String[] {"pessoas", "personIds"}) {
            JsonNode list = body.get(k);
            if (list != null && list.isArray() && list.size() == 1) {
                Integer id = intOf(list.get(0));
                if (id != null) return id;
            }
        }
        return null;
    }

    private static Integer intOf(JsonNode v) {
        if (v == null || v.isNull()) return null;
        if (v.isNumber()) return v.canConvertToLong() ? (int) v.asLong() : null;
        if (!v.isString()) return null;
        Matcher m = LEADING_INT.matcher(v.stringValue());
        if (!m.find()) return null;
        try {
            return Integer.valueOf(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** field -> [before, after], only the ones that changed (no photos or hashes; CPF/PIS masked); after null = deleted */
    public static Map<String, List<String>> diff(Map<String, Object> before, Map<String, Object> after) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : before.entrySet()) {
            String column = e.getKey();
            if (NO_DIFF.matcher(column).find()) continue;
            Object was = e.getValue();
            Object now = after == null ? null : after.get(column);
            if (after != null && Objects.equals(comparable(was), comparable(now))) continue;
            if (after == null && was == null) continue;
            out.put(label(column), List.of(value(column, was), after == null ? "(excluído)" : value(column, now)));
        }
        return out;
    }

    /** what the comparison sees: an "empty" value (null, false, 0, "") is the same as no value, as always */
    static String comparable(Object v) {
        boolean empty = v == null
                || Boolean.FALSE.equals(v)
                || v instanceof Number n && (n.doubleValue() == 0 || Double.isNaN(n.doubleValue()))
                || "".equals(v);
        return empty ? "" : ChangeLogFormat.value(v);
    }

    /** ds_nome_hs_tb_01170 -> nome; fk_empr_hs_tb_01170 -> empr */
    public static String label(String column) {
        return column.replaceFirst("^(ds|nm|cd|dt|fk|ck|vl|st|pk|bt|js)_", "")
                .replaceFirst("_(hs_)?tb_\\d+$", "")
                .replaceFirst("_hs_tb_\\d+$", "")
                .replaceFirst("_\\d{5}$", "");
    }

    /** a value for the log: CPF/PIS/RG/CTPS keep only the last 2 digits; at most 200 characters */
    static String value(String key, Object v) {
        if (v == null) return "";
        String s = v instanceof JsonNode n && n.isNumber()
                ? TextUtils.shortestNumber(n.asDouble())
                : ChangeLogFormat.value(v);
        if (PERSONAL_DOC.matcher(key).find()) return masked(s);
        return s.length() > MAX_VALUE ? s.substring(0, MAX_VALUE) : s;
    }

    private static String masked(String s) {
        String digits = s.replaceAll("\\D", "");
        return digits.isEmpty() ? s : "***" + digits.substring(Math.max(0, digits.length() - 2));
    }

    /** the request body without secrets or files; CPF/PIS masked; long texts and lists cut */
    public static JsonNode sanitize(JsonNode v) {
        return sanitize(v, 0);
    }

    private static JsonNode sanitize(JsonNode v, int depth) {
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        if (depth > MAX_DEPTH) return nodes.stringNode("…");
        if (v == null) return nodes.nullNode();
        if (v.isObject()) {
            ObjectNode out = nodes.objectNode();
            for (Map.Entry<String, JsonNode> e : v.properties()) {
                String k = e.getKey();
                if (SECRET.matcher(k).find()) out.put(k, "(omitido)");
                else if (PERSONAL_DOC.matcher(k).find())
                    out.put(
                            k,
                            e.getValue().isNull()
                                    ? ""
                                    : value(
                                            k,
                                            e.getValue().isString()
                                                    ? e.getValue().stringValue()
                                                    : e.getValue()));
                else out.set(k, sanitize(e.getValue(), depth + 1));
            }
            return out;
        }
        if (v.isArray()) {
            ArrayNode out = nodes.arrayNode();
            List<JsonNode> items = new ArrayList<>(v.values());
            for (JsonNode x : items.subList(0, Math.min(items.size(), MAX_LIST))) out.add(sanitize(x, depth + 1));
            if (items.size() > MAX_LIST) out.add("… +" + (items.size() - MAX_LIST));
            return out;
        }
        if (v.isString() && v.stringValue().length() > MAX_TEXT)
            return nodes.stringNode(v.stringValue().substring(0, MAX_TEXT) + "…");
        return v;
    }
}
