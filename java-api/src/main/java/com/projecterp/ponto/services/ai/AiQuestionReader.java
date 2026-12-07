package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/*
 * Reads the question before the model does: a "how to" question gets the manual section along, and the common data
 * questions (pending PPE requests, someone's timesheet in a month, someone's PPE, the PPE panel) get their data read
 * beforehand, so a small model answers with the data instead of guessing.
 */
public final class AiQuestionReader {
    private AiQuestionReader() {}

    private static final int CI = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final String S = AiTexts.SPACE;
    private static final Pattern HOW_TO = Pattern.compile(
            "^" + S
                    + "*(como|onde|cad[eê]|de que (jeito|forma)|qual (o |a )?(caminho|passo|tela)|em que tela|passo a passo|me (ensina|explica|mostra)|"
                    + "o que (é|e|faz|significa)|pra que serve|para que serve|tem como|d[aá] pra|n[aã]o (consigo|sei|acho|encontro)|preciso (saber|aprender)|quero (saber|aprender)|tutorial)\\b",
            CI);
    private static final Pattern NOT_HOW_TO =
            Pattern.compile("\\b(abr[ae]|v[aá] para|cancel|recalcul|lan[cç]|entregue|fa[cç]a)\\b", CI);
    private static final Pattern PROPER_NAME = Pattern.compile("(?:^|" + S + ")(?:d[aoe]s?" + S + "+|a" + S + "+|o" + S
            + "+)?([A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]{2,}(?:" + S + "+[A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]{2,})*)");
    private static final Pattern ARTICLE = Pattern.compile("^(d[aoe]s?|a|o)" + S + "+", CI);
    private static final Pattern NOT_A_NAME =
            Pattern.compile("^(o que|quais?|quem|quantos?|como|tem|epis?|ca|cancele|mostre|me|liste)$", CI);
    private static final Pattern OPENS = Pattern.compile("^" + S + "*abr[ae]\\b");
    private static final Pattern PENDING = Pattern.compile("pendente|requisic");
    private static final Pattern IN_TRANSIT = Pattern.compile("transito|transporte");
    private static final Pattern TIMEKEEPING = Pattern.compile(
            "falt|atras|hora(s)? extra|extras|marca|batid|ponto|jornada|banco de horas|saldo|trabalhou");
    private static final Pattern PPE_WORD = Pattern.compile("\\bepis?\\b");
    private static final Pattern PPE_ITEM =
            Pattern.compile("\\bepis?\\b|materia|uniforme|luva|bota|capacete|oculos|protetor");
    private static final Pattern PPE_PANEL =
            Pattern.compile("troca|vencid|estoque|\\bca\\b|\\bcas\\b|painel|almoxarifado");
    private static final Pattern LAST_MONTH = Pattern.compile("mes passado|ultimo mes|mes anterior");
    private static final String[] MONTHS = {
        "janeiro", "fevereiro", "marco", "abril", "maio", "junho",
        "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };

    /** a tool to run before asking the model, with its arguments */
    public record PreRead(String tool, JsonNode args) {}

    public static boolean isHowTo(String question) {
        return HOW_TO.matcher(question).find() && !NOT_HOW_TO.matcher(question).find();
    }

    /** the data read beforehand for this question (nothing when it asks to open a screen) */
    public static List<PreRead> preReads(String question, JsonMapper json) {
        String n = AiTexts.norm(question);
        List<PreRead> out = new ArrayList<>();
        if (OPENS.matcher(n).find()) return out;
        if (PENDING.matcher(n).find()) out.add(new PreRead(AiPrompt.PPE_MOVEMENTS, args(json, "status", "PENDENTE")));
        if (IN_TRANSIT.matcher(n).find())
            out.add(new PreRead(AiPrompt.PPE_MOVEMENTS, args(json, "status", "EM_TRANSITO")));
        String name = properName(question);
        if (name != null
                && TIMEKEEPING.matcher(n).find()
                && !PPE_WORD.matcher(n).find()) {
            LocalDate[] period = period(n);
            out.add(new PreRead(
                    AiPrompt.PERSON_TIMESHEET,
                    args(json, "nome", name, "inicio", period[0].toString(), "fim", period[1].toString())));
        } else if (name != null && PPE_ITEM.matcher(n).find())
            out.add(new PreRead(AiPrompt.PERSON_PPE, args(json, "nome", name)));
        else if (PPE_PANEL.matcher(n).find() && out.isEmpty())
            out.add(new PreRead(AiPrompt.PPE_PANEL, json.createObjectNode()));
        return out;
    }

    /** a capitalized name in the question that is not its first word nor a question word */
    static String properName(String question) {
        List<String> candidates = new ArrayList<>();
        Matcher m = PROPER_NAME.matcher(question);
        while (m.find()) candidates.add(ARTICLE.matcher(m.group(0).strip()).replaceFirst(""));
        for (int i = 0; i < candidates.size(); i++) {
            String c = candidates.get(i);
            if (NOT_A_NAME.matcher(c).find() || (i == 0 && question.strip().startsWith(c))) continue;
            return c;
        }
        return null;
    }

    /** the month asked (a month name, "mês passado" or the current one) up to today when it is the current one */
    static LocalDate[] period(String normalized) {
        LocalDate today = DateUtils.todayDate();
        int month = 0;
        for (int i = 0; i < MONTHS.length; i++)
            if (normalized.contains(MONTHS[i])) {
                month = i + 1;
                break;
            }
        boolean last = LAST_MONTH.matcher(normalized).find();
        int current = today.getMonthValue();
        int year = today.getYear();
        if (month == 0) month = last ? (current == 1 ? 12 : current - 1) : current;
        if (month > current && !last) year--;
        else if (last && current == 1) year--;
        YearMonth ym = YearMonth.of(year, month);
        LocalDate end = ym.equals(YearMonth.from(today)) ? today : ym.atEndOfMonth();
        return new LocalDate[] {ym.atDay(1), end};
    }

    private static ObjectNode args(JsonMapper json, String... pairs) {
        ObjectNode n = json.createObjectNode();
        for (int i = 0; i < pairs.length; i += 2) n.put(pairs[i], pairs[i + 1]);
        return n;
    }
}
