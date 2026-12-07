package com.projecterp.ponto.services.ai;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.utils.TextUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/*
 * What the Maya knows about using the system: docs/MANUAL_DE_USO.md, MAPA_DE_TELAS_SITE.md (web panel, every screen with
 * its buttons) and MAPA_DE_TELAS_APP.md (the phone app), split in sections and searched by words. The map sections start
 * with [Site] or [App], so the answer says which of the two it is talking about.
 */
@Slf4j
@Component
public class AiKnowledgeBase {
    private static final String[][] FILES = {
        {"MANUAL_DE_USO.md", ""}, {"MAPA_DE_TELAS_SITE.md", "site"}, {"MAPA_DE_TELAS_APP.md", "app"}
    };
    private static final int MIN_SECTION = 40;
    private static final int MAX_SECTIONS = 3;
    private static final Pattern HEADING = Pattern.compile("^#{2,3} (.+)");
    private static final Set<String> STOP_WORDS =
            Set.of("como", "faco", "fazer", "para", "onde", "qual", "que", "uma", "tela", "consigo", "posso", "devo");
    private static final Pattern MENTIONS_APP = Pattern.compile("\\b(app|aplicativo|celular|tablet|totem|apk)\\b");
    private static final Pattern MENTIONS_SITE = Pattern.compile("\\b(site|navegador|computador|painel)\\b");
    private static final Pattern TABLE_RULE =
            Pattern.compile("^" + AiTexts.SPACE + "*\\|?[-:| ]+\\|" + AiTexts.SPACE + "*$", Pattern.MULTILINE);

    /** everyday words -> the terms of the manual and the maps (the search is by words) */
    private static final String[][] SYNONYMS = {
        {"bater ponto|marcar ponto|bater o ponto|registrar o ponto|picar", "registrar ponto marcacao"},
        {"celular|telefone|tablet|totem|aplicativo|\\bapp\\b|apk", "app"},
        {"site|navegador|computador|painel web|sistema web", "site painel"},
        {"matricula", "folha"},
        {"cracha", "cracha folha"},
        {
            "planilha|excel|xlsx|csv|importar|exportar|em massa|em lote|molde|carga",
            "planilhas importar exportar modelo cadastro"
        },
        {"almoxarifado|estoque", "estoque almoxarifado de qual estoque sai"},
        {"atestado|abonar|abono|justificar falta", "abono justificativa tratamento lancar abono"},
        // vacation/leaves/dismissal are IN THE PERSON RECORD (Contact block), not in the allowance schedules
        {
            "ferias|afastament|licenca|inss|maternidade|auxilio doenca|deslig|demiti|demissao|rescisao",
            "ferias afastamentos desligamento bloco contato lancar"
        },
        {"mudar horario|trocar horario|troca de horario|alterar horario|escala", "horario escala manutencao geral"},
        {"hora extra|extras|he\\b", "hora extra parametros banco de horas"},
        {"folha de ponto|cartao de ponto|espelho", "espelho de ponto"},
        {"recibo|comprovante|ticket", "comprovante"},
        {
            "esqueceu de bater|esqueci|incluir batida|batida faltando|marcacao faltando",
            "tratamento de ponto incluir marcacao"
        },
        {"fechar o mes|fechar mes|fechamento", "fechamento de periodo"},
        {"requisicao|pedido de epi|pedir epi", "requisicao epi pendente"},
        {"dar epi|entregar epi|entrega", "entregar epi termo"},
        {"foto|rosto|face|reconhecimento", "face rosto reconhecimento facial"},
        {"funcionario|colaborador|empregado|trabalhador", "colaborador pessoa"},
        {"senha|esqueci a senha|trocar senha", "senha nova senha usuario"},
        {"relogio|rep\\b|afd", "afd relogio importar"},
        {"feriado", "feriado calendario"},
        {"historico|auditoria|quem alterou|quem mudou", "log alteracoes log do sistema"},
        {"assinar|assinatura|documento", "documentos assinatura"},
        {"estoque|almoxarifado|inventario", "estoque almoxarifado inventario"},
        {"professor|aula", "hora-aula professor aulas"},
        {"cerca|gps|localizacao|raio", "locais de registro cerca"},
    };

    private record Section(String title, String text, String origin) {}

    private record Scored(Section section, int points) {}

    private final Path docs;
    private volatile List<Section> sections;

    /** the docs folder of the project (resolved on the first question, after the configuration is loaded) */
    public AiKnowledgeBase() {
        this(null);
    }

    public AiKnowledgeBase(Path docs) {
        this.docs = docs;
    }

    /** the question plus the manual's terms for the everyday words in it */
    public static String expand(String question) {
        String n = AiTexts.norm(question);
        StringBuilder extra = new StringBuilder();
        for (String[] s : SYNONYMS)
            if (Pattern.compile("\\b(" + s[0] + ")").matcher(n).find())
                extra.append(' ').append(s[1]);
        return question + extra;
    }

