/* Tratamento de ponto: contrato da API (docs/contrato/timesheet.md; dtos/timesheet/*), usado direto pelas telas.
   Os poucos campos que só existem na tela (sugestões S/SD, motivo da sugestão) estão marcados. */

/** colaborador da lista (GET /api/timesheet/employees) */
export type Employee = TimesheetEmployeeDTO;

/** O = relógio, I = incluída, D = desconsiderada, F = falta de marcação; S/SD = sugestão (só na tela) */
export type PunchType = GridPunchDTO["type"] | "S" | "SD";

/** batida da grade; as sugestões (S/SD) montadas na tela não têm relógio, local nem justificativa */
export interface Punch extends Omit<GridPunchDTO, "type" | "clock" | "location" | "justification"> {
  type: PunchType;
  clock?: string | null;
  location?: GridPunchDTO["location"];
  justification?: string | null;
  /** motivo da sugestão (só na tela) */
  reason?: string | null;
}

export type DayEvent = GridDayDTO["dayEvents"][number];

export type Status = DayStatusDTO;

export interface Day extends Omit<GridDayDTO, "punches"> {
  punches: Punch[];
}

export interface Grid extends Omit<GridDTO, "days"> {
  days: Day[];
}

export type CodeItem = OptionDTO;

export type TimesheetOptions = TimesheetOptionsDTO;

export type Suggestion = SuggestionDTO;

/* ---------- contrato da API ---------- */

export interface PeriodDTO {
  start: string;
  end: string;
}

export interface TimesheetEmployeeDTO {
  id: number;
  name: string;
  badge: number | null;
  company: string | null;
  dismissed: boolean;
}

export type DayStatusDTO =
  | "not_calculated"
  | "day_off"
  | "holiday"
  | "vacation"
  | "leave"
  | "dismissed"
  | "absence"
  | "alert"
  | "ok";

export type EventSourceDTO = "calculation" | "allowance" | "posting";

export interface GridPunchDTO {
  id: number;
  time: string;
  /** códigos gravados: O relógio, I incluída, F falta de marcação, D desconsiderada */
  type: "O" | "I" | "F" | "D";
  dayOffset: number;
  clock: string | null;
  location: { lat: number | null; lng: number | null; accuracy: number | null } | null;
  justification: string | null;
}

export interface GridDayDTO {
  date: string;
  weekday: string;
  weekdayIndex: number;
  status: DayStatusDTO;
  workday: string;
  schedule: number | null;
  activity: number | null;
  activityName: string | null;
  parameter: number | null;
  parameterId: number | null;
  punches: GridPunchDTO[];
  columnTotals: Array<string | null>;
  others: Array<{ code: number | null; description: string; total: string }>;
  dayEvents: Array<{
    id: number;
    code: number;
    description: string;
    minutes: number;
    total: string;
    source: EventSourceDTO | null;
  }>;
  allowance: { total: string; reason: string | null } | null;
}

export interface GridDTO {
  period: PeriodDTO;
  engineAvailable: boolean;
  alreadyClosed: boolean;
  employee: {
    id: number;
    name: string;
    badge: number | null;
    payrollCode: string | null;
    company: string | null;
    companyId: number | null;
    dismissed: boolean;
    companyPeriod: { start: string | null; end: string | null } | null;
    admissionDate: string | null;
  };
  columns: string[];
  totals: Array<string | null>;
  otherTotals: Array<{ description: string; total: string }>;
  activities: Record<string, string>;
  days: GridDayDTO[];
}

export interface OptionDTO {
  id: number | null;
  code: number;
  description: string;
}

export interface TimesheetOptionsDTO {
  schedules: OptionDTO[];
  parameters: OptionDTO[];
  events: OptionDTO[];
  justifications: OptionDTO[];
  punchReasons: OptionDTO[];
  activities: Record<string, string>;
  engine: { calculation: boolean; allowance: boolean; posting: boolean };
}

export interface SuggestionDTO {
  date: string;
  weekday: string;
  workday: string;
  existing: string[];
  include: Array<{ time: string; dayOffset: number; reason: string | null }>;
  disregard: Array<{ id: number; time: string; reason: string | null }>;
  result: { ok: boolean; text: string } | null;
}

export interface SuggestionsDTO {
  period: PeriodDTO;
  suggestions: SuggestionDTO[];
  habit: { mealExit: number | null; days: number } | null;
  simulated: boolean;
}

export interface OnCallDTO {
  id: number;
  /** "aaaa-mm-ddTHH:MM" */
  start: string;
  end: string;
}

/** resposta das rotas POST de alteração */
export interface TimesheetResultDTO {
  message: string | null;
  recalculated: boolean | null;
  warning: string | null;
}

/** hora a incluir (corpo de punches, punches/batch e suggestions/approve) */
export interface PunchHourDTO {
  time: string;
  dayOffset: number;
}

/** justificativa de batida criada (POST /api/justifications/punch) */
export interface JustificationCreatedDTO {
  id: number;
  code: number;
  description: string;
  alreadyExisted: boolean;
  message?: string | null;
}
