package com.projecterp.ponto.model;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/*
 * Text search of the person list by similarity: a digit query matches badge, payroll code, id or CPF (score 2); words
 * match the name by prefix (1), by containment (0.9) or by edit distance; the name starting with the whole query scores
 * 3. When some candidate scores 1.9 or more, only those are kept. Order: score, then name (pt-BR).
 */
public final class PersonSearchRanking {
    private PersonSearchRanking() {}

    /** a candidate: id, name, badge, payroll code, stored CPF */
    public record Candidate(Integer id, String name, String badge, String payrollCode, String cpf) {}

    /** a candidate whose score is at least this is a strong match (the weaker ones are dropped) */
    static final double STRONG = 1.9;

    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");
    private static final Pattern MARKS = Pattern.compile("\\p{M}");

    /** lower case, without accents, only letters/digits/spaces, single spaces, trimmed */
    public static String normalize(String s) {
        String x = MARKS.matcher(Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD))
                .replaceAll("")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll(" +", " ");
        return x.trim();
    }

    static int levenshtein(String a, String b) {
        if (a.equals(b)) return 0;
        if (a.isEmpty()) return b.length();
        if (b.isEmpty()) return a.length();
        int[] previous = new int[b.length() + 1];
        for (int i = 0; i <= b.length(); i++) previous[i] = i;
        for (int i = 1; i <= a.length(); i++) {
            int[] current = new int[b.length() + 1];
            current[0] = i;
            for (int j = 1; j <= b.length(); j++)
                current[j] = Math.min(
                        Math.min(previous[j] + 1, current[j - 1] + 1),
                        previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            previous = current;
        }
        return previous[b.length()];
    }

    static double wordScore(String w, String[] nameWords) {
        double best = 0;
        for (String n : nameWords) {
            if (n.startsWith(w)) return 1;
            if (w.length() >= 3 && n.contains(w)) {
                best = Math.max(best, 0.9);
                continue;
            }
            String base =
                    n.substring(0, Math.min(n.length(), Math.max(w.length(), Math.min(n.length(), w.length() + 2))));
            int d = Math.min(levenshtein(w, n), levenshtein(w, base));
            best = Math.max(best, 1 - (double) d / Math.max(w.length(), 1));
        }
        return best;
    }

    public static double relevance(String query, Candidate person) {
        String qn = normalize(query);
        String name = normalize(person.name());
        String[] nameWords = name.split(" ", -1);
        double score = 0;
        String digits = query.replaceAll("[^0-9]", "");
        if (!digits.isEmpty())
            for (String v : new String[] {
                person.badge(),
                person.payrollCode(),
                person.id() == null ? null : String.valueOf(person.id()),
                person.cpf()
            })
                if (v != null && v.replaceAll("[^0-9]", "").contains(digits)) {
                    score = 2;
                    break;
                }
        List<String> words = new ArrayList<>();
        for (String w : qn.split(" ", -1))
            if (!w.isEmpty() && !DIGITS_ONLY.matcher(w).find()) words.add(w);
        if (words.isEmpty()) return score;
        if (name.startsWith(String.join(" ", words))) return Math.max(score, 3);
        double sum = 0;
        boolean allMatch = true;
        for (String w : words) {
            double s = wordScore(w, nameWords);
            sum += s;
            if (!(s >= (w.length() <= 3 ? 1 : 0.7))) allMatch = false;
        }
        if (allMatch) score = Math.max(score, 1 + sum / words.size());
        return score;
    }

    /** the ids of the matching candidates, best first (only the strong ones when there are any) */
    public static List<Integer> rank(String query, List<Candidate> candidates) {
        record Hit(Integer id, double score, String name) {}
        List<Hit> hits = new ArrayList<>();
        for (Candidate c : candidates) {
            double s = relevance(query, c);
            if (s > 0) hits.add(new Hit(c.id(), s, normalize(c.name())));
        }
        if (hits.stream().anyMatch(h -> h.score() >= STRONG)) hits.removeIf(h -> h.score() < STRONG);
        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        hits.sort(Comparator.comparingDouble(Hit::score).reversed().thenComparing(Hit::name, collator));
        List<Integer> ids = new ArrayList<>();
        for (Hit h : hits) ids.add(h.id());
        return ids;
    }
}
