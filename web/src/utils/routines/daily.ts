/* Regras puras do Ponto diário e da Programação de abonos (testadas em daily.test.ts) */
import type { DailyDay, DailyItem } from "../../model/routines";
import { normTime } from "../timesheet/hours.ts";

/** "08:30" -> 510; null se inválida (aceita mais de 24 h) */
export const hm = (v: string) => {
  const m = /^(\d{1,3}):([0-5]\d)$/.exec(String(v || "").trim());
  return m ? Number(m[1]) * 60 + Number(m[2]) : null;
};
export const toHm = (m: number) =>
  `${String(Math.floor(m / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;
export const daySum = (d: string, n: number) => {
  const x = new Date(d + "T12:00");
  x.setDate(x.getDate() + n);
  return x.toISOString().slice(0, 10);
};

/** batidas válidas do dia (relógio e incluídas) */
export const validOnes = (d: DailyDay | null) =>
  (d?.punches ?? []).filter((m) => m.type === "O" || m.type === "I");

/** dia com pendência (falta ou alerta) */
export const isPending = (d: DailyDay | null) =>
  !!d && (d.status === "absence" || d.status === "alert");

/** origem do evento do dia (calculation | allowance | posting) -> texto/classe da tela ("" = do cálculo) */
export const eventSourceLabel = (source: string | null | undefined) =>
  source === "allowance" ? "abono" : source === "posting" ? "lancamento" : "";

/** linhas visíveis pela busca e pelo filtro "Mostrar" */
export function filterDaily(items: DailyItem[], search: string, filter: string) {
  const b = search.trim().toLowerCase();
  return items.filter((x) => {
    if (b && !`${x.name} ${x.badge} ${x.department ?? ""}`.toLowerCase().includes(b)) return false;
    const v = validOnes(x.day).length;
    if (filter === "pend") return isPending(x.day);
    if (filter === "sem") return !v;
    if (filter === "com") return v > 0;
    return true;
  });
}

/** batida menor que a anterior = passou da meia-noite: pertence a ESTE dia furando a virada (como no legado) */
export function planPunches(d: DailyDay | null, hs: string[]) {
  let lastPos =
    validOnes(d)
      .filter((m) => !m.dayOffset)
      .map((m) => m.time)
      .sort()
      .pop() ?? null;
  let rolledOver = validOnes(d).some((m) => m.dayOffset > 0);
  return hs.map((h) => {
    if (rolledOver || (lastPos && h < lastPos)) rolledOver = true;
    else lastPos = h;
    return { time: h, dayOffset: rolledOver ? 1 : 0 };
  });
}

/** "0800 1200; 13:00" -> horas normalizadas (null = inválida) */
export const parseHours = (text: string) =>
  String(text || "")
    .split(/[\s,;]+/)
    .filter(Boolean)
    .map(normTime);

/** datas do intervalo De/Até (no máximo 400), opcionalmente só de segunda a sexta */
export function intervalDates(from: string, until: string, businessDays: boolean) {
  const newOnes: string[] = [];
  for (
    let x = new Date(from + "T12:00");
    x.toISOString().slice(0, 10) <= until && newOnes.length < 400;
    x.setDate(x.getDate() + 1)
  ) {
    if (businessDays && (x.getDay() === 0 || x.getDay() === 6)) continue;
    newOnes.push(x.toISOString().slice(0, 10));
  }
  return newOnes;
}

/** depois de salvar/excluir: datas que já passaram e pessoas (antes + agora) a recalcular */
export function pastRecalculation(
  before: { employeeIds?: number[]; dates?: string[] } | undefined,
  now: { employeeIds: number[]; dates: string[] },
  today: string,
) {
  const dates = [...new Set([...(before?.dates ?? []), ...now.dates])]
    .filter((d) => d && d <= today)
    .sort();
  const employeeIds = [...new Set([...(before?.employeeIds ?? []), ...now.employeeIds])];
  return { dates, employeeIds };
}
