package com.projecterp.ponto.services.personsextra;

import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/*
 * The workday timeline of a person (schedule H or roster E, each valid from a date to a date): applying an inclusion or
 * a removal splits, shortens, postpones or removes the validities it touches, fills the gaps by extending the previous
 * one (or the first back to the admission) and joins equal neighbours; every adjustment becomes an alert the user sees
 * before saving. Dates are "yyyy-mm-dd" text compared as text, as before; an open end is OPEN_END.
 * Pure rules (no database): used by the workday screen and the general maintenance.
 */
final class WorkdayTimeline {
    private WorkdayTimeline() {}

    /** the end of a validity without end */
    static final String OPEN_END = "9999-12-31";

    /** the start of an implicit validity when the person has no admission date */
    static final String NO_ADMISSION_START = "1900-01-01";

    static final String SCHEDULE = "H";
    static final String ROSTER = "E";

    /** a validity being worked on (mutable while the timeline is resolved) */
    static final class Entry {
        Integer id;
        String type;
        Integer ref;
        String description;
        String start;
        String end;
        boolean implicit;
        Integer orig;

        Entry(Integer id, String type, Integer ref, String description, String start, String end) {
            this.id = id;
            this.type = type;
            this.ref = ref;
            this.description = description;
            this.start = start;
            this.end = end;
        }

        Entry copy() {
            Entry e = new Entry(id, type, ref, description, start, end);
            e.implicit = implicit;
            e.orig = orig;
            return e;
        }

        boolean roster() {
            return ROSTER.equals(type);
        }
    }

    /**
     * the person and the stored timeline: current schedule/roster (ids, descriptions), admission and open period start
     * ("yyyy-mm-dd" or null), the stored validities (end null = open) by start
     */
    record Context(
            Integer scheduleId,
            Integer rosterId,
            String scheduleDescription,
            String rosterDescription,
            String name,
            List<Entry> history,
            String admission,
            String periodStart) {}

    /** the timeline after the operation, the alerts, the blockers and the lowest date touched (recalculate from) */
    record Resolution(List<Entry> entries, List<String> alerts, List<String> blockers, String lowest) {}

    static String addDays(String iso, int n) {
        return DateUtils.iso(LocalDate.parse(iso).plusDays(n));
    }

    static boolean lower(String a, String b) {
        return a.compareTo(b) < 0;
    }

    static boolean greater(String a, String b) {
        return a.compareTo(b) > 0;
    }

    private static String caption(Entry h) {
        return (h.roster() ? "escala" : "horário") + " \"" + h.description + "\" (" + DateUtils.isoToBr(h.start) + " "
                + (OPEN_END.equals(h.end) ? "em diante" : "a " + DateUtils.isoToBr(h.end)) + ")";
    }

    private static boolean present(Integer v) {
        return v != null && v != 0;
    }

    /** applies a removal (removeId) and/or an inclusion (added, end null = open) to the timeline */
    static Resolution resolve(Context ctx, Integer removeId, Entry added) {
        List<String> alerts = new ArrayList<>();
        List<Entry> row = startingRow(ctx, alerts);
        String[] lowest = {null};
        if (removeId != null && removeId != 0) remove(row, removeId, alerts, lowest);
        if (added != null) row = include(row, added, alerts, lowest);
        row.sort(Comparator.comparing(e -> e.start));
        fillGaps(row, ctx.admission(), alerts);
        List<Entry> joined = joinNeighbours(row);
        List<String> blockers = blockers(ctx, added);
        if (lowest[0] != null && ctx.periodStart() != null && lower(lowest[0], ctx.periodStart()))
            alerts.add("A alteração vale a partir de " + DateUtils.isoToBr(lowest[0])
                    + ", dentro de período já FECHADO (o período aberto começa em "
                    + DateUtils.isoToBr(ctx.periodStart())
                    + "): será preciso reabrir o período e fechar de novo.");
        return new Resolution(joined, alerts, blockers, lowest[0]);
    }

