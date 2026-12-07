/* Cores, nomes e formatação dos painéis gerencial e absenteísmo (testados em dashboard.test.ts) */
import type { Consolidated, State, DashboardFilters } from "./data.ts";
export const COLOR: Record<string, string> = {
  normal: "#94a3b8",
  overtime: "#2563eb",
  night: "#7c3aed",
  credit: "#10b981",
  negative: "#ef4444",
  leave: "#f59e0b",
  vacation: "#06b6d4",
  other: "#cbd5e1",
};
export const NAME: Record<string, string> = {
  overtime: "Hora extra",
  night: "Adicional noturno",
  credit: "Crédito BH",
  negative: "Negativos",
};
export const NONE = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
export const PALETTE = [
  "#2563eb",
  "#7c3aed",
  "#0891b2",
  "#db2777",
  "#ea580c",
  "#65a30d",
  "#4f46e5",
  "#0d9488",
];
export const ABSENCE_COLOR: Record<string, string> = {
  Faltas: "#dc2626",
  Atrasos: "#f97316",
  "Atrasos na refeição": "#fb923c",
  "Saídas antecipadas": "#eab308",
  "Afastamentos/atestados": "#f59e0b",
  "Outros débitos": "#a3a3a3",
};
export const hN = (m: number) =>
  (m / 60).toLocaleString("pt-BR", { maximumFractionDigits: 0 }) + "h";
export const rs = (v?: number) =>
  (v || 0).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
/** nome do agrupamento como aparece na tela ("por empresa", "(sem cargo)", "painel_departamento.csv") */
export const GROUP_LABEL: Record<State["group"], string> = {
  company: "empresa",
  department: "departamento",
  jobTitle: "cargo",
  employee: "colaborador",
};
export const upper = (s: string) => s[0]?.toUpperCase() + s.slice(1);

export type DashboardType = "gerencial" | "absenteismo";
export type ShortcutKey = "company" | "month" | "previous" | "90";

export interface DashboardProps {
  C: Consolidated;
  state: State;
  label: (k: number) => string;
  click?: (k: number) => void;
}

/** clique numa barra: desce um nível (empresa → departamento → colaborador; cargo → colaborador) */
export function drillDownState(e: State, v: string): State {
  return e.group === "company"
    ? { ...e, company: v, group: "department" }
    : e.group === "department"
      ? { ...e, department: v, group: "employee" }
      : e.group === "jobTitle"
        ? { ...e, jobTitle: v, group: "employee" }
        : { ...e, employee: v };
}

/** nome do grupo (empresa, departamento, cargo ou colaborador) pela chave */
export function groupLabelOf(F: DashboardFilters | null, state: State, k: number): string {
  if (!F) return String(k);
  if (state.group === "employee") return F.employees.find((x) => x.id === k)?.name ?? `#${k}`;
  const l =
    state.group === "company"
      ? F.companies
      : state.group === "department"
        ? F.departments
        : F.jobTitles;
  return l.find((x) => x.id === k)?.description ?? `(sem ${GROUP_LABEL[state.group]})`;
}

/** filtros ativos, na ordem empresa, departamento, cargo e colaborador (a "trilha" acima dos gráficos) */
export function filterTrail(
  F: DashboardFilters,
  state: State,
): Array<[keyof State, string | undefined]> {
  const trail: Array<[keyof State, string | undefined]> = [];
  if (state.company)
    trail.push(["company", F.companies.find((x) => x.id === Number(state.company))?.description]);
  if (state.department)
    trail.push([
      "department",
      F.departments.find((x) => x.id === Number(state.department))?.description,
    ]);
  if (state.jobTitle)
    trail.push(["jobTitle", F.jobTitles.find((x) => x.id === Number(state.jobTitle))?.description]);
  if (state.employee)
    trail.push(["employee", F.employees.find((x) => x.id === Number(state.employee))?.name]);
  return trail;
}
