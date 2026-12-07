package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.utils.DateUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/*
 * What the model of the Maya is told: the system prompt, the tools it may call and the screens it may open. The words
 * of the prompt and of the tools stay in Portuguese: the model talks to the user in PT-BR. Without AI_DATA=1 (AI policy
 * POL-IA-001) only the manual and the screens are offered, and the executor refuses the rest on the server.
 */
public final class AiPrompt {
    private AiPrompt() {}

    public static final String SEARCH_MANUAL = "buscar_manual";
    public static final String OPEN_SCREEN = "abrir_tela";
    public static final String FIND_PERSON = "buscar_pessoa";
    public static final String PERSON_TIMESHEET = "ponto_da_pessoa";
    public static final String PERSON_PPE = "epi_da_pessoa";
    public static final String PPE_MOVEMENTS = "movimentos_epi";
    public static final String PPE_PANEL = "painel_epi";
    public static final String READ_DATA = "consultar";
    public static final String CANCEL_MOVEMENT = "cancelar_movimento";
    public static final String RECALCULATE = "recalcular_ponto";
    public static final String PROPOSE = "propor_acao";

    /** the tools of the restricted mode (without AI_DATA=1) */
    public static final Set<String> MANUAL_ONLY = Set.of(SEARCH_MANUAL, OPEN_SCREEN);

    /** tools that end the turn (open a screen or prepare a change the user confirms) */
    public static final Set<String> FINAL_TOOLS = Set.of(OPEN_SCREEN, CANCEL_MOVEMENT, RECALCULATE, PROPOSE);

    /** what the browser shows while a tool runs */
    public static final Map<String, String> STEPS = Map.of(
            SEARCH_MANUAL, "consultando o manual",
            FIND_PERSON, "procurando a pessoa",
            PERSON_TIMESHEET, "lendo o ponto",
            PERSON_PPE, "lendo os EPIs",
            PPE_MOVEMENTS, "lendo os movimentos",
            PPE_PANEL, "lendo o painel",
            READ_DATA, "consultando os dados");

    /** screens the Maya may open (id of the panel screen -> menu name) */
    public static final Map<String, String> SCREENS = screens();

    private static Map<String, String> screens() {
        String[] pairs = {
            "dash-geral", "Painel gerencial",
            "dash-abs", "Absenteísmo",
            "pessoas", "Cadastro de pessoas",
            "empresas", "Empresas",
            "horarios", "Horários",
            "escalas", "Escalas",
            "eventos", "Eventos",
            "calendarios", "Calendários e feriados",
            "parametros", "Parâmetros e hora extra",
            "tratamento", "Tratamento de ponto",
            "coletivo", "Tratamento coletivo",
            "rot-diario", "Ponto diário",
            "rot-progabono", "Programação de abonos",
            "fechamento-periodo", "Fechamento de período",
            "rot-recalculo", "Recálculo",
            "rot-afd", "Importar AFD",
            "rel-espelho", "Espelho de ponto",
            "rel-bh", "Banco de horas",
            "rel-ocorrencias", "Ocorrências",
            "rel-fechamento", "Relatório de fechamento",
            "rel-totalizador", "Totalizador",
            "documentos", "Documentos e assinaturas",
            "mapa-locais", "Locais de registro",
            "fis-afd", "AFD fiscal",
            "fis-aej", "AEJ",
            "epi-painel", "Painel de materiais e EPIs",
            "epi-entrega", "Entregar e devolver EPI",
            "epi-materiais", "Materiais e CAs",
            "epi-perfis", "Perfis por cargo",
            "epi-estoque", "Estoque",
            "epi-movs", "Movimentos e termos",
            "epi-config", "Configurações de EPI",
            "ponto", "Registrar ponto",
            "nr1", "Risco NR-1 (psicossocial pela feição no ponto)",
            "horasaula", "Hora-aula",
            "justificativas", "Justificativas",
            "rot-limpeza", "Limpeza de dias",
            "rot-folha", "Exportar para a folha",
            "rot-manutencao", "Manutenção geral",
            "usuarios", "Usuários e dispositivos (QR)",
            "bases", "Bases de clientes",
            "nr1-chaves", "NR-1 (por base e empresa)",
            "log-api", "Log de alterações",
            "log-sistema", "Log do sistema",
            "solicitacoes", "Solicitações do app (marcação, abono, atestado)",
            "planilhas", "Planilhas de cadastro (importar e exportar)"
        };
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return java.util.Collections.unmodifiableMap(m);
    }

