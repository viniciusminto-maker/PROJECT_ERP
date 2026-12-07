import { test } from "node:test";
import assert from "node:assert/strict";
import {
  hm,
  toHm,
  daySum,
  validOnes,
  filterDaily,
  planPunches,
  parseHours,
  intervalDates,
  pastRecalculation,
  isPending,
  eventSourceLabel,
} from "./daily.ts";
import type { DailyDay, DailyItem } from "../../model/routines";

const day = (status: string, punches: Array<[string, string, number]>) =>
  ({
    status,
    punches: punches.map(([time, type, dayOffset], i) => ({ id: i, time, type, dayOffset })),
  }) as unknown as DailyDay;

test("hm, toHm e daySum", () => {
  assert.equal(hm("08:30"), 510);
  assert.equal(hm("100:00"), 6000);
  assert.equal(hm("8:60"), null);
  assert.equal(toHm(510), "08:30");
  assert.equal(daySum("2026-02-28", 1), "2026-03-01");
  assert.equal(daySum("2026-03-01", -1), "2026-02-28");
});

test("validOnes só relógio e incluídas", () => {
  const d = day("ok", [
    ["08:00", "O", 0],
    ["09:00", "D", 0],
    ["12:00", "I", 0],
    ["", "F", 0],
  ]);
  assert.deepEqual(
    validOnes(d).map((m) => m.time),
    ["08:00", "12:00"],
  );
  assert.deepEqual(validOnes(null), []);
});

test("filterDaily por busca e filtro", () => {
  const items: DailyItem[] = [
    { id: 1, name: "Ana", badge: 10, department: "RH", day: day("absence", []) },
    { id: 2, name: "Bruno", badge: 20, day: day("ok", [["08:00", "O", 0]]) },
    { id: 3, name: "Caio", badge: 30, day: null },
  ];
  assert.deepEqual(
    filterDaily(items, " rh ", "todos").map((x) => x.id),
    [1],
  );
  assert.deepEqual(
    filterDaily(items, "", "pend").map((x) => x.id),
    [1],
  );
  assert.deepEqual(
    filterDaily(items, "", "sem").map((x) => x.id),
    [1, 3],
  );
  assert.deepEqual(
    filterDaily(items, "", "com").map((x) => x.id),
    [2],
  );
});

test("planPunches marca a virada da meia-noite", () => {
  const d = day("ok", [["22:00", "O", 0]]);
  assert.deepEqual(planPunches(d, ["23:00", "02:00", "03:00"]), [
    { time: "23:00", dayOffset: 0 },
    { time: "02:00", dayOffset: 1 },
    { time: "03:00", dayOffset: 1 },
  ]);
  assert.deepEqual(planPunches(null, ["08:00"]), [{ time: "08:00", dayOffset: 0 }]);
});

test("isPending só falta e alerta; eventSourceLabel traduz a origem", () => {
  assert.equal(isPending(day("absence", [])), true);
  assert.equal(isPending(day("alert", [])), true);
  assert.equal(isPending(day("ok", [])), false);
  assert.equal(isPending(null), false);
  assert.equal(eventSourceLabel("calculation"), "");
  assert.equal(eventSourceLabel("allowance"), "abono");
  assert.equal(eventSourceLabel("posting"), "lancamento");
  assert.equal(eventSourceLabel(null), "");
});

test("parseHours normaliza e marca inválidas", () => {
  assert.deepEqual(parseHours("0800 12:00;1300"), ["08:00", "12:00", "13:00"]);
  assert.deepEqual(parseHours("2500"), [null]);
  assert.deepEqual(parseHours(""), []);
});

test("intervalDates com e sem dias úteis", () => {
  assert.deepEqual(intervalDates("2026-11-13", "2026-11-16", false), [
    "2026-11-13",
    "2026-11-14",
    "2026-11-15",
    "2026-11-16",
  ]);
  assert.deepEqual(intervalDates("2026-11-13", "2026-11-16", true), ["2026-11-13", "2026-11-16"]);
  assert.equal(intervalDates("2020-01-01", "2030-01-01", false).length, 400);
});

test("pastRecalculation junta antes e agora, só datas passadas", () => {
  assert.deepEqual(
    pastRecalculation(
      { employeeIds: [1, 2], dates: ["2026-11-20", "2026-11-01"] },
      { employeeIds: [2, 3], dates: ["2026-11-01", "2026-10-01"] },
      "2026-11-16",
    ),
    { dates: ["2026-10-01", "2026-11-01"], employeeIds: [1, 2, 3] },
  );
  assert.deepEqual(pastRecalculation(undefined, { employeeIds: [], dates: [] }, "2026-11-16"), {
    dates: [],
    employeeIds: [],
  });
});
