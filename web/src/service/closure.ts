/* Rotas do fechamento de período (/api/closure/*) */
import { api, qs } from "./api";
import type {
  AutoClosureResult,
  ClosureCompanies,
  ClosureHistory,
  HourBank,
  Job,
  PeriodResult,
  UndoSettlementResult,
} from "../model/closure";

export const closureService = {
  companies: () => api<ClosureCompanies>("/api/closure/companies"),
  job: (id: string) => api<Job>("/api/closure/job/" + id),
  hourBank: (companyId: number) => api<HourBank>("/api/closure/hourBank" + qs({ companyId })),
  history: (companyId: number) => api<ClosureHistory>("/api/closure/history" + qs({ companyId })),
  /** fecha uma empresa; o corpo vem montado pela janela (inclui confirmSkip quando o usuário confirma o pulo) */
  close: (body: Record<string, unknown>) => api<Job>("/api/closure/close", { body }),
  changePeriod: (body: Record<string, unknown>) =>
    api<PeriodResult>("/api/closure/period", { body }),
  openPrevious: (companyId: number) =>
    api<PeriodResult>("/api/closure/open", { body: { companyId } }),
  revert: (companyId: number) => api<PeriodResult>("/api/closure/revert", { body: { companyId } }),
  reopen: (companyId: number, start: string, end: string) =>
    api<PeriodResult>("/api/closure/reopen", { body: { companyId, start, end } }),
  auto: () => api<AutoClosureResult>("/api/closure/auto", { body: {} }),
  undoSettlement: (companyId: number, end: string, simulate: boolean) =>
    api<UndoSettlementResult>("/api/closure/undoSettlement", {
      body: { companyId, end, simulate },
    }),
};