    /**
     * Up to 3 similar sections for the question. origin: where the person asks from ("site" in the panel); a question
     * that mentions the app/phone gets the app first, one that mentions the site gets the site first.
     */
    public String search(String question, String origin) {
        String normalized = AiTexts.norm(question);
        String prefers = MENTIONS_APP.matcher(normalized).find()
                ? "app"
                : MENTIONS_SITE.matcher(normalized).find() ? "site" : "";
        List<String> terms = terms(question);
        if (terms.isEmpty()) return "Diga o assunto (ex.: \"entregar EPI\").";
        List<Scored> scored = score(terms, prefers, origin);
        if (scored.isEmpty()) return "Nada no manual sobre isso.";
        return render(pick(scored, prefers));
    }

    /** step 1: the words of the question (with the synonyms), cut to their stems */
    private static List<String> terms(String question) {
        List<String> terms = new ArrayList<>();
        for (String t : AiTexts.norm(expand(question)).split("[^a-z0-9]+", -1)) {
            if (t.length() <= 2 || STOP_WORDS.contains(t)) continue;
            terms.add(t.length() > 4 ? t.substring(0, Math.max(4, Math.min(6, t.length() - 1))) : t);
        }
        return terms;
    }

    /** step 2: points per section (title words weigh more; the side the person mentioned or asks from goes first) */
    private List<Scored> score(List<String> terms, String prefers, String origin) {
        List<Scored> out = new ArrayList<>();
        for (Section s : sections()) {
            String text = AiTexts.norm(s.text());
            String title = AiTexts.norm(s.title());
            int points = 0;
            for (String w : terms) {
                if (title.contains(w)) points += 8;
                points += Math.min(4, occurrences(text, w));
            }
            if (points > 0 && !prefers.isEmpty() && prefers.equals(s.origin())) points += 10;
            else if (points > 0
                    && prefers.isEmpty()
                    && !s.origin().isEmpty()
                    && s.origin().equals(origin)) points += 3;
            if (points > 0) out.add(new Scored(s, points));
        }
        out.sort((a, b) -> b.points() - a.points());
        return out;
    }

    /** step 3: the best one and up to 2 close ones; the other side (site/app) comes along when nobody said which */
    private static List<Scored> pick(List<Scored> scored, String prefers) {
        Scored best = scored.get(0);
        List<Scored> use = new ArrayList<>(List.of(best));
        for (Scored x : scored.subList(1, scored.size())) {
            if (use.size() >= MAX_SECTIONS || x.points() < best.points() * 0.6) break;
            boolean otherSide = !x.section().origin().isEmpty()
                    && !x.section().origin().equals(best.section().origin());
            if (x.points() >= best.points() * 0.8 || (otherSide && prefers.isEmpty())) use.add(x);
        }
        return use;
    }

    /** step 4: the text for the model, each part marked NO APP / NO SITE */
    private static String render(List<Scored> use) {
        List<String> parts = new ArrayList<>();
        int max = use.size() > 2 ? 900 : 1100;
        for (Scored x : use) {
            String side = "app".equals(x.section().origin())
                    ? "NO APP (celular/tablet): "
                    : "site".equals(x.section().origin()) ? "NO SITE (painel web): " : "";
            parts.add(side + TextUtils.truncate(lean(x.section().text()), max));
        }
        return String.join("\n---\n", parts);
    }

    private static int occurrences(String text, String word) {
        int n = 0;
        for (int i = text.indexOf(word); i >= 0; i = text.indexOf(word, i + word.length())) n++;
        return n;
    }

    /** markdown without images, links (their text stays) and table rules */
    private static String lean(String t) {
        String noLinks = t.replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "").replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");
        return TABLE_RULE.matcher(noLinks).replaceAll("").replaceAll("\\n{3,}", "\n\n");
    }

    private List<Section> sections() {
        List<Section> s = sections;
        if (s == null) sections = s = load();
        return s;
    }

    private List<Section> load() {
        List<Section> out = new ArrayList<>();
        Path dir = docs != null
                ? docs
                : AppConfig.root() == null ? Path.of("docs") : AppConfig.root().resolve("docs");
        for (String[] file : FILES) {
            String md;
            try {
                md = Files.readString(dir.resolve(file[0]), StandardCharsets.UTF_8);
            } catch (IOException e) {
                log.warn("Maya knowledge file missing: {}", file[0]);
                continue;
            }
            md = md.replaceAll("<!-- print -->[\\s\\S]*?<!-- /print -->", "").replaceAll("<[^>]+>", "");
            for (String part : md.split("\n(?=#{2,3} )", -1)) {
                Matcher m = HEADING.matcher(part);
                String title = m.find() ? m.group(1) : "";
                String text = part.strip();
                String origin = !file[1].isEmpty()
                        ? file[1]
                        : title.startsWith("[App]") ? "app" : title.startsWith("[Site]") ? "site" : "";
                if (text.length() > MIN_SECTION) out.add(new Section(title, text, origin));
            }
        }
        return out;
    }
}
