/* Regras puras do painel e dos movimentos do EPI (testadas em dashboard.test.ts) */
import { isoDateKey } from "../format.ts";
import { MS_PER_DAY } from "../constants.ts";

/** data AAAA-MM-DD de `n` dias atrás */
export const daysAgoIso = (n: number) =>
  new Date(Date.now() - n * MS_PER_DAY).toISOString().slice(0, 10);

/** trocas vencidas ou que vencem até `limit`, da mais antiga para a mais nova */
export const upcomingSwaps = <T extends { nextReplacement?: string | null }>(
  possession: T[],
  limit: string,
) =>
  possession
    .filter((x) => x.nextReplacement && isoDateKey(x.nextReplacement) <= isoDateKey(limit))
    .sort((a, b) => isoDateKey(a.nextReplacement).localeCompare(isoDateKey(b.nextReplacement)));

/** a classe só quando o total não é zero */
export const ifTrue = (nn: number, cls: string) => (nn ? cls : "");

/** filtros da tela de movimentos -> parâmetros do relatório de movimentos (`type` vira `movementType`) */
export const movementReportParams = (f: {
  q: string;
  from: string;
  to: string;
  type: string;
  status: string;
}): Record<string, string> => ({
  q: f.q,
  from: f.from,
  to: f.to,
  movementType: f.type,
  status: f.status,
});
