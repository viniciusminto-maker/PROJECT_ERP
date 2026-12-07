/* Tratamento de ponto: chamadas de /api/timesheet/* (e a justificativa de batida criada pela tela) */
import { api, blobUrl, qs } from "./api";
import type {
  Employee,
  Grid,
  JustificationCreatedDTO,
  OnCallDTO,
  SuggestionsDTO,
  TimesheetOptions,
  TimesheetResultDTO,
} from "../model/timesheet";

/** filtros de GET /api/timesheet/grid (período vazio = período aberto do colaborador) */
export interface GridQuery {
  employeeId: number;
  showDisregarded: boolean;
  start?: string;
  end?: string;
}

/** corpo de POST /api/timesheet/allowance (abono de um ou mais dias) */
export interface AllowanceBody {
  employeeId: number;
  dates: string[];
  sourceEventId: number;
  targetEventId: number;
  justificationId: number | null;
  wholeDay: boolean;
  hours: string | null;
}

export const timesheetService = {
  /** opções do tratamento (eventos, justificativas...); `T` = o recorte que a tela usa */
  options: <T = TimesheetOptions>() => api<T>("/api/timesheet/options"),
  employees: () => api<Employee[]>("/api/timesheet/employees"),
  grid: (q: GridQuery) => api<Grid>("/api/timesheet/grid" + qs({ ...q })),
  /** foto pequena do colaborador (URL blob local) */
  employeePhoto: (employeeId: number) => blobUrl(`/api/persons/${employeeId}/image?w=96`),
  /** ação da tela (POST com o corpo da ação; sem corpo = {}) */
  action: (path: string, body?: unknown) => api<TimesheetResultDTO>(path, { body: body ?? {} }),
  suggestions: (employeeId: number, start?: string, end?: string) =>
    api<SuggestionsDTO>("/api/timesheet/suggestions" + qs({ employeeId, start, end })),
  approveSuggestions: (body: unknown) => api("/api/timesheet/suggestions/approve", { body }),
  allowance: (body: AllowanceBody) => api("/api/timesheet/allowance", { body }),
  dayActivity: (body: { employeeId: number; dates: string[]; value: number }) =>
    api("/api/timesheet/days/activity", { body }),
  posting: (body: { employeeId: number; dates: string[]; eventId: number; hours: string }) =>
    api("/api/timesheet/posting", { body }),
  includePunches: (body: {
    employeeId: number;
    date: string;
    hours: Array<{ time: string; dayOffset: number }>;
  }) => api("/api/timesheet/punches", { body }),
  /** ação numa batida (desconsiderar, voltar...) */
  punchAction: (punchId: number | string, action: string) =>
    api(`/api/timesheet/punches/${punchId}/${action}`, { body: {} }),
  calculate: (employeeId: number, start: string, end: string) =>
    api("/api/timesheet/calculate", { body: { employeeId, start, end } }),
  collectivePending: <T>(body: unknown) => api<T>("/api/timesheet/collective/pending", { body }),
  onCall: (employeeId: number, start: string, end: string) =>
    api<OnCallDTO[]>("/api/timesheet/onCall" + qs({ employeeId, start, end })),
  /** cria uma justificativa de batida (POST /api/justifications/punch) */
  createPunchJustification: (description: string) =>
    api<JustificationCreatedDTO>("/api/justifications/punch", { body: { description } }),
};
