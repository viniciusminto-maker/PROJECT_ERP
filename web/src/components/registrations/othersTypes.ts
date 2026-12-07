/* Tipos de Escalas, Eventos e Hora-aula (DTOs da API, campos em inglês) */

/** item de GET /api/registrations/rosters (RosterSummaryDTO) */
export interface RosterListItem {
  id: number;
  code: number;
  description: string;
  workDays?: number | null;
  restDays?: number | null;
  start?: string | null;
  activeEmployeeCount?: number;
}
/** dia de GET /api/registrations/rosters/{id} (RosterDayDTO) */
export interface RosterDayItem {
  order: number;
  scheduleId: number | null;
  type: "T" | "F" | "D";
  scheduleCode?: number | null;
  schedule?: string | null;
}

/** item de GET /api/registrations/eventRegistrations (EventItemDTO) */
export interface EventListItem {
  id: number;
  code: number;
  description: string;
  factor?: number | null;
  category?: string | null;
  sign?: string | null;
  summary?: string | null;
  summaryCode?: number | null;
  payroll?: boolean | null;
  generatesSummary?: boolean | null;
}
/** natureza do evento (EventNatureDTO), na ordem DN, NN, DE, DC, FA, DP */
export interface EventNature {
  code: string;
  name: string;
  sign: "+" | "-";
}
export type Categories = EventNature[];
/** evento de resumo/folha (SummaryDTO) */
export interface Summary {
  id: number;
  code: number;
  description: string;
  payroll?: boolean | null;
  generatesSummary?: boolean | null;
}

/** item de GET /api/registrations/classHours (ClassHourDTO) */
export interface ClassHour {
  id: number;
  code: number;
  description: string;
  start: string;
  end: string;
  minutes: number;
  teacherCount?: number | null;
  [k: string]: unknown;
}
