/* Pure rules of MY TIMESHEET (formatting, status tags and period totals). */
import {
  DayStatus,
  RequestStatus,
  RequestType,
  TimesheetPunchType,
  requestStatusText,
  type HrRequest,
  type TimesheetData,
  type TimesheetDay,
} from '../types/timesheet.ts';
import { pad2 } from './dates.ts';

export type {
  HourBank,
  HrRequest,
  Period,
  Situation,
  TimesheetData,
  TimesheetDay,
} from '../types/timesheet.ts';

export const TotalTone = { Positive: 'positive', Negative: 'negative', Blue: 'blue' } as const;
export type TotalTone = (typeof TotalTone)[keyof typeof TotalTone];

export interface TotalCard {
  label: string;
  value: string | number;
  tone?: TotalTone;
}

/** [label, background, text color] of a tag */
export type Tag = readonly [string, string, string];

/* day status tags on the dark theme (.st-*) */
export const STATUS: Record<string, Tag> = {
  [DayStatus.Absence]: ['Falta', 'rgba(239,68,68,0.16)', '#fca5a5'],
  [DayStatus.Alert]: ['Alerta', 'rgba(245,158,11,0.16)', '#fcd34d'],
  [DayStatus.DayOff]: ['Folga', 'rgba(96,165,250,0.14)', '#93c5fd'],
  [DayStatus.Holiday]: ['Feriado', 'rgba(96,165,250,0.14)', '#93c5fd'],
  [DayStatus.Vacation]: ['Férias', 'rgba(167,139,250,0.16)', '#c4b5fd'],
  [DayStatus.Leave]: ['Afastamento', 'rgba(167,139,250,0.16)', '#c4b5fd'],
  [DayStatus.Terminated]: ['Desligado', 'rgba(167,139,250,0.16)', '#c4b5fd'],
  [DayStatus.NotCalculated]: ['Não calculado', 'rgba(255,255,255,0.06)', '#6f7d95'],
};

/** days without work expected: no "missing punch" notice */
export const NO_WORK_STATUSES: readonly string[] = [
  DayStatus.DayOff,
  DayStatus.Holiday,
  DayStatus.Vacation,
  DayStatus.Leave,
  DayStatus.Terminated,
];

export const REQUEST_LABEL: Record<string, string> = {
  [RequestType.Punch]: 'Incluir marcação',
  [RequestType.Excuse]: 'Abonar o dia',
  [RequestType.MedicalCertificate]: 'Atestado',
};

export const REQUEST_STATUS: Record<string, Tag> = {
  [RequestStatus.Pending]: ['Aguardando o RH', 'rgba(245,158,11,0.14)', '#b45309'],
  [RequestStatus.Applying]: ['Aguardando o RH', 'rgba(245,158,11,0.14)', '#b45309'],
  [RequestStatus.Approved]: ['Aprovado', 'rgba(16,185,129,0.14)', '#047857'],
  [RequestStatus.Refused]: ['Recusado', 'rgba(239,68,68,0.14)', '#b91c1c'],
  [RequestStatus.Cancelled]: ['Cancelado', 'rgba(16,185,129,0.14)', '#047857'],
};

/** tag of a request status, the same on every screen; unknown status: the server text, neutral colors */
export const requestStatusTag = (status: string): Tag =>
  REQUEST_STATUS[status] ?? [requestStatusText(status), 'rgba(255,255,255,0.06)', '#9aa7bd'];

const MINUTES_PER_HOUR = 60;

/** minutes as ±HH:MM */
export const hoursMinutes = (minutes: number) => {
  const rounded = Math.round(Number(minutes) || 0);
  const absolute = Math.abs(rounded);
  return (
    (rounded < 0 ? '-' : rounded > 0 ? '+' : '') +
    pad2(Math.floor(absolute / MINUTES_PER_HOUR)) +
    ':' +
    pad2(absolute % MINUTES_PER_HOUR)
  );
};
export const balanceColor = (minutes: number) =>
  minutes < 0 ? '#f87171' : minutes > 0 ? '#34d399' : '#eef2f8';

/** a day excused with no worked punch (clock or included) */
export const isExcusedDay = (day: TimesheetDay): boolean =>
  !!day.excuse &&
  !day.punches.some(
    (punch) =>
      punch.type === TimesheetPunchType.Clock || punch.type === TimesheetPunchType.Included,
  );

/** PERIOD TOTALS cards: absences, excused days, timesheet columns with a total and the other totals */
export function totalCards(data: TimesheetData | null, days: TimesheetDay[]): TotalCard[] {
  const absences = days.filter(
    (day) => day.status === DayStatus.Absence && !isExcusedDay(day),
  ).length;
  const excused = days.filter((day) => day.excuse).length;
  const cards: TotalCard[] = [];
  if (absences) cards.push({ label: 'Faltas (dias)', value: absences, tone: TotalTone.Negative });
  if (excused) cards.push({ label: 'Dias abonados', value: excused, tone: TotalTone.Positive });
  (data?.columns ?? []).forEach((column, i) => {
    if (data?.totals?.[i]) cards.push({ label: column, value: data.totals[i] ?? '' });
  });
  (data?.otherTotals ?? []).forEach((total) =>
    cards.push({ label: total.description, value: total.total, tone: TotalTone.Blue }),
  );
  return cards;
}

/** colored stripe of a request to HR */
export const requestStripe = (status: string) =>
  status === RequestStatus.Approved || status === RequestStatus.Cancelled
    ? '#10b981'
    : status === RequestStatus.Refused
      ? '#ef4444'
      : '#f59e0b';

/** origin of a punch in the day detail */
export const punchOrigin = (type?: string, clockName?: string) =>
  type === TimesheetPunchType.Clock
    ? 'Relógio' + (clockName ? ' ' + clockName : '')
    : type === TimesheetPunchType.Included
      ? 'Incluída no tratamento'
      : type === TimesheetPunchType.Missing
        ? 'Falta de marcação'
        : type === TimesheetPunchType.Disregarded
          ? 'Desconsiderada'
          : '';

/** requests still worth showing: pending ones and the ones decided in the last `visibleMs` */
export const recentRequests = (requests: HrRequest[], now: number, visibleMs: number) =>
  requests.filter(
    (request) =>
      request.status === RequestStatus.Pending ||
      request.status === RequestStatus.Applying ||
      now - new Date(request.decidedAt || request.createdAt || 0).getTime() < visibleMs,
  );

/** opens/closes a day (new copy of the set) */
export function toggled(open: Set<string>, key: string): Set<string> {
  const next = new Set(open);
  if (next.has(key)) next.delete(key);
  else next.add(key);
  return next;
}
