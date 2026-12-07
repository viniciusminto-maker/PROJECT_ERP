package com.projecterp.ponto.services.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/*
 * Text helpers of the Maya: the normalized form used by the searches, the data minimization before anything goes to the
 * model (no CPF, PIS, passwords, tokens, photos or faces; short lists and texts) and the masking of the audit (LGPD).
 */
public final class AiTexts {
    private AiTexts() {}

    /** JavaScript's \s (the Unicode spaces too); Java's \s is ASCII only */
    public static final String SPACE =
            "[\\t\\n\\x0B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";

    private static final Pattern SENSITIVE = Pattern.compile(
            "cpf|pis|senha|password|token|hash|foto|photo|img|imagem|image|descri(p|t)tor|assinatura|signature|bl_|base64|jpg|png|certificado|certificate|chave|key|secret|sal_|salario|salary",
            Pattern.CASE_INSENSITIVE);
    private static final int MAX_ITEMS = 40;
    private static final int MAX_DEPTH = 4;
    private static final int MAX_STRING = 200;
    public static final int MAX_TOOL_TEXT = 4000;

    /** personal documents in a free text: CPF, PIS/NIS, phone or any number with 10+ digits (dates and hours stay) */
    private static final Pattern PERSONAL_DOC = Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b"
            + "|\\b\\d{3}\\.?\\d{5}\\.?\\d{2}-?\\d\\b"
            + "|\\(?\\b\\d{2}\\)?[ ]?9?\\d{4}-\\d{4}\\b"
            + "|\\b\\d{10,}\\b");

    /** lower case without accents (the searches compare this form) */
    public static String norm(String s) {
        String x = (s == null ? "" : s).toLowerCase(Locale.ROOT);
        return Normalizer.normalize(x, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "");
    }

    /** the data of a tool for the model: sensitive keys, empty values and deep levels out; long lists and texts cut */
    public static JsonNode clean(JsonNode v) {
        return clean(v, 0);
    }

    private static JsonNode clean(JsonNode v, int depth) {
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        if (v == null) return nodes.nullNode();
        if (v.isString()) {
            String s = v.stringValue();
            return s.length() > MAX_STRING ? nodes.stringNode(s.substring(0, MAX_STRING) + "…") : v;
        }
        if (v.isArray()) {
            ArrayNode out = nodes.arrayNode();
            List<JsonNode> items = new ArrayList<>(v.values());
            for (JsonNode x : items.subList(0, Math.min(MAX_ITEMS, items.size()))) out.add(clean(x, depth + 1));
            if (items.size() > MAX_ITEMS) out.add("(+" + (items.size() - MAX_ITEMS) + " itens)");
            return out;
        }
        if (!v.isObject()) return v;
        ObjectNode out = nodes.objectNode();
        for (Map.Entry<String, JsonNode> e : v.properties()) {
            JsonNode x = e.getValue();
            boolean empty =
                    x == null || x.isNull() || x.isString() && x.stringValue().isEmpty();
            if (SENSITIVE.matcher(e.getKey()).find() || empty) continue;
            if (depth > MAX_DEPTH) out.put(e.getKey(), "…");
            else out.set(e.getKey(), clean(x, depth + 1));
        }
        return out;
    }

    /** a tool result as the text the model reads, cut at n characters */
    public static String text(String s, int n) {
        return s.length() > n ? s.substring(0, n) + "…(cortado)" : s;
    }

    /** the audit keeps the text without CPF, PIS, phone or long numbers (only the last 2 digits stay) */
    public static String mask(String s) {
        if (s == null) return null;
        return PERSONAL_DOC.matcher(s).replaceAll(r -> {
            String d = r.group().replaceAll("\\D", "");
            return "***" + d.substring(Math.max(0, d.length() - 2));
        });
    }
}
