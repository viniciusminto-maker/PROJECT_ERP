/*
 * Timesheet and HR request types of the app (codes as app enums, dates as YYYY-MM-DD). The API mapper
 * (api/timesheet/mapper.ts) converts the server answers into these; utils/ and the screens use them directly.
 */

export const DayStatus = {
  Absence: 'absence',
  Alert: 'alert',
  DayOff: 'dayOff',
  Holiday: 'holiday',
  Vacation: 'vacation',
  Leave: 'leave',
  Terminated: 'terminated',
  NotCalculated: 'notCalculated',
} as const;
export type DayStatus = (typeof DayStatus)[keyof typeof DayStatus];

/** origin of a punch in the timesheet */
export const TimesheetPunchType = {
  /** from a time clock */
  Clock: 'clock',
  /** included by HR */
  Included: 'included',
  /** missing punch */
  Missing: 'missing',
  /** disregarded by HR */
  Disregarded: 'disregarded',
} as const;
export type TimesheetPunchType = (typeof TimesheetPunchType)[keyof typeof TimesheetPunchType];

export const DayEventOrigin = { Excuse: 'excuse', Entry: 'entry' } as const;
export type DayEventOrigin = (typeof DayEventOrigin)[keyof typeof DayEventOrigin];

export const PeriodSource = { History: 'history' } as const;
export type PeriodSource = (typeof PeriodSource)[keyof typeof PeriodSource];

export const RequestType = {
  /** include a forgotten punch */
  Punch: 'punch',
  /** excuse the day */
  Excuse: 'excuse',
  MedicalCertificate: 'medicalCertificate',
} as const;
export type RequestType = (typeof RequestType)[keyof typeof RequestType];

export const RequestStatus = {
  Pending: 'pending',
  /** approved, being applied to the timesheet */
  Applying: 'applying',
  Approved: 'approved',
  Refused: 'refused',
  Cancelled: 'cancelled',
} as const;
export type RequestStatus = (typeof RequestStatus)[keyof typeof RequestStatus];

/** text the request list shows for each status (the code the server wrote before the contract in English) */
const REQUEST_STATUS_TEXT: Record<RequestStatus, string> = {
  pending: 'PENDENTE',
  applying: 'APLICANDO',
  approved: 'APROVADA',
  refused: 'RECUSADA',
  cancelled: 'CANCELADA',
};

/** server text of a request status (unknown codes are shown as they came) */
export const requestStatusText = (status: string): string =>
  (REQUEST_STATUS_TEXT as Record<string, string>)[status] ?? status;

export interface Period {
  /** YYYY-MM-DD */
  start: string;
  end: string;
}

export interface TimesheetPunch {
  id?: number | string;
  punchedAt?: string;
  /** TimesheetPunchType (unknown codes pass through) */
  type?: string;
  deleted?: boolean;
  /** HH:MM */
  time?: string;
  /** +1 = next day, -1 = previous day */
  dayShift?: number;
  /** name of the time clock */
  clockName?: string;
}

export interface DayEvent {
  id?: number;
  code?: string;
  description: string;
  total: string;
  /** DayEventOrigin (unknown codes pass through) */
  origin?: string;
}

export interface TimesheetDay {
  /** YYYY-MM-DD */
  date: string;
  weekday?: string;
  /** 0 = Sunday ... 6 = Saturday */
  weekdayIndex?: number;
  /** DayStatus (unknown codes pass through) */
  status?: string;
  workday?: string;
  punches: TimesheetPunch[];
  events?: DayEvent[];
  excuse?: { total: string; reason?: string } | null;
  /** value of each timesheet column on this day */
  columnValues?: string[];
  schedule?: string | number | null;
  activity?: string | number | null;
  activityName?: string | null;
  parameter?: string | number | null;
}

export interface HourBank {
  previous: number;
  credit: number;
  debit: number;
  balance: number;
}

export interface Situation {
  /** text shown as is (e.g. "Férias") */
  type: string;
  start?: string;
  end?: string;
  reason?: string;
  note?: string;
}

export interface TimesheetData {
  period: Period;
  periods?: Period[];
  /** PeriodSource (unknown codes pass through) */
  periodSource?: string;
  columns?: string[];
  totals?: string[];
  days?: TimesheetDay[];
  hourBank?: HourBank | null;
  otherTotals?: { description: string; total: string }[];
  situations?: Situation[];
}

export interface HrRequest {
  id: number;
  /** RequestType (unknown codes pass through) */
  type: string;
  /** YYYY-MM-DD */
  day: string;
  /** RequestStatus (unknown codes pass through) */
  status: string;
  reason?: string;
  answer?: string | null;
  createdAt?: string;
  decidedAt?: string | null;
  /** last day (medical certificate) */
  until?: string;
  times?: string[];
  eventDescription?: string;
}
