/* Regras puras das partes do cadastro de pessoa: jornada, situações e tolerância (testadas em sections.test.ts) */
import { formatDateBr } from "../format.ts";
import { todayIso } from "./rules.ts";

/** campos do formulário de vigência (nomes da API, como texto): os da vigência em edição, ou os de uma nova (horário a partir de hoje) */
export const validityValues = (
  h: { type: string; referenceId: number; start: string; end?: string | null } | null,
  j: { scheduleId: number | null; rosterId: number | null } | null | undefined,
) =>
  h
    ? {
        type: h.type,
        scheduleId: h.type === "H" ? String(h.referenceId) : String(j?.scheduleId ?? ""),
        rosterId: h.type === "E" ? String(h.referenceId) : String(j?.rosterId ?? ""),
        start: h.start,
        end: h.end ?? "",
      }
    : {
        type: "H",
        scheduleId: String(j?.scheduleId ?? ""),
        rosterId: String(j?.rosterId ?? ""),
        start: todayIso(),
        end: "",
      };

/**
 * corpo de POST/PUT da vigência (WorkdaySaveDTO): só o id do tipo escolhido (horário OU escala), como a API antiga
 * só lia esse; o outro id do cadastro (até 0 gravado pelo Saturno) não vai e não barra a gravação
 */
export const validityBody = (v: {
  type: string;
  scheduleId: string;
  rosterId: string;
  start: string;
  end: string;
}) => ({
  type: v.type,
  scheduleId: v.type === "H" && v.scheduleId ? Number(v.scheduleId) : null,
  rosterId: v.type === "E" && v.rosterId ? Number(v.rosterId) : null,
  start: v.start,
  end: v.end,
});

/** classe da linha de uma situação (desligamento, férias ou afastamento; em edição) */
export const situationRowClass = (type: string, editing: boolean) =>
  "salvo " +
  (type === "Desligado" ? "sit-desl" : type === "Férias" ? "sit-ferias" : "sit-afast") +
  (editing ? " editando" : "");

/** pergunta antes de excluir uma situação */
export const situationRemoveText = (s: {
  type: string;
  start?: string | null;
  end?: string | null;
}) =>
  `Excluir ${s.type}${s.start ? " de " + formatDateBr(s.start) : ""} a ${formatDateBr(s.end)}?${s.type === "Desligado" ? "\nO colaborador volta a ficar ativo." : ""}`;

/** tolerância de GET /api/registrations/tolerances/{type} (ToleranceDTO) */
export type ToleranceApi = {
  id: number;
  code: number;
  description: string;
  entryMinutes: number | null;
  entryDeduct: boolean;
  breakMinutes: number | null;
  breakDeduct: boolean;
  exitMinutes: number | null;
  exitDeduct: boolean;
  dailyMinutes: number | null;
  dailyDeduct: boolean;
};
/** grade em edição: campos da API; minutos e código podem estar como texto digitado */
export type ToleranceForm = {
  id?: number | null;
  code: number | string;
  description: string;
  [k: string]: unknown;
};
export const TOLERANCE_MOMENTS = ["entry", "break", "exit", "daily"] as const;

/** nova tolerância: próximo código e 10 min na diária */
export const newTolerance = (items: Array<{ code: number | string }>): ToleranceForm => ({
  code: Math.max(0, ...items.map((x) => Number(x.code) || 0)) + 1,
  description: "",
  entryMinutes: "",
  breakMinutes: "",
  exitMinutes: "",
  dailyMinutes: 10,
});

const intOrNull = (v: unknown): number | null => {
  const t = String(v ?? "").trim();
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
};

/** corpo do POST /api/registrations/tolerances/{type} (ToleranceSaveDTO): minutos vazios = null */
export const toleranceBody = (t: ToleranceForm, id: number | null) => {
  const body: Record<string, unknown> = {
    id,
    code: intOrNull(t.code),
    description: t.description,
  };
  for (const m of TOLERANCE_MOMENTS) {
    body[m + "Minutes"] = intOrNull(t[m + "Minutes"]);
    body[m + "Deduct"] = !!t[m + "Deduct"];
  }
  return body;
};
