import type { ReactNode } from "react";
import type { Day, Punch } from "../../model/timesheet";
import type { ApprovalItem } from "../../utils/timesheet/grid";
import type { DayField } from "../../utils/timesheet/dayFields";

export type Execute = (url: string, body?: unknown) => Promise<boolean>;

/* ---------- pergunta simples ---------- */
export interface Question {
  title: string;
  text: ReactNode;
  ok: string;
  danger?: boolean;
  action: () => void;
}

/* ---------- incluir batidas em um ou vários dias (Enter confirma todos) ---------- */
export interface InclusionRequest {
  days: Day[];
  focus: string;
  /** horas já digitadas na grade, por dia */
  pre?: Record<string, string>;
  /** horas digitadas num dia com vários marcados: valem para todos */
  all?: string;
}

export interface GridRequest {
  pk: number;
  /** período pedido ("" = período aberto) */
  start: string;
  end: string;
  /** mostra as batidas desconsideradas */
  showDisregarded: boolean;
  /** muda a cada recarga pedida */
  n: number;
}
export type Dialog =
  | { t: "include"; request: InclusionRequest }
  | { t: "fix"; punch: Punch; day: string }
  | { t: "change"; field: DayField }
  | { t: "allowance" | "posting" | "restore" | "onCall" | "search" }
  | {
      t: "approve";
      text: string;
      items: ApprovalItem[];
    };

export type DaysAction = "allowance" | "posting" | "restore" | DayField;

export type Editing = { field: "add" | DayField; day: string } | null;
export interface PunchMenuState {
  punch: Punch;
  day: string;
  x: number;
  y: number;
}
export type OnPunchAction = (
  a: "desconsiderar" | "restaurar" | "excluir" | "corrigir" | "incluir",
  m: Punch,
  day: string,
) => void;