    /** the stored validities (open end = OPEN_END); without history, the current schedule/roster since admission */
    private static List<Entry> startingRow(Context ctx, List<String> alerts) {
        List<Entry> row = new ArrayList<>();
        for (Entry h : ctx.history()) {
            Entry x = h.copy();
            x.end = h.end == null ? OPEN_END : h.end;
            x.orig = h.id;
            row.add(x);
        }
        if (row.isEmpty() && (present(ctx.scheduleId()) || present(ctx.rosterId()))) {
            boolean roster = present(ctx.rosterId());
            Entry e = new Entry(
                    null,
                    roster ? ROSTER : SCHEDULE,
                    roster ? ctx.rosterId() : ctx.scheduleId(),
                    roster ? ctx.rosterDescription() : ctx.scheduleDescription(),
                    ctx.admission() == null ? NO_ADMISSION_START : ctx.admission(),
                    OPEN_END);
            e.implicit = true;
            row.add(e);
            alerts.add("Não havia histórico: " + (roster ? "a escala" : "o horário") + " atual (\"" + e.description
                    + "\") passa a valer desde a admissão (" + DateUtils.isoToBr(e.start) + ").");
        }
        return row;
    }

    private static void remove(List<Entry> row, Integer removeId, List<String> alerts, String[] lowest) {
        Entry target = row.stream()
                .filter(h -> Objects.equals(h.id, removeId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Vigência não encontrada (atualize a tela)."));
        if (row.size() == 1)
            throw new BusinessException("Esta é a única jornada do colaborador e não pode ser excluída. Para trocar,"
                    + " inclua uma nova vigência.");
        row.remove(target);
        mark(lowest, target.start);
        alerts.add("Excluída: " + (target.roster() ? "escala" : "horário") + " \"" + target.description + "\" de "
                + DateUtils.isoToBr(target.start) + " "
                + (OPEN_END.equals(target.end) ? "em diante" : "a " + DateUtils.isoToBr(target.end)) + ".");
    }

    private static void mark(String[] lowest, String date) {
        if (date != null && !date.isEmpty() && (lowest[0] == null || lower(date, lowest[0]))) lowest[0] = date;
    }

    /** the new validity cuts what it touches */
    private static List<Entry> include(List<Entry> row, Entry added, List<String> alerts, String[] lowest) {
        Entry n = added.copy();
        n.end = added.end == null ? OPEN_END : added.end;
        n.id = null;
        mark(lowest, n.start);
        List<Entry> out = new ArrayList<>();
        for (Entry h : row) {
            if (lower(h.end, n.start) || greater(h.start, n.end)) {
                out.add(h); // does not touch
                continue;
            }
            String desc = caption(h);
            Entry left = null;
            Entry right = null;
            if (lower(h.start, n.start)) {
                left = h.copy();
                left.end = addDays(n.start, -1);
            }
            if (greater(h.end, n.end)) {
                right = h.copy();
                right.start = addDays(n.end, 1);
                right.id = left != null ? null : h.id;
                right.orig = left != null ? null : h.orig;
            }
            if (left != null) out.add(left);
            if (right != null) out.add(right);
            if (left == null && right == null)
                alerts.add("Removida: " + desc + ", que fica inteira dentro da nova vigência.");
            else if (left != null && right != null)
                alerts.add("Dividida: " + desc + " — continua até " + DateUtils.isoToBr(left.end)
                        + " e volta a valer em " + DateUtils.isoToBr(right.start) + ".");
            else if (left != null) {
                if (!h.implicit && !OPEN_END.equals(h.end))
                    alerts.add("Encurtada: " + desc + " passa a terminar em " + DateUtils.isoToBr(left.end) + ".");
            } else alerts.add("Adiada: " + desc + " passa a começar em " + DateUtils.isoToBr(right.start) + ".");
        }
        out.add(n);
        return out;
    }

    /** gaps: the previous validity is extended; before the first one, it starts at the admission */
    private static void fillGaps(List<Entry> row, String admission, List<String> alerts) {
        for (int i = 1; i < row.size(); i++) {
            Entry a = row.get(i - 1);
            Entry b = row.get(i);
            if (lower(addDays(a.end, 1), b.start)) {
                alerts.add("Sem jornada de " + DateUtils.isoToBr(addDays(a.end, 1)) + " a "
                        + DateUtils.isoToBr(addDays(b.start, -1)) + ": \"" + a.description
                        + "\" foi estendido(a) para cobrir esses dias.");
                a.end = addDays(b.start, -1);
            }
        }
        if (admission != null && !admission.isEmpty() && !row.isEmpty() && greater(row.get(0).start, admission)) {
            alerts.add("Sem jornada entre a admissão (" + DateUtils.isoToBr(admission) + ") e "
                    + DateUtils.isoToBr(addDays(row.get(0).start, -1)) + ": \"" + row.get(0).description
                    + "\" passa a valer desde a admissão.");
            row.get(0).start = admission;
        }
    }

    private static List<Entry> joinNeighbours(List<Entry> row) {
        List<Entry> joined = new ArrayList<>();
        for (Entry h : row) {
            Entry u = joined.isEmpty() ? null : joined.get(joined.size() - 1);
            if (u != null
                    && Objects.equals(u.type, h.type)
                    && Objects.equals(u.ref, h.ref)
                    && addDays(u.end, 1).equals(h.start)) {
                u.end = h.end;
                if (!present(u.id) && present(h.id)) {
                    u.id = h.id;
                    u.orig = h.orig;
                }
            } else joined.add(h.copy());
        }
        return joined;
    }

    private static List<String> blockers(Context ctx, Entry added) {
        List<String> blockers = new ArrayList<>();
        if (added == null) return blockers;
        if (ctx.admission() != null && !ctx.admission().isEmpty() && lower(added.start, ctx.admission()))
            blockers.add("A vigência não pode começar antes da admissão (" + DateUtils.isoToBr(ctx.admission()) + ").");
        if (added.end != null && !added.end.isEmpty() && lower(added.end, added.start))
            blockers.add("A data final não pode ser menor que a inicial.");
        return blockers;
    }

    /** the validity in force today (or the last one started, or the first) */
    static Entry current(List<Entry> entries, String today) {
        for (Entry h : entries) if (!greater(h.start, today) && !lower(h.end, today)) return h;
        for (Entry h : entries.reversed()) if (!greater(h.start, today)) return h;
        return entries.isEmpty() ? null : entries.get(0);
    }

    /** problems of the stored timeline shown on the screen (missing end, gaps, overlaps, no workday today) */
    static List<String> historyAlerts(Context ctx, String today) {
        List<String> al = new ArrayList<>();
        List<Entry> h = ctx.history();
        if (h.isEmpty()) return al;
        for (int i = 1; i < h.size(); i++) {
            Entry a = h.get(i - 1);
            Entry b = h.get(i);
            if (a.end == null)
                al.add("\"" + a.description + "\" (desde " + DateUtils.isoToBr(a.start)
                        + ") está sem data final, mas existe vigência posterior em " + DateUtils.isoToBr(b.start)
                        + ".");
            else if (lower(addDays(a.end, 1), b.start))
                al.add("Sem jornada de " + DateUtils.isoToBr(addDays(a.end, 1)) + " a "
                        + DateUtils.isoToBr(addDays(b.start, -1)) + ".");
            else if (!lower(a.end, b.start))
                al.add("Vigências sobrepostas: \"" + a.description + "\" até " + DateUtils.isoToBr(a.end) + " e \""
                        + b.description + "\" desde " + DateUtils.isoToBr(b.start) + ".");
        }
        if (ctx.admission() != null && greater(h.get(0).start, ctx.admission()))
            al.add("Sem jornada entre a admissão (" + DateUtils.isoToBr(ctx.admission()) + ") e "
                    + DateUtils.isoToBr(addDays(h.get(0).start, -1)) + ".");
        Entry last = h.get(h.size() - 1);
        if (last.end != null && lower(last.end, today))
            al.add("A última vigência terminou em " + DateUtils.isoToBr(last.end)
                    + ": hoje o colaborador está sem jornada no histórico.");
        return al;
    }
}
