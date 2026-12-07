/*
 * Mapper of the timesheet and HR request answers (docs/contrato/time-calculation.md, timesheet.md "GridDTO" and
 * solicitations.md). Codes this version does not know pass through unchanged, so the screen can still show them.
 */
import { defined, optional } from '../../utils/object.ts';
import {
  DayStatus,
  TimesheetPunchType,
  DayEventOrigin,
  PeriodSource,
  RequestType,
  RequestStatus,
  type Period,
  type TimesheetPunch,
  type DayEvent,
  type TimesheetDay,
  type Situation,
  type TimesheetData,
  type HrRequest,
} from '../../types/timesheet.ts';

/* app enums and types live in types/timesheet.ts (re-exported here for the API layer callers) */
export {
  DayStatus,
  TimesheetPunchType,
  DayEventOrigin,
  PeriodSource,
  RequestType,
  RequestStatus,
  requestStatusText,
} from '../../types/timesheet.ts';
export type {
  Period,
  TimesheetPunch,
  DayEvent,
  TimesheetDay,
  HourBank,
  Situation,
  TimesheetData,
  HrRequest,
} from '../../types/timesheet.ts';

/* ---------------- code conversion ---------------- */

const DAY_STATUS_FROM_API: Record<string, DayStatus> = {
  absence: DayStatus.Absence,
  alert: DayStatus.Alert,
  day_off: DayStatus.DayOff,
  holiday: DayStatus.Holiday,
  vacation: DayStatus.Vacation,
  leave: DayStatus.Leave,
  dismissed: DayStatus.Terminated,
  not_calculated: DayStatus.NotCalculated,
};

const PUNCH_TYPE_FROM_API: Record<string, TimesheetPunchType> = {
  O: TimesheetPunchType.Clock,
  I: TimesheetPunchType.Included,
  F: TimesheetPunchType.Missing,
  D: TimesheetPunchType.Disregarded,
};

const EVENT_ORIGIN_FROM_API: Record<string, DayEventOrigin> = {
  allowance: DayEventOrigin.Excuse,
  posting: DayEventOrigin.Entry,
};

const PERIOD_SOURCE_FROM_API: Record<string, PeriodSource> = { history: PeriodSource.History };

const REQUEST_TYPE_TO_API: Record<RequestType, string> = {
  punch: 'MISSING_PUNCH',
  excuse: 'ALLOWANCE',
  medicalCertificate: 'MEDICAL_CERTIFICATE',
};

const REQUEST_STATUS_FROM_API: Record<string, RequestStatus> = {
  PENDING: RequestStatus.Pending,
  APPLYING: RequestStatus.Applying,
  APPROVED: RequestStatus.Approved,
  REJECTED: RequestStatus.Refused,
  CANCELLED: RequestStatus.Cancelled,
};

const inverse = <T extends string>(map: Record<string, T>): Record<string, string> =>
  Object.fromEntries(Object.entries(map).map(([code, value]) => [value, code]));

const REQUEST_TYPE_FROM_API = inverse(REQUEST_TYPE_TO_API as Record<string, string>);

const fromCode = (map: Record<string, string>, code: string | undefined): string | undefined =>
  code === undefined ? undefined : (map[code] ?? code);

export const requestTypeToApi = (type: RequestType): string => REQUEST_TYPE_TO_API[type];

/* ---------------- app types ---------------- */

/* ---------------- API types ---------------- */

interface PeriodApi {
  start: string;
  end: string;
  /** open | history (periods[] of the app) */
  source?: string;
}

/** GridDTO.Day */
export interface TimesheetDayApi {
  date: string;
  weekday?: string;
  weekdayIndex?: number;
  /** not_calculated, day_off, holiday, vacation, leave, dismissed, absence, alert, ok */
  status?: string;
  workday?: string;
  schedule?: number | string | null;
  activity?: number | string | null;
  activityName?: string | null;
  parameter?: number | string | null;
  parameterId?: number | null;
  punches?: {
    id?: number | string;
    time?: string;
    /** O, I, F, D (stored codes) */
    type?: string;
    dayOffset?: number;
    /** series of the clock */
    clock?: string | null;
    justification?: string | null;
  }[];
  columnTotals?: string[];
  dayEvents?: {
    id?: number;
    code?: number | string | null;
    description: string;
    minutes?: number;
    total: string;
    /** calculation | allowance | posting */
    source?: string;
  }[];
  allowance?: { total: string; reason?: string | null } | null;
}

/** GridDTO (only the fields the app reads) */
export interface GridApi {
  period: PeriodApi;
  columns?: string[];
  totals?: (string | null)[];
  otherTotals?: { description: string; total: string }[];
  days?: TimesheetDayApi[];
}

/** GET /api/app/timeCalculation (TimeCalculationDTO) */
export interface TimesheetApi {
  grid: GridApi;
  situations?: {
    type: string;
    start?: string | null;
    end?: string | null;
    reason?: string | null;
    note?: string | null;
  }[];
  hourBank?: { previous: number; credit: number; debit: number; balance: number } | null;
  /** open | history */
  periodSource?: string;
  index?: number;
  periods?: PeriodApi[];
  historyPeriodCount?: number;
}

