import { test } from "node:test";
import assert from "node:assert/strict";
import {
  DAYS,
  classHourBody,
  eventBody,
  newClassHour,
  newRoster,
  rosterBody,
  templateDays,
  todayIso,
  weekdayName,
} from "./others.ts";

test("todayIso usa a data local com zeros à esquerda", () => {
  assert.equal(todayIso(new Date(2026, 0, 5)), "2026-01-05");
  assert.match(todayIso(), /^\d{4}-\d{2}-\d{2}$/);
});

test("templateDays põe o horário só nos dias de trabalho", () => {
  assert.deepEqual(templateDays("T,T,F,D", 7), [
    { type: "T", scheduleId: 7 },
    { type: "T", scheduleId: 7 },
    { type: "F", scheduleId: null },
    { type: "D", scheduleId: null },
  ]);
});

test("newRoster e newClassHour trazem os padrões", () => {
  const r = newRoster(4);
  assert.equal(r.code, 4);
  assert.equal(r.dsr, true);
  assert.equal(r.start, todayIso());
  const h = newClassHour(9);
  assert.equal(h.code, 9);
  assert.equal(h.minutes, 50);
  assert.equal(h.start, "07:00");
});

test("rosterBody: números, opções booleanas e dias só com tipo e horário", () => {
  const b = rosterBody({ ...newRoster(4), code: "12", baseHours: "220", id: 3, restDayOff: true }, [
    { type: "T", scheduleId: 7 },
    { type: "D" },
  ]);
  assert.equal(b.code, 12);
  assert.equal(b.baseHours, 220);
  assert.equal((b as Record<string, unknown>).restDayOff, true);
  assert.equal((b as Record<string, unknown>).compensatedBridge, false);
  assert.equal("id" in b, false);
  assert.deepEqual(b.days, [
    { type: "T", scheduleId: 7 },
    { type: "D", scheduleId: null },
  ]);
});

test("eventBody: fator com vírgula vira número; vazio null; resumo vazio null", () => {
  const b = eventBody({
    code: "5",
    description: "HE 60%",
    factor: "1,60",
    summaryId: "",
    web: true,
  });
  assert.equal(b.code, 5);
  assert.equal(b.factor, 1.6);
  assert.equal(b.summaryId, null);
  assert.equal((b as Record<string, unknown>).web, true);
  assert.equal((b as Record<string, unknown>).monetary, false);
  assert.equal(eventBody({ factor: "" }).factor, null);
});

test("eventBody: categorias da sugestão e do tratamento coletivo; vazias vão null", () => {
  const b = eventBody({ suggestionKind: "surplus", inconsistencyKind: "none" });
  assert.equal(b.suggestionKind, "surplus");
  assert.equal(b.inconsistencyKind, "none");
  const v = eventBody({ suggestionKind: "", inconsistencyKind: null });
  assert.equal(v.suggestionKind, null);
  assert.equal(v.inconsistencyKind, null);
});

test("classHourBody: inteiros, fator do prêmio e eventos vazios como null", () => {
  const b = classHourBody({
    ...newClassHour(3),
    id: 8,
    teacherCount: 2,
    lateTolerance: "5",
    bonusFactor: "1,50",
    givenEventId: 10,
  });
  assert.equal(b.code, 3);
  assert.equal(b.lateTolerance, 5);
  assert.equal(b.bonusFactor, 1.5);
  assert.equal(b.givenEventId, 10);
  assert.equal(b.bonusEventId, null);
  assert.equal("id" in b, false);
  assert.equal("teacherCount" in b, false);
});

test("weekdayName", () => {
  assert.equal(DAYS.length, 7);
  assert.equal(weekdayName(1), "Seg");
  assert.equal(weekdayName(7), "Dom");
  assert.equal(weekdayName(9), "?");
});
