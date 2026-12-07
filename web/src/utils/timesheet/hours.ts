/* Regras puras do tratamento de ponto (sem React; testadas em horas.test.ts) */
import { unaccent } from "../format.ts";

/** "0800", "800", "08:00" -> "08:00"; null se inválida */
export function normTime(v: unknown): string | null {
  let s = String(v ?? "").replace(/\D/g, "");
  if (s.length === 3) s = "0" + s;
  if (s.length !== 4) return null;
  const h = s.slice(0, 2) + ":" + s.slice(2);
  return /^([01]\d|2[0-3]):[0-5]\d$/.test(h) ? h : null;
}

/** "8", "800", "0800", "8:00", "8:5" -> "08:00" / "08:05"; null se inválida */
export function isTimeOk(v: string): string | null {
  const t = String(v).trim();
  if (!/\d/.test(t)) return null; // "xx" não vira 00:00
  if (t.includes(":")) {
    const [h = "", mm = "0"] = t.split(":");
    return normTime(h.padStart(2, "0") + mm.padStart(2, "0"));
  }
  const s = t.replace(/\D/g, "");
  return normTime(s.length <= 2 ? s.padStart(2, "0") + "00" : s);
}

/** hora digitada, no formato do corpo das rotas de inclusão ({time, dayOffset}) */
export interface ParsedTime {
  time: string;
  dayOffset: number;
}

/** "08:00 12:00 13:00 17:00" (espaço, vírgula ou ;) -> horas; hora menor que a anterior = passou da meia-noite */
export function parseTimes(
  txt: string,
  lastOfDay: string | null = null,
): { times: ParsedTime[] } | { error: string } {
  const parts = String(txt || "")
    .split(/[\s,;]+/)
    .filter(Boolean);
  const out: ParsedTime[] = [];
  let prior = lastOfDay;
  let termination = 0;
  for (const p of parts) {
    const h = isTimeOk(p);
    if (!h) return { error: `hora inválida "${p}" (use HH:MM)` };
    if (prior && h < prior) termination = 1;
    out.push({ time: h, dayOffset: termination });
    prior = h;
  }
  return { times: out };
}

/**
 * Madrugada digitada num dia que já tem batida da noite (ex.: já tem 22:00 e digitou 02:00): é do dia seguinte.
 * `existentes` = horas válidas (relógio/incluídas) do próprio dia.
 */
export function adjustOvernight(hours: ParsedTime[], existing: string[]): ParsedTime[] {
  const latest = [...existing].sort().slice(-1)[0];
  if (!latest || latest < "18:00") return hours;
  return hours.map((h) => (!h.dayOffset && h.time < "06:00" ? { ...h, dayOffset: 1 } : h));
}

/** minutos -> "HH:MM" */
export const hm = (m: number): string =>
  `${String(Math.floor(m / 60)).padStart(2, "0")}:${String(Math.round(m % 60)).padStart(2, "0")}`;

export interface Option {
  value: string;
  code: string | number;
  name: string;
}
/** acha a opção pelo código ("12", "12 – NOME") ou por parte do nome; 'varios' se ambíguo */
export function findOption(list: Option[], v: string): Option | "multiple" | null {
  const txt = v.trim();
  if (!txt) return null;
  const code = /^(\d+)\s*(–|-|$)/.exec(txt);
  if (code) {
    const x = list.find((y) => String(y.code) === code[1]);
    if (x) return x;
  }
  const n = unaccent(txt).toLowerCase();
  const candidate = list.filter((y) =>
    unaccent(y.code + " " + y.name)
      .toLowerCase()
      .includes(n),
  );
  return candidate.length === 1 ? (candidate[0] ?? null) : candidate.length ? "multiple" : null;
}

/** seleção com Shift: marca/desmarca o intervalo entre o último dia clicado e este */
export function select(
  sel: ReadonlySet<string>,
  days: string[],
  day: string,
  last: string | null,
  interval: boolean,
): Set<string> {
  const n = new Set(sel);
  if (interval && last && days.includes(last)) {
    const [a, b] = [days.indexOf(last), days.indexOf(day)].sort((x, y) => x - y) as [
      number,
      number,
    ];
    const toggle = !sel.has(day);
    for (const d of days.slice(a, b + 1)) {
      if (toggle) n.add(d);
      else n.delete(d);
    }
  } else if (n.has(day)) n.delete(day);
  else n.add(day);
  return n;
}

/** dia da semana curto + dd/mm */
export const shortDay = (d: string): string =>
  new Date(d + "T00:00").toLocaleDateString("pt-BR", {
    weekday: "short",
    day: "2-digit",
    month: "2-digit",
  });