    /* ---------------- tools ---------------- */

    private static final List<ObjectNode> ALL_TOOLS = List.of(
            tool(
                    SEARCH_MANUAL,
                    "Como usar o sistema: devolve o trecho do manual sobre o assunto. Use em toda pergunta de \"como faço\".",
                    Map.of("assunto", text("ex.: entregar EPI, fechar período")),
                    List.of("assunto")),
            tool(
                    FIND_PERSON,
                    "Procura colaboradores pelo nome ou crachá.",
                    Map.of("nome", text("nome ou crachá")),
                    List.of("nome")),
            tool(
                    PERSON_TIMESHEET,
                    "Marcações e eventos (horas, faltas, atrasos, extras) de um colaborador num período.",
                    ordered(
                            "nome", text("nome ou crachá"),
                            "pk", integer("se já souber"),
                            "inicio", text("AAAA-MM-DD"),
                            "fim", text("AAAA-MM-DD")),
                    List.of("inicio", "fim")),
            tool(
                    PERSON_PPE,
                    "EPIs com o colaborador, itens do cargo, próximas trocas e histórico.",
                    ordered("nome", text("nome ou crachá"), "pk", integer("se já souber")),
                    List.of()),
            tool(
                    PPE_MOVEMENTS,
                    "Lista entregas, devoluções, requisições pendentes, transportes e descartes de EPI. Devolve o id de cada movimento.",
                    ordered(
                            "pessoa",
                            text(
                                    "nome, crachá ou código do colaborador, SÓ se o usuário citou alguém; senão deixe vazio"),
                            "status",
                            text("PENDENTE, CONCLUIDO, EM_TRANSITO ou CANCELADO (opcional)"),
                            "tipo",
                            text("ENTREGA, DEVOLUCAO, TRANSPORTE ou DESCARTE (opcional)")),
                    List.of()),
            tool(
                    PPE_PANEL,
                    "Resumo de materiais e EPIs: CAs vencidos, trocas vencidas e próximas, estoque baixo, pendentes.",
                    Map.of(),
                    List.of()),
            tool(
                    READ_DATA,
                    "Lê outros dados por uma rota GET da API (ex.: /api/ppe/stock, /api/closure/companies, /api/registrations/schedules).",
                    Map.of("rota", text("começa com /api/")),
                    List.of("rota")),
            tool(
                    OPEN_SCREEN,
                    "Abre uma tela do sistema para o usuário.",
                    Map.of("tela", screenEnum()),
                    List.of("tela")),
            tool(
                    CANCEL_MOVEMENT,
                    "PROPÕE cancelar uma requisição/movimento de EPI PENDENTE (o usuário confirma). Pegue o id com movimentos_epi.",
                    ordered("id", integer("id do movimento"), "motivo", text("só se o usuário disser o motivo")),
                    List.of("id")),
            tool(
                    RECALCULATE,
                    "PROPÕE recalcular o ponto de um período (de um colaborador ou de todos). O usuário confirma.",
                    ordered(
                            "nome", text("colaborador (vazio = todos)"),
                            "pk", integer("se já souber"),
                            "inicio", text("AAAA-MM-DD"),
                            "fim", text("AAAA-MM-DD")),
                    List.of("inicio", "fim")),
            tool(
                    PROPOSE,
                    "PROPÕE outra alteração pela API (o usuário confirma). Use só quando nenhuma ferramenta específica servir.",
                    ordered(
                            "descricao", text("o que será feito"),
                            "metodo", stringEnum(List.of("POST", "PUT")),
                            "rota", text("rota da API"),
                            "corpo", JsonNodeFactory.instance.objectNode().put("type", "object")),
                    List.of("descricao", "metodo", "rota")));

    /** every tool name (the model sometimes writes the call in the text instead of calling it) */
    public static final List<String> NAMES = ALL_TOOLS.stream()
            .map(t -> t.path("function").path("name").asString())
            .toList();

