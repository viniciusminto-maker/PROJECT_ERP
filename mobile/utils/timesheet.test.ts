import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  balanceColor,
  hoursMinutes,
  punchOrigin,
  recentRequests,
  requestStatusTag,
  requestStripe,
  toggled,
  totalCards,
  type HrRequest,
  type TimesheetData,
  type TimesheetDay,
} from './timesheet.ts';
import {
  DayStatus,
  RequestStatus,
  RequestType,
  TimesheetPunchType,
  hrRequestFromApi,
  newHrRequestToApi,
  requestStatusText,
  timesheetFromApi,
} from '../api/timesheet/mapper.ts';

test('minutes as ±HH:MM', () => {
  assert.equal(hoursMinutes(0), '00:00');
  assert.equal(hoursMinutes(75), '+01:15');
  assert.equal(hoursMinutes(-600), '-10:00');
  assert.equal(hoursMinutes(59.6), '+01:00');
  assert.equal(hoursMinutes(Number.NaN), '00:00');
});

test('balance color', () => {
  assert.equal(balanceColor(-1), '#f87171');
  assert.equal(balanceColor(1), '#34d399');
  assert.equal(balanceColor(0), '#eef2f8');
});

test('stripe of the request to HR', () => {
  assert.equal(requestStripe(RequestStatus.Approved), '#10b981');
  assert.equal(requestStripe(RequestStatus.Cancelled), '#10b981');
  assert.equal(requestStripe(RequestStatus.Refused), '#ef4444');
  assert.equal(requestStripe(RequestStatus.Pending), '#f59e0b');
  // one tag per status for both request screens; unknown status: the server text, neutral colors
  assert.equal(requestStatusTag(RequestStatus.Pending)[0], 'Aguardando o RH');
  assert.equal(requestStatusTag(RequestStatus.Refused)[0], 'Recusado');
  assert.deepEqual(requestStatusTag('OUTRO'), ['OUTRO', 'rgba(255,255,255,0.06)', '#9aa7bd']);
});

test('origin of the punch', () => {
  assert.equal(punchOrigin(TimesheetPunchType.Clock, 'REP 1'), 'Relógio REP 1');
  assert.equal(punchOrigin(TimesheetPunchType.Clock), 'Relógio');
  assert.equal(punchOrigin(TimesheetPunchType.Included), 'Incluída no tratamento');
  assert.equal(punchOrigin(TimesheetPunchType.Missing), 'Falta de marcação');
  assert.equal(punchOrigin(TimesheetPunchType.Disregarded), 'Desconsiderada');
  assert.equal(punchOrigin(undefined), '');
});

test('opening/closing a day returns a new set', () => {
  const open = new Set(['2026-11-01']);
  const next = toggled(open, '2026-11-02');
  assert.notEqual(open, next);
  assert.deepEqual([...next], ['2026-11-01', '2026-11-02']);
  assert.deepEqual([...toggled(next, '2026-11-01')], ['2026-11-02']);
  assert.deepEqual([...open], ['2026-11-01']);
});

test('period totals: absences, excused days, columns and other totals', () => {
  const day = (fields: Partial<TimesheetDay>): TimesheetDay => ({
    date: '2026-11-01',
    punches: [],
    ...fields,
  });
  const days = [
    day({ status: DayStatus.Absence }),
    // an excused absence without punches does not count as an absence
    day({ status: DayStatus.Absence, excuse: { total: '08:00' } }),
    // excused but with a clock punch: still an absence
    day({
      status: DayStatus.Absence,
      excuse: { total: '04:00' },
      punches: [{ type: TimesheetPunchType.Clock, time: '08:00' }],
    }),
  ];
  const data: TimesheetData = {
    period: { start: '2026-11-01', end: '2026-11-30' },
    columns: ['Normais', 'Extras'],
    totals: ['160:00', ''],
    otherTotals: [{ description: 'DSR', total: '08:00' }],
  };
  assert.deepEqual(totalCards(data, days), [
    { label: 'Faltas (dias)', value: 2, tone: 'negative' },
    { label: 'Dias abonados', value: 2, tone: 'positive' },
    { label: 'Normais', value: '160:00' },
    { label: 'DSR', value: '08:00', tone: 'blue' },
  ]);
  assert.deepEqual(totalCards(null, []), []);
});

test('recent requests: pending ones and the ones decided recently', () => {
  const request = (id: number, status: string, decidedAt?: string): HrRequest => ({
    id,
    type: RequestType.Punch,
    day: '2026-11-01',
    status,
    decidedAt,
  });
  const now = Date.parse('2026-11-20T00:00:00Z');
  const ids = recentRequests(
    [
      request(1, RequestStatus.Pending),
      request(2, RequestStatus.Applying),
      request(3, RequestStatus.Approved, '2026-11-19T00:00:00Z'),
      request(4, RequestStatus.Refused, '2026-10-01T00:00:00Z'),
    ],
    now,
    15 * 86_400_000,
  ).map((item) => item.id);
  assert.deepEqual(ids, [1, 2, 3]);
});

