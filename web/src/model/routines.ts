/* Contrato da API das rotinas (Ponto diário, Programação de abonos, jobs) — ver docs/contrato/routines.md */

/** O = relógio, I = incluída, D = desconsiderada, F = falta de marcação */
export interface DailyPunch {
  id: number;
  time: string;
  type: "O" | "I" | "D" | "F" | string;
  dayOffset: number;
  clock?: string | null;
  justification?: string | null;
}

/** evento do dia: source = calculation | allowance | posting */
export interface DailyDayEvent {
  id: number;
  code: number;
  description: string;
  minutes: number;
  total: string;
  source?: string | null;
}

/** status do dia da grade (GridDTO.Day) */
export type DailyStatus =
  | "ok"
  | "alert"
  | "absence"
  | "day_off"
  | "holiday"
  | "vacation"
  | "leave"
  | "dismissed"
  | "not_calculated";

/** o dia da grade (GridDTO.Day, ver timesheet.md) — só os campos que o Ponto diário usa */
export interface DailyDay {
  date: string;
  /** "Segunda-Feira"... */
  weekday: string;
  status: DailyStatus | string;
  workday: string;
  activity: number | string | null;
  activityName: string | null;
  punches: DailyPunch[];
  dayEvents: DailyDayEvent[];
  allowance: { total: string; reason?: string | null } | null;
}

/** GET /api/routines/daily -> { day, future, items } */
export interface DailyItem {
  id: number;
  name: string;
  badge: string | number;
  department?: string | null;
  alreadyClosed?: boolean | null;
  error?: string | null;
  day: DailyDay | null;
}
export interface DailyResponse {
  day: string;
  future: boolean;
  items: DailyItem[];
}

/** GET /api/routines/allowanceSchedules -> { items, nextCode } */
export interface AllowanceScheduleList {
  id: number;
  code: number;
  description: string;
  justification?: string | null;
  origin?: string | null;
  destination?: string | null;
  type: string;
  value: number;
  dateCount: number;
  firstDate?: string | null;
  lastDate?: string | null;
  employeeCount: number;
}

/** processamento em segundo plano iniciado por uma rotina (status: running | ok | error) */
export type JobRef = { id: string | number; status: string; message?: string };

/** pessoas e datas de uma programação (antes de salvar / agora) — `previous` da resposta de salvar */
export interface ScheduleScope {
  employeeIds?: number[];
  dates?: string[];
}

/** item de GET /api/timesheet/options (eventos, justificativas, parâmetros) */
export interface RoutineOptionItem {
  id: number;
  code: number | string;
  description: string;
}
/** GET /api/timesheet/options — o que as rotinas usam */
export interface RoutineTimesheetOptions {
  schedules: Array<{ id?: number | null; code: number | string; description: string }>;
  parameters: RoutineOptionItem[];
  events: RoutineOptionItem[];
  justifications: RoutineOptionItem[];
  punchReasons: RoutineOptionItem[];
  activities: Record<string, string>;
  engine: { calculation: boolean; allowance: boolean; posting: boolean };
}