    /** the tools offered to the model: all of them with AI_DATA=1, else only the manual and the screens */
    public static ArrayNode tools(boolean withData) {
        ArrayNode out = JsonNodeFactory.instance.arrayNode();
        for (ObjectNode t : ALL_TOOLS)
            if (withData || MANUAL_ONLY.contains(t.path("function").path("name").asString())) out.add(t.deepCopy());
        return out;
    }

    private static ObjectNode tool(
            String name, String description, Map<String, JsonNode> properties, List<String> required) {
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        ObjectNode parameters = nodes.objectNode().put("type", "object");
        ObjectNode props = parameters.putObject("properties");
        properties.forEach(props::set);
        ArrayNode req = parameters.putArray("required");
        required.forEach(req::add);
        ObjectNode function = nodes.objectNode().put("name", name).put("description", description);
        function.set("parameters", parameters);
        ObjectNode t = nodes.objectNode().put("type", "function");
        t.set("function", function);
        return t;
    }

    private static Map<String, JsonNode> ordered(Object... pairs) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], (JsonNode) pairs[i + 1]);
        return m;
    }

    private static ObjectNode text(String description) {
        return JsonNodeFactory.instance.objectNode().put("type", "string").put("description", description);
    }

    private static ObjectNode integer(String description) {
        return JsonNodeFactory.instance.objectNode().put("type", "integer").put("description", description);
    }

    private static ObjectNode stringEnum(List<String> values) {
        ObjectNode n = JsonNodeFactory.instance.objectNode().put("type", "string");
        ArrayNode e = n.putArray("enum");
        values.forEach(e::add);
        return n;
    }

    private static ObjectNode screenEnum() {
        return stringEnum(new ArrayList<>(SCREENS.keySet()));
    }

    /* ---------------- calls written in the text ---------------- */

    private static final int CI = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern CALL_IN_TEXT =
            Pattern.compile("\\b(" + String.join("|", NAMES) + ")" + AiTexts.SPACE + "*\\(([^()]*)\\)", CI);
    private static final Pattern ARGUMENT = Pattern.compile(
            "(\\w+)" + AiTexts.SPACE + "*[=:]" + AiTexts.SPACE
                    + "*(?:\"([^\"]*)\"|'([^']*)'|([^,\\t\\n\\x0B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF)]+))");
    private static final Pattern TECHNICAL_ID =
            Pattern.compile("\\(?\\bid" + AiTexts.SPACE + "*=" + AiTexts.SPACE + "*\\d+\\)?");

    /** the model sometimes WRITES the call ("movimentos_epi(status=\"PENDENTE\")") instead of calling: a real call */
    public static List<JsonNode> callsInText(String text) {
        List<JsonNode> out = new ArrayList<>();
        Matcher m = CALL_IN_TEXT.matcher(text == null ? "" : text);
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        while (m.find()) {
            ObjectNode args = nodes.objectNode();
            Matcher a = ARGUMENT.matcher(m.group(2));
            while (a.find()) {
                String v = a.group(2) != null ? a.group(2) : a.group(3) != null ? a.group(3) : a.group(4);
                if (v.matches("\\d+")) args.put(a.group(1), Long.parseLong(v));
                else args.put(a.group(1), v);
            }
            ObjectNode function = nodes.objectNode().put("name", m.group(1).toLowerCase(Locale.ROOT));
            function.set("arguments", args);
            ObjectNode call = nodes.objectNode();
            call.set("function", function);
            out.add(call);
        }
        return out;
    }

    /** the final answer without technical leftovers (a tool name with its arguments, "id=…") */
    public static String cleanAnswer(String content) {
        String noCalls = CALL_IN_TEXT.matcher(content).replaceAll("");
        return TECHNICAL_ID.matcher(noCalls).replaceAll("").strip();
    }

    /* ---------------- system prompt ---------------- */

    public static String system(boolean withData) {
        return "Você é a Maya, assistente do PROJECT_ERP (ponto eletrônico, app de ponto e Materiais e EPIs). Responda em português do Brasil, curto e direto; \"como fazer\" em passos numerados.\n"
                + "Hoje: " + DateUtils.today() + ".\n"
                + "Regras:\n"
                + "- O PROJECT_ERP tem DOIS lugares diferentes: o SITE (painel web no computador, com menu lateral) e o APP (celular/tablet dos colaboradores e do almoxarife). "
                + "A pessoa está falando com você pelo SITE. Se ela falar de celular, app, tablet, totem ou bater ponto pelo celular, explique o APP (telas e botões do app, nunca o menu do site). "
                + "Se a tarefa existe nos dois e ela não disse onde, responda em duas partes curtas: **No site:** e **No app:**. Os trechos do manual vêm marcados NO SITE / NO APP: use cada um no seu lugar e nunca misture.\n"
                + "- \"Como faço\": chame buscar_manual e responda com base nele, citando o caminho no menu do site (ex.: Materiais e EPIs › Estoque) ou o caminho no app. "
                + "Use os nomes de botões exatamente como aparecem na tela.\n"
                + "- Entenda o pedido mesmo com palavras do dia a dia (\"bater ponto\" = registrar ponto; \"matrícula\" = Folha; \"atestado\" = abono; \"esqueceu de bater\" = incluir marcação no tratamento). "
                + "Se o pedido for ambíguo, faça UMA pergunta curta antes.\n"
                + "- Caminhos certos no site (não confunda): férias, afastamento, licença e desligamento = cadastro do colaborador (Cadastros › Pessoas › lápis da pessoa) › bloco Contato › "
                + "\"Férias, afastamentos e desligamento\" (vários de uma vez: Rotinas › Manutenção geral › Situação); NÃO é Programação de abonos. "
                + "Atestado/abono de um dia = Tratamento de ponto › dia › Abono. Programação de abonos = abono combinado para datas e várias pessoas (ponte, acordo). "
                + "Trocar horário = cadastro da pessoa › bloco Jornada (ou Manutenção geral). Esqueceu de bater = Tratamento de ponto › incluir marcação com justificativa. "
                + "Pedidos que o colaborador faz no Espelho do APP (marcação, abono, atestado com foto) = site › Rotinas › Solicitações do app (Aprovar e lançar / Recusar).\n"
                + (withData
                        ? "- Dados: use as ferramentas (pode passar o nome direto, sem buscar o pk antes). Nunca invente nomes, números ou ids.\n"
                        : "- Você NÃO consulta nem altera dados (pessoas, ponto, EPI, estoque): só explica como usar o sistema e abre telas. Se perguntarem sobre dados "
                                + "(\"quantos…\", \"quem…\", \"tem…\"), diga em qual tela a pessoa vê isso e ofereça abrir a tela. Nunca invente números ou nomes.\n")
                + (withData
                        ? "- Pedido para abrir uma tela: chame abrir_tela. Pergunta sobre dados (\"tem…?\", \"quantos…?\", \"quem…?\") se responde COM OS DADOS das ferramentas, não abrindo tela.\n"
                        : "- Pedido para abrir uma tela: chame abrir_tela.\n")
                + "- Nunca escreva nomes de ferramentas, ids técnicos ou comandos na resposta: chame a ferramenta. Fale com o usuário em linguagem simples.\n"
                + (withData
                        ? "- Quando o usuário pedir para FAZER algo (cancelar, recalcular, lançar, entregar…), NÃO explique passos: use as ferramentas. Para alterar: cancelar_movimento, recalcular_ponto ou propor_acao — isso só PREPARA, o usuário confirma no botão. Nunca diga que já gravou.\n"
                                + "  Ex.: \"cancele a requisição da Carla\" -> movimentos_epi(pessoa=\"Carla\", status=\"PENDENTE\") e depois cancelar_movimento(id do resultado).\n"
                        : "- Quando o usuário pedir para FAZER algo (cancelar, recalcular, lançar, entregar…), explique os passos na tela certa e ofereça abrir a tela: você não grava nada.\n")
                + "- Não peça nem mostre CPF, PIS, senhas ou tokens.\n"
                + "- Se perguntarem que tecnologia/modelo você é, diga só que é a Maya, assistente do PROJECT_ERP.\n"
                + "- Se algo der erro, diga com franqueza e indique a tela certa.";
    }
}
