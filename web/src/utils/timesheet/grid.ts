/* regras puras da grade do tratamento de ponto (testadas em grid.test.ts) */
import type { Day, Employee, Punch, Suggestion } from "../../model/timesheet.ts";
import { PUNCH_TITLE } from "../../constants/timesheet.ts";
import { adjustOvernight, parseTimes, shortDay, type ParsedTime } from "./hours.ts";
import { isValid } from "./marks.ts";

export type SuggestionInfo = Pick<Suggestion, "include" | "disregard" | "result">;
export type Sugs = Map<string, SuggestionInfo>;
export type PunchAction = "desconsiderar" | "restaurar" | "excluir" | "corrigir" | "incluir";
export interface ApprovalItem {
  date: string;
  include: Suggestion["include"];
  disregard: Suggestion["disregard"];
}

/** cópia do conjunto com `k` invertido (tira se tem, põe se não tem) */
export function toggled<T>(s: Set<T>, k: T): Set<T> {
  const n = new Set(s);
  if (n.has(k)) n.delete(k);
  else n.add(k);
  return n;
}

/** monta o lote de inclusão a partir das horas digitadas por dia; para no primeiro dia com erro */
export function inclusionBatch(
  days: Day[],
  values: Record<string, string>,
): { error?: string; items: Array<{ date: string; hours: ParsedTime[] }> } {
  const batch: Array<{ date: string; hours: ParsedTime[] }> = [];
  for (const d of days) {
    const txt = values[d.date]?.trim();
    if (!txt) continue;
    const r = parseTimes(txt);
    if ("error" in r) return { error: `${shortDay(d.date)}: ${r.error}.`, items: [] };
    const existing = d.punches.filter((x) => isValid(x) && !x.dayOffset).map((x) => x.time);
    batch.push({ date: d.date, hours: adjustOvernight(r.times, existing) });
  }
  return { items: batch };
}

/** ordem da batida no dia (minutos, contando o deslocamento de dia) */
const punchKey = (m: Punch) =>
  (m.dayOffset || 0) * 1440 + Number(m.time.slice(0, 2)) * 60 + Number(m.time.slice(3));

// TODAS as batidas ficam na linha do dia: as colunas crescem até o dia com mais batidas (+1 par livre para incluir)
export function dayPunches(d: Day, fm: boolean, sug: SuggestionInfo | undefined): Punch[] {
  const isVisible = (m: Punch) => fm || (m.type !== "F" && m.type !== "D");
  const base = d.punches.filter(isVisible);
  if (!sug) return base;
  const toRemove = new Map(sug.disregard.map((x) => [x.id, x.reason]));
  return [
    ...base
      .filter((m) => m.type !== "F")
      .map(
        (m): Punch => (toRemove.has(m.id) ? { ...m, type: "SD", reason: toRemove.get(m.id) } : m),
      ),
    ...sug.include.map(
      (s): Punch => ({
        id: 0,
        time: s.time,
        type: "S",
        dayOffset: s.dayOffset,
        reason: s.reason,
      }),
    ),
  ].sort((a, b) => punchKey(a) - punchKey(b));
}

/** quantas colunas de batida (pares E/S): no mínimo 6, sempre com um par livre */
export function slotCount(lists: Punch[][]): number {
  const maxM = Math.max(0, ...lists.map((l) => l.length));
  return Math.max(6, Math.ceil((maxM + 1) / 2) * 2);
}

/** título (dica) de uma batida na grade */
export const punchTitle = (m: Punch): string =>
  (m.type === "S" || m.type === "SD"
    ? PUNCH_TITLE[m.type] + (m.reason ? ` (${m.reason})` : "")
    : PUNCH_TITLE[m.type]) + (m.justification ? " — justificativa: " + m.justification : "");

/** totais da barra de sugestões */
export function suggestionTotals(vals: SuggestionInfo[]) {
  return {
    nb: vals.reduce((s, x) => s + x.include.length, 0),
    nd: vals.reduce((s, x) => s + x.disregard.length, 0),
    zeroed: vals.filter((x) => x.result?.ok).length,
    surplus: vals.filter((x) => x.result && !x.result.ok).length,
  };
}

/** sugestões a aprovar: todas ou só as dos dias marcados */
export const approvalItems = (sugs: Sugs, sel: Set<string>, checkedOnly: boolean): ApprovalItem[] =>
  [...sugs]
    .filter(([d]) => !checkedOnly || sel.has(d))
    .map(([date, s]) => ({ date, include: s.include, disregard: s.disregard }));

/** corpo de POST /suggestions/approve: `items[{date, disregard[] (ids), include[{time, dayOffset}]}]` */
export const approvalBody = (items: ApprovalItem[]) =>
  items.map((it) => ({
    date: it.date,
    disregard: it.disregard.map((x) => x.id),
    include: it.include.map((h) => ({ time: h.time, dayOffset: h.dayOffset })),
  }));

/** sugestões vindas da API -> mapa por dia */
export const suggestionMap = (list: Suggestion[]): Sugs =>
  new Map(
    list.map((s) => [
      s.date,
      {
        include: s.include ?? [],
        disregard: s.disregard ?? [],
        result: s.result,
      },
    ]),
  );

/** opções do menu de uma batida, na ordem em que aparecem */
export function punchMenuItems(m: Punch): Array<[PunchAction, string, string]> {
  const items: Array<[PunchAction, string, string]> = [];
  if (m.type === "O" || m.type === "I") items.push(["corrigir", "ti-pencil", "Corrigir a hora…"]);
  if (m.type === "O") items.push(["desconsiderar", "ti-eye-off", "Desconsiderar batida"]);
  if (m.type === "D") items.push(["restaurar", "ti-restore", "Restaurar batida"]);
  if (m.type === "I" || m.type === "F")
    items.push([
      "excluir",
      "ti-trash",
      m.type === "F" ? "Remover F.M." : "Excluir batida incluída",
    ]);
  items.push([
    "incluir",
    "ti-plus",
    m.type === "F" ? "Incluir a batida que falta…" : "Incluir outra batida neste dia",
  ]);
  return items;
}

/** busca de colaborador por parte do nome ou crachá exato (até 80) */
export function searchEmployees(list: Employee[], q: string): Array<Employee & { i: number }> {
  const t = q.trim().toLowerCase();
  return list
    .map((x, i) => ({ ...x, i }))
    .filter((x) => !t || x.name.toLowerCase().includes(t) || String(x.badge ?? "") === t)
    .slice(0, 80);
}

/** valor de um <select> de id -> número para o corpo (vazio = null) */
export const idOrNull = (v: string | number | null | undefined): number | null =>
  v === "" || v == null || Number.isNaN(Number(v)) ? null : Number(v);