/** an item of GET /api/app/solicitations (SolicitationDTO) */
export interface HrRequestApi {
  id: number;
  employeeId?: number;
  /** MISSING_PUNCH, ALLOWANCE, MEDICAL_CERTIFICATE */
  type: string;
  day: string;
  until?: string | null;
  hours?: string[] | null;
  reason?: string | null;
  hasPhoto?: boolean;
  /** PENDING, APPLYING, APPROVED, REJECTED, CANCELLED */
  status: string;
  answer?: string | null;
  result?: string | null;
  createdAt?: string | null;
  decidedAt?: string | null;
  decidedBy?: string | null;
  sourceEventId?: number | null;
  sourceEventDescription?: string | null;
}

/* ---------------- mappers ---------------- */

const periodFromApi = (period: PeriodApi | undefined): Period => ({
  start: period?.start ?? '',
  end: period?.end ?? '',
});

export function timesheetDayFromApi(day: TimesheetDayApi): TimesheetDay {
  return defined<TimesheetDay>({
    date: day.date,
    weekday: day.weekday,
    weekdayIndex: day.weekdayIndex,
    status: fromCode(DAY_STATUS_FROM_API, day.status),
    workday: day.workday,
    punches: (day.punches ?? []).map((punch) =>
      defined<TimesheetPunch>({
        id: punch.id,
        type: fromCode(PUNCH_TYPE_FROM_API, punch.type),
        time: punch.time,
        dayShift: punch.dayOffset,
        clockName: optional(punch.clock),
      }),
    ),
    events: day.dayEvents?.map((event) =>
      defined<DayEvent>({
        id: event.id,
        code: event.code == null ? undefined : String(event.code),
        description: event.description,
        total: event.total,
        origin: fromCode(EVENT_ORIGIN_FROM_API, event.source),
      }),
    ),
    excuse:
      day.allowance === undefined
        ? undefined
        : day.allowance &&
          defined({ total: day.allowance.total, reason: optional(day.allowance.reason) }),
    columnValues: day.columnTotals,
    schedule: day.schedule,
    activity: day.activity,
    activityName: day.activityName,
    parameter: day.parameter,
  });
}

export function timesheetFromApi(answer: TimesheetApi): TimesheetData {
  const grid: Partial<GridApi> = answer.grid ?? {};
  return defined<TimesheetData>({
    period: periodFromApi(grid.period),
    periods: answer.periods?.map(periodFromApi),
    periodSource: fromCode(PERIOD_SOURCE_FROM_API, answer.periodSource),
    columns: grid.columns,
    totals: grid.totals?.map((total) => total ?? ''),
    days: grid.days?.map(timesheetDayFromApi),
    hourBank:
      answer.hourBank === undefined
        ? undefined
        : answer.hourBank && {
            previous: answer.hourBank.previous,
            credit: answer.hourBank.credit,
            debit: answer.hourBank.debit,
            balance: answer.hourBank.balance,
          },
    otherTotals: grid.otherTotals?.map((total) => ({
      description: total.description,
      total: total.total,
    })),
    situations: answer.situations?.map((situation) =>
      defined<Situation>({
        type: situation.type,
        start: optional(situation.start),
        end: optional(situation.end),
        reason: optional(situation.reason),
        note: optional(situation.note),
      }),
    ),
  });
}

export function hrRequestFromApi(request: HrRequestApi): HrRequest {
  return defined<HrRequest>({
    id: request.id,
    type: fromCode(REQUEST_TYPE_FROM_API, request.type) ?? '',
    day: request.day,
    status: fromCode(REQUEST_STATUS_FROM_API, request.status) ?? '',
    reason: optional(request.reason),
    answer: request.answer,
    createdAt: optional(request.createdAt),
    decidedAt: request.decidedAt,
    until: optional(request.until),
    times: optional(request.hours),
    eventDescription: optional(request.sourceEventDescription),
  });
}

export interface NewHrRequest {
  pk: string;
  type: RequestType;
  day: string;
  reason: string;
  /** missing punch time (punch request) */
  time?: string;
  /** event to excuse */
  eventId?: number | null;
  /** last day (medical certificate) */
  until?: string;
  /** certificate photo as a data URL */
  photo?: string | null;
}

/** NewHrRequest -> SolicitationRequestDTO */
export function newHrRequestToApi(request: NewHrRequest): Record<string, unknown> {
  const body: Record<string, unknown> = {
    employeeId: Number(request.pk),
    type: requestTypeToApi(request.type),
    day: request.day,
    reason: request.reason,
  };
  if (request.type === RequestType.Punch) body.hours = [request.time];
  if (request.type !== RequestType.Punch && request.eventId) body.eventId = request.eventId;
  if (request.type === RequestType.MedicalCertificate) {
    body.until = request.until;
    body.photo = request.photo;
  }
  return body;
}
