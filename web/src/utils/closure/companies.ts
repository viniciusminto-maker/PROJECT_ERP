/* Regras puras da lista de empresas do fechamento (testadas em companies.test.ts) */

interface Named {
  code?: number | null;
  name: string;
}
interface WithJob {
  id: number;
  job?: { id: string | number; status: string } | null;
}

/** "código – nome" quando a empresa tem código; senão só o nome */
export const companyName = (e: Named): string =>
  e.code !== undefined && e.code !== null ? `${e.code} – ${e.name}` : e.name;

/** ids (texto) dos processamentos que ainda estão rodando */
export const runningJobIds = (items: WithJob[]): string[] =>
  items.filter((e) => e.job?.status === "running").map((e) => String(e.job?.id));

/** mantém na seleção só as empresas que existem e não estão processando */
export const keepSelectable = (selected: Set<number>, items: WithJob[]): Set<number> =>
  new Set(
    [...selected].filter((id) => items.some((e) => e.id === id && e.job?.status !== "running")),
  );

/** soma das pessoas das empresas */
export const totalPeople = (items: Array<{ activeEmployees: number }>): number =>
  items.reduce((s, e) => s + e.activeEmployees, 0);

/** soma dos totais positivos/negativos de vários bancos de horas */
export const sumHourBankTotals = (
  banks: Array<{ totals: { positive: number; negative: number } }>,
): { positive: number; negative: number } => ({
  positive: banks.reduce((s, d) => s + d.totals.positive, 0),
  negative: banks.reduce((s, d) => s + d.totals.negative, 0),
});

/** quantos períodos fechados (não reabertos) começam depois de `start` */
export const closedAfter = (
  items: Array<{ start: string; open?: boolean }>,
  start: string,
): number => items.filter((y) => y.start > start && !y.open).length;

/** AAAA-MM -> MM/AAAA */
export const monthBr = (month: string): string => month.split("-").reverse().join("/");