test('timesheet mapper: API fields and codes only in the mapper', () => {
  const data = timesheetFromApi({
    grid: {
      period: { start: '2026-11-01', end: '2026-11-30' },
      columns: ['Normais'],
      totals: ['08:00'],
      otherTotals: [{ description: 'DSR', total: '08:00' }],
      days: [
        {
          date: '2026-11-03',
          weekday: 'terça',
          weekdayIndex: 2,
          status: 'not_calculated',
          workday: '08:00',
          punches: [{ id: 1, type: 'F', time: '08:00', dayOffset: 1, clock: 'REP' }],
          dayEvents: [
            {
              id: 9,
              code: 1,
              description: 'Falta',
              minutes: 60,
              total: '01:00',
              source: 'allowance',
            },
          ],
          allowance: { total: '01:00', reason: 'médico' },
          columnTotals: ['08:00'],
          schedule: '08-17',
          activity: 'a',
          activityName: 'Atividade',
          parameter: 3,
        },
        { date: '2026-11-04', status: 'novo_status', punches: [{ type: 'X' }], allowance: null },
      ],
    },
    periods: [{ start: '2026-11-01', end: '2026-11-30', source: 'history' }],
    periodSource: 'history',
    index: 1,
    historyPeriodCount: 3,
    hourBank: { previous: 1, credit: 2, debit: 3, balance: 0 },
    situations: [{ type: 'Férias', start: 'a', end: 'b', reason: 'm', note: 'o' }],
  });
  assert.deepEqual(data, {
    period: { start: '2026-11-01', end: '2026-11-30' },
    periods: [{ start: '2026-11-01', end: '2026-11-30' }],
    periodSource: 'history',
    columns: ['Normais'],
    totals: ['08:00'],
    hourBank: { previous: 1, credit: 2, debit: 3, balance: 0 },
    otherTotals: [{ description: 'DSR', total: '08:00' }],
    situations: [{ type: 'Férias', start: 'a', end: 'b', reason: 'm', note: 'o' }],
    days: [
      {
        date: '2026-11-03',
        weekday: 'terça',
        weekdayIndex: 2,
        status: 'notCalculated',
        workday: '08:00',
        punches: [{ id: 1, type: 'missing', time: '08:00', dayShift: 1, clockName: 'REP' }],
        events: [{ id: 9, code: '1', description: 'Falta', total: '01:00', origin: 'excuse' }],
        excuse: { total: '01:00', reason: 'médico' },
        columnValues: ['08:00'],
        schedule: '08-17',
        activity: 'a',
        activityName: 'Atividade',
        parameter: 3,
      },
      // unknown codes pass through so the screen can still show them
      { date: '2026-11-04', status: 'novo_status', punches: [{ type: 'X' }], excuse: null },
    ],
  });
});

test('HR request mapper: codes in English, the screen still gets the server status text', () => {
  const request = hrRequestFromApi({
    id: 5,
    employeeId: 7,
    type: 'ALLOWANCE',
    day: '2026-11-03',
    status: 'PENDING',
    reason: 'm',
    answer: null,
    createdAt: 'c',
    decidedAt: null,
    until: '2026-11-04',
    hours: ['08:00'],
    hasPhoto: false,
    sourceEventDescription: 'Falta',
  });
  assert.deepEqual(request, {
    id: 5,
    type: 'excuse',
    day: '2026-11-03',
    status: 'pending',
    reason: 'm',
    answer: null,
    createdAt: 'c',
    decidedAt: null,
    until: '2026-11-04',
    times: ['08:00'],
    eventDescription: 'Falta',
  });
  // the screen keeps showing the text of before for each server status
  assert.equal(requestStatusText(request.status), 'PENDENTE');
  const statusText = (status: string) =>
    requestStatusText(hrRequestFromApi({ id: 1, type: 'MISSING_PUNCH', day: 'd', status }).status);
  assert.deepEqual(['PENDING', 'APPLYING', 'APPROVED', 'REJECTED', 'CANCELLED'].map(statusText), [
    'PENDENTE',
    'APLICANDO',
    'APROVADA',
    'RECUSADA',
    'CANCELADA',
  ]);
  assert.equal(statusText('OUTRO'), 'OUTRO');
  assert.equal(requestStatusText('OUTRO'), 'OUTRO');
  assert.deepEqual(
    newHrRequestToApi({ pk: '7', type: RequestType.Punch, day: 'd', reason: 'r', time: '12:30' }),
    { employeeId: 7, type: 'MISSING_PUNCH', day: 'd', reason: 'r', hours: ['12:30'] },
  );
  assert.deepEqual(
    newHrRequestToApi({
      pk: '7',
      type: RequestType.MedicalCertificate,
      day: 'd',
      reason: 'r',
      eventId: 9,
      until: 'u',
      photo: 'p',
    }),
    {
      employeeId: 7,
      type: 'MEDICAL_CERTIFICATE',
      day: 'd',
      reason: 'r',
      eventId: 9,
      until: 'u',
      photo: 'p',
    },
  );
});
