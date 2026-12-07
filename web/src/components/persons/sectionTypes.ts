/* Tipos comuns das partes do cadastro de pessoa */
/** item de GET /api/lookups (LookupItemDTO) */
export interface ItemLookup {
  id: number;
  code: string;
  label: string;
}
/** GET /api/lookups (LookupsDTO): companies, departments, costCenters, jobTitles, schedules, parameters, calendars,
 *  lateTolerances, overtimeTolerances, locations */
export type Lookups = Partial<Record<string, ItemLookup[]>>;
/** item de GET /api/registrations/rosters (RosterSummaryDTO) */
export interface Roster {
  id: number;
  code: number;
  description: string;
  start?: string;
  workDays?: number;
  restDays?: number;
  activeEmployeeCount?: number;
}

/** linha da prévia / do histórico gravado (WorkdayPreviewDTO) */
export interface WorkdayPreviewItem {
  type: string;
  description: string;
  start: string;
  end?: string | null;
  isNew?: boolean;
}
/** 409 CONFIRMATION_REQUIRED: a mensagem do erro e os `details` (WorkdayConfirmationDTO) com a prévia de como o
 *  histórico da jornada vai ficar */
export interface Preview {
  message?: string;
  alerts?: string[];
  preview?: WorkdayPreviewItem[];
}
