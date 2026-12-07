/* Regras puras das seções que gravam na hora: cerca virtual, mensagens e aulas (testadas em extras.test.ts) */
import { formatDateTimeBr } from "../format.ts";

const pad = (n: number) => String(n).padStart(2, "0");
/** data local em AAAA-MM-DD */
export const iso = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
/** AAAA-MM-DD(...) -> DD/MM/AAAA; vazio sem data */
export const br = (s?: string | null) =>
  s ? String(s).slice(0, 10).split("-").reverse().join("/") : "";
/** raio legível: "250 m" / "1,5 km" */
export const meters = (r: number) =>
  r >= 1000
    ? (r / 1000).toLocaleString("pt-BR", { maximumFractionDigits: 2 }) + " km"
    : Math.round(r) + " m";

/** cerca a mostrar ao carregar: 0 = nova, undefined = a primeira, id = essa (se existir) */
export const fenceTarget = <T extends { id: number }>(fences: T[], choose?: number) =>
  choose === 0
    ? undefined
    : (fences.find((c) => c.id === choose) ?? (choose === undefined ? fences[0] : undefined));

/** situação de leitura de uma mensagem do app */
export const messageSeen = (m: {
  active: boolean;
  mode: string;
  readAt?: string | null;
  views?: number | null;
}) =>
  !m.active
    ? "desativada"
    : m.mode === "once" && m.readAt
      ? `vista em ${formatDateTimeBr(m.readAt)}`
      : m.views
        ? `vista ${m.views}x`
        : "ainda não vista";

/** "segunda-feira, 16/11" */
export const longDay = (d: string) =>
  new Date(d + "T00:00").toLocaleDateString("pt-BR", {
    weekday: "long",
    day: "2-digit",
    month: "2-digit",
  });

/** quantas aulas em cada data */
export const lessonsPerDay = (lessons: Array<{ date: string }>) => {
  const account: Record<string, number> = {};
  for (const a of lessons) account[a.date] = (account[a.date] ?? 0) + 1;
  return account;
};

/** grade do mês: ano, mês (0-11), casas vazias antes do dia 1 (semana começa na segunda) e dias no mês */
export const monthGrid = (month: Date) => {
  const year = month.getFullYear(),
    m = month.getMonth(),
    start = (month.getDay() + 6) % 7,
    nDays = new Date(year, m + 1, 0).getDate();
  return { year, m, start, nDays };
};

/** corpo do lançamento de aulas (ClassLaunchDTO): nos dias marcados ou nos dias da semana do período */
export function classesBody(
  replacing: boolean,
  chosen: number[],
  selected: Set<string>,
  period: { from: string; until: string },
  days: Set<number>,
) {
  const body: Record<string, unknown> = { replace: replacing, classHourIds: chosen };
  if (selected.size) body.dates = [...selected].sort();
  else Object.assign(body, { from: period.from, until: period.until, weekDays: [...days] });
  return body;
}
