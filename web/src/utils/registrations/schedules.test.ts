import { test } from "node:test";
import assert from "node:assert/strict";
import { copyDayToJourneys, emptySchedule, scheduleBody, weekTotal } from "./schedules.ts";

test("emptySchedule: segunda a sexta com jornada, sábado livre, domingo DSR", () => {
  const h = emptySchedule(7);
  assert.equal(h.code, 7);
  assert.equal(h.type, "british");
  assert.deepEqual(
    h.days.map((d) => d.type),
    ["weeklyRest", "workday", "workday", "workday", "workday", "workday", "free"],
  );
  assert.equal(h.days[1].start, "08:00");
  assert.equal(h.days[0].start, "");
});

test("weekTotal soma só os dias com jornada calculada", () => {
  assert.equal(weekTotal([480, undefined, null, 240]), 720);
  assert.equal(weekTotal([]), 0);
});

test("copyDayToJourneys copia para os outros dias de jornada", () => {
  const days = emptySchedule(1).days;
  const seg = { ...days[1], start: "07:00" };
  const r = copyDayToJourneys(days, seg, 1);
  assert.equal(r[2].start, "07:00");
  assert.equal(r[2].index, 2);
  assert.equal(r[1].start, "08:00");
  assert.equal(r[6].start, "");
});

test("scheduleBody manda o ScheduleDTO com o código em número", () => {
  const h = { ...emptySchedule(3), code: "12", description: "COMERCIAL", weeklyHours: "44:00" };
  const b = scheduleBody(h);
  assert.equal(b.code, 12);
  assert.equal(b.description, "COMERCIAL");
  assert.equal(b.type, "british");
  assert.equal(b.singleFlexible, false);
  assert.equal(b.days.length, 7);
  assert.equal("weeklyHours" in b, false);
  assert.equal(scheduleBody({ ...h, code: "" }).code, null);
});
