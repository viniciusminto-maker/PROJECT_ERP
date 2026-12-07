/* campos do dia que podem ser trocados (atividade / horário / parâmetro) e rótulos de código */
import type { TimesheetOptions } from "../../model/timesheet.ts";

/** "código – descrição" */
export const codeLabel = (x: { code: number | string; description: string }) =>
  `${x.code} – ${x.description}`;

/* ---------- troca de atividade / horário / parâmetro ---------- */
export type DayField = "atividade" | "horario" | "parametro";
export const FIELD_NAME: Record<DayField, string> = {
  atividade: "atividade",
  horario: "horário",
  parametro: "parâmetro",
};
/** rota da troca: POST /api/timesheet/days/{field} */
export const dayFieldUrl = (field: DayField): string =>
  "/api/timesheet/days/" +
  ({ atividade: "activity", horario: "schedule", parametro: "parameter" } as const)[field];
export function fieldList(o: TimesheetOptions, field: DayField) {
  if (field === "atividade")
    return Object.entries(o.activities).map(([k, v]) => ({ value: k, code: k, name: v }));
  if (field === "horario")
    return o.schedules.map((h) => ({
      value: String(h.code),
      code: h.code,
      name: h.description,
    }));
  return o.parameters.map((p) => ({ value: String(p.id ?? 0), code: p.code, name: p.description }));
}
