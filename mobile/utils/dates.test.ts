import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  addDays,
  brDate,
  brDateTime,
  isoDayFromNow,
  localDay,
  localDayFromNow,
  localTime,
  pad2,
  timeWithSeconds,
  toBrDate,
} from './dates.ts';
import { DAY_MS } from '../constants/time.ts';

test('toBrDate: YYYY-MM-DD and ISO date-time become DD/MM/YYYY; empty values stay empty', () => {
  assert.equal(toBrDate('2026-11-16'), '16/11/2026');
  assert.equal(toBrDate('2026-11-16T10:30:00Z'), '16/11/2026');
  assert.equal(toBrDate(''), '');
  assert.equal(toBrDate(null), '');
  assert.equal(toBrDate(undefined), '');
});

test('localDay and localTime use the phone time zone', () => {
  const date = new Date(2026, 0, 5, 7, 4);
  assert.equal(localDay(date), '2026-01-05');
  assert.equal(localTime(date.toISOString()), '07:04');
  assert.equal(pad2(3), '03');
});

test('isoDayFromNow adds whole days', () => {
  const now = Date.UTC(2026, 10, 16, 12);
  assert.equal(isoDayFromNow(7, now), '2026-11-23');
  assert.equal(isoDayFromNow(-30, now), '2026-10-17');
  assert.equal(DAY_MS, 86_400_000);
});

test('far-future replacement dates (signed years) are shown whole and compare as dates', async () => {
  const { isoDateKey } = await import('./dates.ts');
  assert.equal(toBrDate('+29405-11-11'), '11/11/29405');
  assert.ok(isoDateKey('+29405-11-11') > isoDateKey('2026-11-23'));
  assert.ok(isoDateKey('2026-11-22') < isoDateKey('2026-11-23'));
});

test('brDate, timeWithSeconds and brDateTime take a Date, ISO text or ms', () => {
  const date = new Date(2026, 10, 6, 7, 5, 9);
  assert.equal(brDate(date), '06/11/2026');
  assert.equal(brDate(date.toISOString()), '06/11/2026');
  assert.equal(brDate(date.getTime()), '06/11/2026');
  assert.equal(brDate('not a date'), '');
  assert.equal(timeWithSeconds(date), '07:05:09');
  assert.equal(localTime(date), '07:05');
  assert.equal(brDateTime(date.getTime()), date.toLocaleString('pt-BR'));
  assert.match(brDateTime(date.toISOString()), /^06\/11\/2026.*07:05:09$/);
});

test('addDays and localDayFromNow count calendar days in the phone time zone', () => {
  assert.equal(addDays('2026-11-30', 1), '2026-12-01');
  assert.equal(addDays('2026-03-01', -1), '2026-02-28');
  assert.equal(addDays('2026-11-24', 0), '2026-11-24');
  const lateEvening = new Date(2026, 10, 24, 23, 30).getTime();
  assert.equal(localDayFromNow(0, lateEvening), '2026-11-24');
  assert.equal(localDayFromNow(-9, lateEvening), '2026-11-15');
});
