/* Regras puras da Manutenção geral (testadas em maintenance.test.ts) */
import { formatDateBr } from "../format.ts";
import { todayIso } from "./format.ts";

/**
 * opção de GET /api/routines/maintenance/options: type = reference | workday | category | minutes | boolean |
 * percent | amount | face | situation; list = nome da lista no GET /api/lookups (ou "rosters")
 */
export interface MaintenanceOption {
  code: number;
  name: string;
  type: string;
  list?: string | null;
}
export interface MaintenanceItem {
  id: number;
  code?: number | string | null;
  label: string;
}
export interface SupportData {
  options: MaintenanceOption[];
  situations: string[];
  lookups: Record<string, MaintenanceItem[]>;
  rosters: MaintenanceItem[];
  justifications: MaintenanceItem[];
}

/** itens de uma lista de apoio ("rosters" ou uma das listas de /api/lookups) */
export const list = (a: SupportData, name?: string | null) =>
  name === "rosters" ? a.rosters : (a.lookups[name ?? ""] ?? []);

/** dá para aplicar: campo escolhido, alguém marcado e o valor preenchido conforme o tipo */
export const canApply = (
  option: MaintenanceOption | undefined,
  checked: number,
  v: Record<string, string>,
) =>
  !!option &&
  checked > 0 &&
  (option.type === "situation"
    ? option.code === 26
      ? !!v.end
      : !!v.start && !!v.end
    : option.type === "workday"
      ? !!v.value && !!v.since
      : (v.value ?? "") !== "");

/** valores iniciais ao escolher o campo a alterar */
export const initialValues = (
  o: MaintenanceOption | undefined,
  situations: string[],
): Record<string, string> =>
  o?.type === "workday"
    ? { since: todayIso() }
    : o?.type === "category" || o?.type === "boolean" || o?.type === "face"
      ? { value: o.type === "category" ? "0" : "true" }
      : o?.type === "situation" && o.code !== 26
        ? { type: situations[0] ?? "" }
        : {};

/** texto da confirmação: campo → novo valor (a partir de quando) */
export function valueText(
  option: MaintenanceOption | undefined,
  v: Record<string, string>,
  supportData: SupportData,
) {
  if (!option) return "";
  if (option.type === "situation")
    return option.code === 26
      ? `Desligamento em ${formatDateBr(v.end)}`
      : `${v.type} de ${formatDateBr(v.start)} a ${formatDateBr(v.end)}`;
  let val = v.value ?? "";
  if (option.type === "reference" || option.type === "workday")
    val = list(supportData, option.list).find((x) => String(x.id) === v.value)?.label ?? val;
  if (option.type === "category")
    val = ["Mensalista", "Horista", "Estagiário", "Professor"][Number(v.value)] ?? val;
  if (option.type === "boolean" || option.type === "face") val = v.value === "true" ? "Sim" : "Não";
  return `${option.name} → ${val}${option.type === "percent" ? "%" : ""}${v.since ? ` a partir de ${formatDateBr(v.since)}` : ""}`;
}

/** corpo de POST /api/routines/maintenance/apply a partir dos campos da tela */
export function applyBody(option: number, personIds: number[], v: Record<string, string>) {
  const opt = (x: string | undefined) => (x ? x : undefined);
  return {
    option,
    personIds,
    value: opt(v.value),
    since: opt(v.since),
    type: opt(v.type),
    start: opt(v.start),
    end: opt(v.end),
    justificationId: v.justification ? Number(v.justification) : undefined,
    notes: opt(v.notes),
  };
}
