/* Rotinas: chamadas de /api/routines/* (e os apoios que as telas de rotinas leem) */
import { api, qs } from "./api";
import type {
  AllowanceScheduleList,
  DailyResponse,
  JobRef,
  ScheduleScope,
} from "../model/routines";

type Message = { message?: string };
type ScheduleSaved = { message?: string; previous?: ScheduleScope | null };

export const routinesService = {
  /* ---------- processamento em segundo plano ---------- */
  job: <T>(id: string | number) => api<T>("/api/routines/job/" + id),

  /* ---------- pessoas e recálculo ---------- */
  /** pessoas das rotinas; sem empresa = todas */
  persons: <T>(companyId?: number | string) =>
    api<T>("/api/routines/persons" + qs({ companyId: companyId || undefined })),
  recalculate: (body: unknown) => api<{ job: JobRef }>("/api/routines/recalculate", { body }),

  /* ---------- dia a dia ---------- */
  daily: (companyId: number | string, day: string) =>
    api<DailyResponse>("/api/routines/daily" + qs({ companyId, day })),

  /* ---------- programação de abonos ---------- */
  allowanceSchedules: () =>
    api<{ items: AllowanceScheduleList[]; nextCode?: number }>("/api/routines/allowanceSchedules"),
  allowanceSchedule: <T>(id: number | string) => api<T>("/api/routines/allowanceSchedules/" + id),
  saveAllowanceSchedule: (body: unknown) =>
    api<ScheduleSaved>("/api/routines/allowanceSchedules", { body }),
  deleteAllowanceSchedule: (id: number | string | null) =>
    api<ScheduleSaved>("/api/routines/allowanceSchedules/" + id, { method: "DELETE" }),

  /* ---------- limpeza, AFD e folha ---------- */
  cleanup: <T>(body: unknown) => api<T>("/api/routines/cleanup", { body }),
  importAfd: <T>(body: unknown) => api<T>("/api/routines/afd/import", { body }),
  payrollPreview: <T>(body: unknown) => api<T>("/api/routines/payroll", { body }),

  /* ---------- manutenção geral ---------- */
  maintenanceOptions: <T>() => api<T>("/api/routines/maintenance/options"),
  maintenanceHistory: <T>() => api<T>("/api/routines/maintenance/history"),
  maintenanceHistoryPersons: <T>(sequence: number | string) =>
    api<T>("/api/routines/maintenance/history/" + sequence),
  undoMaintenance: (sequence: number | string) =>
    api<Message>("/api/routines/maintenance/undo/" + sequence, { method: "POST" }),
  /** `query` = query string já montada (sem o "?") */
  maintenancePersons: <T>(query: string) => api<T>("/api/routines/maintenance/persons?" + query),
  applyMaintenance: <T>(body: unknown) => api<T>("/api/routines/maintenance/apply", { body }),
  maintenanceBatches: <T>() => api<T>("/api/routines/maintenance/batches"),
  saveMaintenanceBatch: (body: { name: string | null; personIds: number[] }) =>
    api<{ id: number; message?: string }>("/api/routines/maintenance/batches", { body }),
  deleteMaintenanceBatch: (id: number | string) =>
    api<Message>("/api/routines/maintenance/batches/" + id, { method: "DELETE" }),
};
