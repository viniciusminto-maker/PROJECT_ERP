/* Contrato do fechamento de período (docs/contrato/closure.md; dtos/closure/*). As telas usam estes tipos direto. */

export interface Period {
  start: string;
  end: string;
}
export interface CompanyRef extends Period {
  id: number;
  code: number | null;
  name: string;
}
export interface Job {
  id: string;
  type: "close" | "auto" | string;
  companyId: number | null;
  total: number;
  done: number;
  errors: Array<{ employeeId: number | null; name: string; error: string }> | null;
  status: "running" | "ok" | "error" | string;
  message: string | null;
  startedAt: number;
}
export interface Company extends CompanyRef {
  activeEmployees: number;
  expired: boolean;
  next: Period;
  previous: Period;
  natural: Period;
  reopened: boolean;
  job: Job | null;
}
export interface ClosureCompanies {
  engineAvailable: boolean;
  today: string | null;
  items: Company[];
}
export interface HourBank {
  period: Period;
  items: Array<{
    employeeId: number;
    name: string;
    department: string | null;
    balance: string;
    minutes: number;
  }>;
  events: Array<{ id: number; code: number; description: string }>;
  suggestion: { payment: number | null; discount: number | null } | null;
  withoutParameter: string[] | null;
  totals: { positive: number; negative: number };
}
export interface HistoryItem extends Period {
  employees: number;
  /** data/hora local aaaa-mm-ddThh:mm:ss */
  savedAt: string | null;
  closedAt: string | null;
  settled: boolean;
  source: "system" | "legacy" | string;
  bankEmployees: number;
  open: boolean;
}
export interface ClosureHistory {
  company: CompanyRef;
  natural: Period;
  reopened: boolean;
  items: HistoryItem[];
}
/** resposta de period, reopen, revert e open */
export interface PeriodResult {
  period: Period | null;
  message: string | null;
}
export interface AutoClosureResult {
  executed: boolean;
  expired: CompanyRef[];
}
export interface UndoSettlementResult {
  simulated: boolean;
  month: string | null;
  postings: number | null;
  employees: number | null;
  removed: number | null;
  message: string | null;
}
/** `details` do 409 SKIP_NOT_CONFIRMED (dias do período aberto que ficariam pulados) */
export interface Skip {
  from: string;
  to: string;
  days: number;
}
/** bloco `publish` do fechamento: espelho de ponto e anexos para os colaboradores assinarem */
export interface Publish {
  timeCard: boolean;
  attachments: Array<{ name: string; base64: string }>;
}
