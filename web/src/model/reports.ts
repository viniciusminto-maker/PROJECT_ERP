/* Relatórios: contrato da API (docs/contrato/reports.md; dtos/reports/*), usado direto pelas telas */
import type { GridDayDTO, PeriodDTO } from "./timesheet.ts";

/** GET /api/reports/filters */
export interface ReportFiltersDTO {
  companies: Array<{
    id: number;
    code: number | null;
    description: string;
    start: string | null;
    end: string | null;
  }>;
  departments: Array<{ id: number; code: string | null; description: string }>;
  jobTitles: Array<{ id: number; code: number | null; description: string }>;
  employees: Array<{
    id: number;
    name: string;
    badge: number | null;
    companyId: number | null;
    departmentId: number | null;
    jobTitleId: number | null;
    dismissed: boolean;
  }>;
}
/** GET /api/registrations/events */
export interface EventDTO {
  id: number;
  code: number | null;
  description: string;
  factor: number | null;
}
export interface TimeCardDTO {
  header: {
    company: string | null;
    cnpj: string | null;
    documentType: string | null;
    cei: string | null;
    address: string | null;
    schedule: string | null;
    category: string | null;
    name: string | null;
    badge: number | null;
    payrollCode: string | null;
    admissionDate: string | null;
    department: string | null;
    jobTitle: string | null;
    pis: string | null;
    cpf: string | null;
    ctps: string | null;
  };
  columns: string[];
  totals: Array<string | null>;
  otherTotals: Array<{ description: string; total: string }>;
  days: GridDayDTO[];
  summary: Array<{ code: string | null; description: string; type: string | null; value: number }>;
  justifications: Array<{ date: string; code: string | null; description: string }>;
  hourBank: { previous: number; credit: number; debit: number; balance: number } | null;
}
export interface TimeCardReportDTO {
  period: PeriodDTO;
  timeCards: TimeCardDTO[];
}
export interface ClosureReportDTO {
  company: string | null;
  cnpj: string | null;
  period: PeriodDTO;
  department: string | null;
  badge: string | null;
  payrollCode: string | null;
  name: string;
  jobTitle: string | null;
  status: string | null;
  events: Array<{
    code: number | null;
    description: string;
    value: number;
    valueType: string | null;
    display: string;
    payroll: boolean | null;
    summary: boolean | null;
  }>;
}
export interface OccurrencesReportDTO {
  period: PeriodDTO;
  occurrences: Array<{
    date: string;
    weekday: string;
    company: string | null;
    department: string | null;
    jobTitle: string | null;
    employeeId: number | null;
    badge: string | null;
    name: string;
    type: string;
    hours: string | null;
  }>;
}
export interface TotalsReportDTO {
  period: PeriodDTO;
  rows: Array<{
    employeeId: number | null;
    company: string | null;
    department: string | null;
    badge: string | null;
    name: string;
    values: Record<string, number>;
  }>;
  events: Array<{ id: number; code: number | null; description: string; monetary: boolean }>;
}
export interface HourBankReportDTO {
  period: PeriodDTO;
  rows: Array<{
    company: string | null;
    badge: string | null;
    name: string;
    department: string | null;
    jobTitle: string | null;
    previousBalance: string;
    credit: string;
    debit: string;
    currentBalance: string;
    employeeId: number | null;
  }>;
}
