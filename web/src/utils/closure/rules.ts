/* Regras puras do fechamento de período (testadas em rules.test.ts) */
import { MS_PER_DAY } from "../constants.ts";
import type { Skip } from "../../model/closure.ts";

/** diferença em dias entre duas datas AAAA-MM-DD (b - a) */
export const dayDiff = (a: string, b: string): number =>
  Math.round((new Date(b + "T12:00").getTime() - new Date(a + "T12:00").getTime()) / MS_PER_DAY);

export type Hint = { type: "error" | "skip" | "redo" | "ok"; text: string } | null;

/** aviso ao vivo das datas escolhidas em relação ao período aberto (começa em `startOpen`) */
export function periodHint(
  startOpen: string,
  start: string,
  end: string,
  br: (d: string) => string,
): Hint {
  if (!start || !end) return null;
  if (start > end) return { type: "error", text: "A data inicial não pode ser maior que a final." };
  if (start > startOpen)
    return {
      type: "skip",
      text: `Pula ${dayDiff(startOpen, start)} dia(s) sem cálculo: ${br(startOpen)} até o dia anterior a ${br(start)}.`,
    };
  if (start < startOpen)
    return {
      type: "redo",
      text: `Inclui ${dayDiff(start, startOpen)} dia(s) já fechados antes (${br(start)} em diante): serão recalculados e fechados de novo.`,
    };
  return { type: "ok", text: `${dayDiff(start, end) + 1} dia(s). Sem dias pulados.` };
}

/** marcações de quitação -> `settle` que a API espera (null = não quita: o saldo segue como verba de banco) */
export function settleMode(
  positive: boolean,
  negative: boolean,
): "both" | "positive" | "negative" | null {
  return positive && negative ? "both" : positive ? "positive" : negative ? "negative" : null;
}

/** porcentagem da barra de progresso */
export const progress = (done?: number, total?: number): number =>
  total ? Math.min(100, Math.round(((done ?? 0) / total) * 100)) : 0;

/** `details` do 409 SKIP_NOT_CONFIRMED; null quando o erro não é esse */
export function skipDetails(
  status: number,
  code: string,
  details: Record<string, unknown>,
): Skip | null {
  if (status !== 409 || code !== "SKIP_NOT_CONFIRMED") return null;
  const d = details as Partial<Skip>;
  if (typeof d.from !== "string" || typeof d.to !== "string") return null;
  return { from: d.from, to: d.to, days: Number(d.days ?? 0) };
}
