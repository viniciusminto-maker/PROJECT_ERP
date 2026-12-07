/* Regras puras dos cadastros auxiliares (sem React; testadas em regras.test.ts) */
import { unaccent } from "../format.ts";
import { MS_PER_DAY } from "../constants.ts";

/** dia do horário (ScheduleDayDTO): marcações "HH:MM" e o dia da marcação em `<campo>Day` (1, 2, 3) */
export type ScheduleDay = Record<string, string | number | boolean | null | undefined> & {
  index: number;
  /** workday | weeklyRest | compensated | free */
  type: string;
};
/** dia da escala (RosterDayDTO / RosterDayInputDTO) */
export type RosterDay = { type: "T" | "F" | "D"; scheduleId?: number | null };

/** campo numérico da tela -> inteiro para a API (vazio = null) */
export const intOrNull = (v: unknown): number | null => {
  if (v === null || v === undefined || String(v).trim() === "") return null;
  const n = Number(String(v).trim());
  return Number.isFinite(n) ? Math.trunc(n) : null;
};
/**
 * decimal da tela ("1,60") -> número para a API; vazio = null. Texto que não é número vira -1 para a API
 * recusar com a mesma mensagem de antes ("Fator inválido..."), em vez de gravar outro valor sem avisar.
 */
export const decimalOrNull = (v: unknown): number | null => {
  if (v === null || v === undefined) return null;
  const t = String(v).trim().replace(",", ".");
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : -1;
};

/* ---------- hora HH:MM: digita "0800" e vira "08:00"; "longo" aceita mais de 23 h (limites) ---------- */
export function maskTime(v: string, isLong = false): string {
  let d = v.replace(/\D/g, "");
  if (!isLong) d = d.slice(0, 4);
  return d.length >= 3 ? d.slice(0, d.length - 2) + ":" + d.slice(-2) : d;
}
/** normaliza na saída do campo; null = inválida */
export function normalizeTime(v: string, isLong = false): string | null {
  const t = v.trim();
  if (!t) return "";
  const m = /^(\d{1,5}):?(\d{2})$/.exec(t.replace(":", "").length <= 2 ? t + "00" : t);
  if (!m) return null;
  const h = Number(m[1]);
  if (Number(m[2]) > 59 || (!isLong && h > 23)) return null;
  return String(h).padStart(2, "0") + ":" + m[2];
}
export const minutes = (s?: string | null) => {
  const m = /^(\d+):(\d{2})$/.exec(s ?? "");
  return m ? Number(m[1]) * 60 + Number(m[2]) : null;
};
export const hhmm = (m: number | null | undefined) =>
  m === null || m === undefined || Number.isNaN(m)
    ? ""
    : String(Math.floor(m / 60)).padStart(2, "0") + ":" + String(m % 60).padStart(2, "0");

/** CNPJ numérico ou alfanumérico (07/2026): cada caractere vale (ASCII − 48); os 2 últimos são números */
export function isValidCnpj(c: string) {
  if (!/^[0-9A-Z]{12}\d{2}$/.test(c) || /^(\d)\1+$/.test(c)) return false;
  const calc = (n: number) => {
    let s = 0;
    let p = n - 7;
    for (let i = 0; i < n; i++) {
      s += (c.charCodeAt(i) - 48) * p--;
      if (p < 2) p = 9;
    }
    const r = s % 11;
    return r < 2 ? 0 : 11 - r;
  };
  return calc(12) === Number(c[12]) && calc(13) === Number(c[13]);
}
export function isValidCpfDoc(c: string) {
  if (c.length !== 11 || /^(\d)\1+$/.test(c)) return false;
  for (const n of [9, 10]) {
    let s = 0;
    for (let i = 0; i < n; i++) s += Number(c[i]) * (n + 1 - i);
    if (((s * 10) % 11) % 10 !== Number(c[n])) return false;
  }
  return true;
}
export function maskDocument(type: string, v: string) {
  if (type === "CNPJ") {
    const d = v
      .toUpperCase()
      .replace(/[^0-9A-Z]/g, "")
      .slice(0, 14);
    const p = [d.slice(0, 2), d.slice(2, 5), d.slice(5, 8), d.slice(8, 12), d.slice(12)];
    return {
      texto:
        p[0] +
        (p[1] ? "." + p[1] : "") +
        (p[2] ? "." + p[2] : "") +
        (p[3] ? "/" + p[3] : "") +
        (p[4] ? "-" + p[4] : ""),
      puro: d,
    };
  }
  const d = v.replace(/\D/g, "").slice(0, 11);
  return {
    texto: d
      .replace(/(\d{3})(\d)/, "$1.$2")
      .replace(/(\d{3})(\d)/, "$1.$2")
      .replace(/(\d{3})(\d{1,2})$/, "$1-$2"),
    puro: d,
  };
}

/** jornada do dia (mesma regra do servidor); null = horários fora de ordem */
export function workdayOfDay(d: ScheduleDay): number | null | undefined {
  if (d.type !== "workday") return undefined;
  const abs = (c: string) => {
    const m = minutes(String(d[c] ?? ""));
    return m === null ? null : (Number(d[c + "Day"] || 1) - 1) * 1440 + m;
  };
  const s = ["start", "mealStart", "mealEnd", "end"].map(abs);
  let t: number | null = null;
  if (s[0] != null && s[1] != null) {
    t = s[1] - s[0];
    if (s[2] != null && s[3] != null) t += s[3] - s[2];
  }
  const seq = s.filter((x): x is number => x !== null);
  const ok =
    t !== null &&
    t > 0 &&
    seq.every((x, k) => k === 0 || x > (seq[k - 1] ?? 0)) &&
    (s[2] === null) === (s[3] === null);
  return ok ? t : null;
}

/** os próximos 14 dias da escala a partir de hoje: T, F ou D */
export function rosterPreview(
  begin: string,
  days: RosterDay[],
  today: Date,
): Array<{ date: Date; type: RosterDay["type"] }> {
  if (!begin || !days.length) return [];
  const base = new Date(begin + "T00:00");
  const h = new Date(today);
  h.setHours(0, 0, 0, 0);
  return Array.from({ length: 14 }, (_, k) => {
    const d = new Date(h);
    d.setDate(d.getDate() + k);
    const n = Math.round((d.getTime() - base.getTime()) / MS_PER_DAY);
    return { date: d, type: days[((n % days.length) + days.length) % days.length]?.type ?? "T" };
  });
}

/** feriado móvel: muda de data a cada ano (nunca "repete todo ano") */
export const isMovable = (s: string) =>
  /SEXTA.FEIRA SANTA|PAIX[AÃ]O|CARNAVAL|CORPUS|P[AÁ]SCOA|CINZAS/i.test(unaccent(s || ""));

export const pctOk = (v: string) =>
  v !== "" && !Number.isNaN(Number(v)) && Number(v) >= 50 && Number(v) <= 300;
