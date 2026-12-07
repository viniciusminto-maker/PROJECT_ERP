package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.persons.PersonsService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.ppe.PpeCaller;
import com.projecterp.ponto.services.ppe.PpeMovementService;
import com.projecterp.ponto.services.ppe.PpeQueryService;
import com.projecterp.ponto.services.timesheet.TimesheetGridViewService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/*
 * Runs the tools the model calls. Reads go straight to the services of the modules (persons, timesheet grid, PPE) with
 * the caller's credentials, so the same permissions and company scope apply; changes are only PROPOSED (an action the
 * browser runs after the user confirms), on routes the policy allows (AiRoutePolicy). Without AI_DATA=1 only the manual
 * and the screens answer: the lock is here, on the server, and does not depend on the model obeying.
 */
@Component
@RequiredArgsConstructor
public class AiToolExecutor {
    static final String NOT_AVAILABLE =
            "Esta consulta não está disponível: a Maya só explica como usar o sistema e abre telas. Diga ao usuário em qual tela ver isso.";
    static final String PREPARED =
            "Preparado (ainda NÃO gravado). Responda em uma frase, como: \"Preparei isso para você: confira os dados no cartão abaixo e clique em Confirmar para gravar.\"";
    private static final Pattern ISO_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}\\z");
    private static final Pattern GAVE_A_REASON =
            Pattern.compile("motivo|porque|por causa|pois|devido", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final int PERSON_SEARCH_SIZE = 8;
    private static final int MOVEMENTS_SHOWN = 25;
    private static final int HISTORY_SHOWN = 8;
    private static final int PANEL_ITEMS = 30;
    private static final int NEXT_DAYS = 7;
    private static final int MAX_REASON = 300;
    private static final int MAX_DESCRIPTION = 500;

    /** one conversation: who asks, from where, the last question and the actions prepared so far */
    public record Conversation(CredentialsDTO who, String origin, String lastQuestion, List<AiDTO.Action> actions) {}

    private final ApiProperties properties;
    private final AiKnowledgeBase knowledgeBase;
    private final AiDataReader dataReader;
    private final AiRoutePolicy routePolicy;
    private final PersonsService personsService;
    private final TimesheetGridViewService gridViewService;
    private final PpeAdminService ppeAdmin;
    private final PpeQueryService ppeQueries;
    private final PpeMovementService ppeMovements;
    private final JsonMapper json;

    public boolean withData() {
        return properties.ai().data();
    }

    /** the result of a tool as the text the model reads */
    public String execute(String name, JsonNode args, Conversation c) {
        if (!withData() && !AiPrompt.MANUAL_ONLY.contains(name)) return NOT_AVAILABLE;
        try {
            Object result = run(name, args == null ? json.createObjectNode() : args, c);
            return result instanceof String s
                    ? s
                    : AiTexts.text(json.writeValueAsString(result), AiTexts.MAX_TOOL_TEXT);
        } catch (ApiErrorException e) {
            return e.getMessage(); // the same message the screen shows (scope, not found...)
        }
    }

    private Object run(String name, JsonNode a, Conversation c) {
        return switch (name) {
            case AiPrompt.SEARCH_MANUAL ->
                knowledgeBase.search(a.path("assunto").asString(""), c.origin());
            case AiPrompt.OPEN_SCREEN -> openScreen(a, c);
            case AiPrompt.FIND_PERSON -> findPerson(a, c);
            case AiPrompt.PERSON_TIMESHEET -> personTimesheet(a, c);
            case AiPrompt.PERSON_PPE -> personPpe(a, c);
            case AiPrompt.PPE_MOVEMENTS -> ppeMovements(a, c);
            case AiPrompt.PPE_PANEL -> ppePanel(c);
            case AiPrompt.READ_DATA -> readData(a, c);
            case AiPrompt.CANCEL_MOVEMENT -> cancelMovement(a, c);
            case AiPrompt.RECALCULATE -> recalculate(a, c);
            case AiPrompt.PROPOSE -> propose(a, c);
            default -> "Ferramenta desconhecida.";
        };
    }

    /* ---------------- screens and people ---------------- */

    private String openScreen(JsonNode a, Conversation c) {
        String screen = a.path("tela").asString("");
        String screenName = AiPrompt.SCREENS.get(screen);
        if (screenName == null) return "Tela desconhecida.";
        c.actions().add(new AiDTO.Action("navigate", screen, "Abri: " + screenName, null, null, null));
        return "Tela \"" + screenName + "\" aberta para o usuário.";
    }

    /** the person found: id and name, or a list to choose from, or the error text */
    record Found(Integer id, String name, List<ObjectNode> choices, String error) {}

    /** finds the person by name/badge (or uses the pk given) */
    Found find(JsonNode a, Conversation c) {
        Integer pk = personId(a.path("pk"));
        if (pk != null) return new Found(pk, null, null, null);
        String wanted = a.path("nome").asString("");
        List<PersonListItemDTO> items = personsService
                .list(new PersonsService.ListQuery(1, PERSON_SEARCH_SIZE, wanted, "all", null, null, "asc"), c.who())
                .items();
        if (items.isEmpty()) return new Found(null, null, null, "Ninguém encontrado com \"" + wanted + "\".");
        String target = AiTexts.norm(wanted);
        PersonListItemDTO exact = items.stream()
                .filter(p -> AiTexts.norm(p.name()).equals(target))
                .findFirst()
                .orElse(null);
        if (items.size() > 1 && exact == null) {
            List<ObjectNode> choices = new ArrayList<>();
            for (PersonListItemDTO p : items) choices.add(personNode(p));
            return new Found(null, null, choices, null);
        }
        PersonListItemDTO chosen = exact != null ? exact : items.get(0);
        return new Found(chosen.id(), chosen.name(), null, null);
    }

    private ObjectNode personNode(PersonListItemDTO p) {
        ObjectNode n = json.createObjectNode();
        n.put("pk", p.id());
        n.put("nome", p.name());
        n.put("cracha", p.badge());
        n.put("desligado", p.dismissed());
        return n;
    }

    private Object findPerson(JsonNode a, Conversation c) {
        Found f = find(a, c);
        if (f.choices() != null) return f.choices();
        if (f.error() != null) return f.error();
        ObjectNode n = json.createObjectNode();
        n.put("pk", f.id());
        if (f.name() != null) n.put("nome", f.name());
        return List.of(n);
    }

    /** the found person or what the model must see instead (the error or "escolha_uma") */
    private Object choiceOrError(Found f) {
        if (f.error() != null) return f.error();
        ObjectNode n = json.createObjectNode();
        n.set("escolha_uma", json.valueToTree(f.choices()));
        return n;
    }

    /* ---------------- timesheet and PPE of a person ---------------- */

    private Object personTimesheet(JsonNode a, Conversation c) {
        Found f = find(a, c);
        if (f.id() == null) return choiceOrError(f);
        LocalDate start = DateUtils.parseIsoOrNull(a.path("inicio").asString(""));
        LocalDate end = DateUtils.parseIsoOrNull(a.path("fim").asString(""));
        return AiTexts.clean(json.valueToTree(gridViewService.grid(f.id(), start, end, false, c.who())));
    }

    private Object personPpe(JsonNode a, Conversation c) {
        Found f = find(a, c);
        if (f.id() == null) return choiceOrError(f);
        JsonNode d = json.valueToTree(ppeAdmin.employeeFile(f.id(), PpeCaller.of(c.who())));
        ArrayNode possession = json.createArrayNode();
        for (JsonNode x : d.path("possession").values()) {
            ObjectNode p = possession.addObject();
            p.set("item", x.path("description"));
            p.set("ca", x.path("caNumber"));
            p.set("qtd", x.path("balance"));
            p.set("recebeu", x.path("lastDelivery"));
            p.set("proxima_troca", x.path("nextReplacement"));
        }
        ArrayNode history = json.createArrayNode();
        List<JsonNode> all = new ArrayList<>(d.path("history").values());
        for (JsonNode h : all.subList(0, Math.min(HISTORY_SHOWN, all.size()))) history.add(movementNode(h));
        ObjectNode out = json.createObjectNode();
        JsonNode employee = d.path("employee");
        if (!employee.isMissingNode() && !employee.isNull()) {
            out.set("colaborador", employee.path("name"));
            out.set("cargo", employee.path("jobTitle"));
        }
        out.set("com_a_pessoa", possession);
        out.put("itens_do_cargo", d.path("profile").size());
        out.set("ultimos_movimentos", history);
        return out;
    }

    private ObjectNode movementNode(JsonNode x) {
        ObjectNode n = json.createObjectNode();
        n.set("id", x.path("id"));
        n.set("codigo", x.path("code"));
        n.put("tipo", typeLabel(x.path("type").asString("")));
        n.put("status", statusLabel(x.path("status").asString("")));
        if (x.has("name")) n.set("pessoa", x.path("name"));
        n.set("itens", x.path("items"));
        JsonNode completed = x.path("completedAt");
        n.set("quando", completed.isNull() || completed.isMissingNode() ? x.path("createdAt") : completed);
        return n;
    }

    /* ---------------- PPE movements and panel ---------------- */

    private Object ppeMovements(JsonNode a, Conversation c) {
        String person = a.path("pessoa").asString("");
        PpeMovementStatus status =
                PpeMovementStatus.fromDb(a.path("status").asString("").toUpperCase(Locale.ROOT));
        PpeMovementType type =
                PpeMovementType.fromDb(a.path("tipo").asString("").toUpperCase(Locale.ROOT));
        ArrayNode found = movements(new PpeQueryService.MovementFilter(status, type, null, null, person), c);
        if (!found.isEmpty() || person.isEmpty())
            return found.isEmpty() ? "Nenhum movimento com esses filtros." : found;
        // a name that matched nobody: the movements without the person filter
        ArrayNode all = movements(new PpeQueryService.MovementFilter(status, type, null, null, ""), c);
        if (all.isEmpty()) return "Nenhum movimento com esses filtros.";
        ObjectNode out = json.createObjectNode();
        out.put("aviso", "Nada para \"" + person + "\"; estes são TODOS com os outros filtros:");
        out.set("movimentos", all);
        return out;
    }

    private ArrayNode movements(PpeQueryService.MovementFilter filter, Conversation c) {
        ArrayNode out = json.createArrayNode();
        List<JsonNode> list = new ArrayList<>(json.valueToTree(ppeQueries.movements(filter, PpeCaller.of(c.who())))
                .values());
        for (JsonNode x : list.subList(0, Math.min(MOVEMENTS_SHOWN, list.size()))) out.add(movementNode(x));
        return out;
    }

    private Object ppePanel(Conversation c) {
        JsonNode d = json.valueToTree(ppeQueries.panel(PpeCaller.of(c.who())));
        String today = DateUtils.today();
        String limit = DateUtils.todayDate().plusDays(NEXT_DAYS).toString();
        ArrayNode caExpired = json.createArrayNode();
        for (JsonNode m : d.path("caExpired").values())
            caExpired.add(m.path("description").asString("") + " (CA "
                    + m.path("caNumber").asString("") + ")");
        ArrayNode overdue = json.createArrayNode();
        ArrayNode next = json.createArrayNode();
        for (JsonNode x : d.path("possession").values()) {
            java.time.LocalDate when = com.projecterp.ponto.services.ppe.PpeQueryService.replacementDate(
                    x.path("nextReplacement").asString(""));
            if (when == null) continue;
            java.time.LocalDate todayDate = java.time.LocalDate.parse(today);
            java.time.LocalDate limitDate = java.time.LocalDate.parse(limit);
            if (when.isBefore(todayDate) && overdue.size() < PANEL_ITEMS) overdue.add(replacement(x));
            else if (!when.isBefore(todayDate) && !when.isAfter(limitDate) && next.size() < PANEL_ITEMS)
                next.add(replacement(x));
        }
        ArrayNode low = json.createArrayNode();
        for (JsonNode m : d.path("lowStock").values())
            low.add(m.path("description").asString("") + ": " + m.path("stock").asString("") + " de "
                    + m.path("minimumStock").asString(""));
        ObjectNode out = json.createObjectNode();
        out.set("totais", d.path("totals"));
        out.set("cas_vencidos", caExpired);
        out.set("trocas_vencidas_TODAS", overdue);
        out.set("trocas_nos_proximos_7_dias", next);
        out.set("estoque_baixo", low);
        return out;
    }

    private static String replacement(JsonNode x) {
        String[] d = x.path("nextReplacement").asString("").split("-", -1);
        List<String> parts = new ArrayList<>(List.of(d));
        java.util.Collections.reverse(parts);
        return x.path("name").asString("") + ": " + x.path("description").asString("") + " (troca "
                + String.join("/", parts) + ")";
    }

    private Object readData(JsonNode a, Conversation c) {
        String route = a.path("rota").asString("");
        Object data = routePolicy.readable(route) ? dataReader.read(route, c.who()) : null;
        if (data == null) return "Essa consulta não é permitida.";
        return AiTexts.clean(json.valueToTree(data));
    }

    /* ---------------- proposals (the user confirms) ---------------- */

    private Object cancelMovement(JsonNode a, Conversation c) {
        long id = a.path("id").asLong(0);
        if (id <= 0) return "Informe o id (use movimentos_epi).";
        // the reason only when the user said one (the model used to invent it)
        String reason = GAVE_A_REASON.matcher(c.lastQuestion()).find()
                ? a.path("motivo").asString("")
                : "";
        JsonNode movement;
        try {
            movement = json.valueToTree(ppeMovements.detail((int) id, PpeCaller.of(c.who())))
                    .path("movement");
        } catch (ApiErrorException e) {
            return "Movimento não encontrado.";
        }
        if (movement.isMissingNode() || movement.isNull()) return "Movimento não encontrado.";
        String status = statusLabel(movement.path("status").asString(""));
        if (!PpeMovementStatus.PENDING.dbValue().equals(status))
            return "O " + movement.path("code").asString("") + " está " + status + ": só pendente pode ser cancelado.";
        ObjectNode body = json.createObjectNode();
        body.put(
                "reason",
                TextUtils.truncate(reason.isEmpty() ? "Cancelado pela Maya, a pedido do usuário" : reason, MAX_REASON));
        return proposal(
                c,
                "Cancelar " + movement.path("code").asString("") + " ("
                        + typeLabel(movement.path("type").asString("")).toLowerCase(Locale.ROOT) + " de "
                        + movement.path("name").asString("") + ")"
                        + (reason.isEmpty() ? "" : " — motivo: " + reason) + ". Nada é apagado.",
                "POST",
                "/api/ppe/movements/" + id + "/cancel",
                body);
    }

    private Object recalculate(JsonNode a, Conversation c) {
        Integer person = null;
        String who = "todos os colaboradores";
        if (!a.path("nome").asString("").isEmpty() || isGiven(a.path("pk"))) {
            Found f = find(a, c);
            if (f.id() == null) return choiceOrError(f);
            person = f.id();
            who = f.name() != null ? f.name() : "pk " + f.id();
        }
        String start = a.path("inicio").asString("");
        String end = a.path("fim").asString("");
        if (!ISO_DATE.matcher(start).find() || !ISO_DATE.matcher(end).find())
            return "Informe início e fim (AAAA-MM-DD).";
        // the body of the recalculation route (docs/contrato/routines.md)
        ObjectNode body = json.createObjectNode();
        body.put("start", start);
        body.put("end", end);
        if (person != null) body.putArray("employeeIds").add(person);
        return proposal(
                c,
                "Recalcular o ponto de " + who + " de " + DateUtils.isoToBr(start) + " a " + DateUtils.isoToBr(end)
                        + ".",
                "POST",
                "/api/routines/recalculate",
                body);
    }

    private Object propose(JsonNode a, Conversation c) {
        String method = a.path("metodo").asString("").toUpperCase(Locale.ROOT);
        String route = a.path("rota").asString("");
        if (!routePolicy.writable(method, route))
            return "Essa ação não pode ser feita pela Maya: oriente o usuário a fazer pela tela.";
        JsonNode body = a.path("corpo");
        return proposal(
                c,
                TextUtils.truncate(a.path("descricao").asString(""), MAX_DESCRIPTION),
                method,
                route,
                body.isObject() || body.isArray() ? body : json.createObjectNode());
    }

    private String proposal(Conversation c, String description, String method, String route, JsonNode body) {
        if (!routePolicy.writable(method, route)) return "Essa ação não pode ser feita pela Maya.";
        c.actions().add(new AiDTO.Action("confirm", null, description, method, route, body));
        return PREPARED;
    }

    /* ---------------- helpers ---------------- */

    /** the pk the model gave: a positive whole number, also when written as text ("12", "12.0"), as always */
    static Integer personId(JsonNode pk) {
        double v;
        if (pk.isNumber()) v = pk.asDouble();
        else if (pk.isString()) {
            try {
                v = Double.parseDouble(pk.stringValue().strip());
            } catch (NumberFormatException e) {
                return null;
            }
        } else return null;
        return v > 0 && v == Math.rint(v) && v <= Integer.MAX_VALUE ? (int) v : null;
    }

    /** a pk was given at all (any value but empty, zero or false), which makes the recalculation for one person */
    private static boolean isGiven(JsonNode pk) {
        if (pk.isMissingNode() || pk.isNull()) return false;
        if (pk.isNumber()) return pk.asDouble() != 0;
        if (pk.isString()) return !pk.stringValue().isEmpty();
        return !pk.isBoolean() || pk.booleanValue();
    }

    /** PENDING -> PENDENTE (the words the model and the user know) */
    static String statusLabel(String v) {
        for (PpeMovementStatus s : PpeMovementStatus.values()) if (s.name().equals(v)) return s.dbValue();
        return v;
    }

    static String typeLabel(String v) {
        for (PpeMovementType t : PpeMovementType.values()) if (t.name().equals(v)) return t.dbValue();
        return v;
    }
}
