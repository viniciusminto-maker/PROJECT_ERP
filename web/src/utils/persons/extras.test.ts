import { test } from "node:test";
import assert from "node:assert/strict";
import {
  iso,
  br,
  meters,
  fenceTarget,
  messageSeen,
  longDay,
  lessonsPerDay,
  monthGrid,
  classesBody,
} from "./extras.ts";

test("iso, br e meters", () => {
  assert.equal(iso(new Date(2026, 0, 5)), "2026-01-05");
  assert.equal(br("2026-01-05T10:00"), "05/01/2026");
  assert.equal(br(null), "");
  assert.equal(meters(250.4), "250 m");
  assert.match(meters(1500), /^1,5 km$/);
});

test("fenceTarget", () => {
  const f = [{ id: 4 }, { id: 8 }];
  assert.equal(fenceTarget(f, 0), undefined);
  assert.equal(fenceTarget(f)?.id, 4);
  assert.equal(fenceTarget(f, 8)?.id, 8);
  assert.equal(fenceTarget(f, 99), undefined);
});

test("messageSeen", () => {
  assert.equal(messageSeen({ active: false, mode: "always" }), "desativada");
  assert.equal(messageSeen({ active: true, mode: "always", views: 3 }), "vista 3x");
  assert.equal(messageSeen({ active: true, mode: "always" }), "ainda não vista");
  assert.equal(messageSeen({ active: true, mode: "once", views: 1, readAt: null }), "vista 1x");
  assert.match(
    messageSeen({ active: true, mode: "once", readAt: "2026-01-05T10:00:00" }),
    /^vista em 05\/01\/2026/,
  );
});

test("longDay", () => {
  assert.match(longDay("2026-11-16"), /16\/11/);
});

test("lessonsPerDay e monthGrid", () => {
  assert.deepEqual(lessonsPerDay([{ date: "a" }, { date: "a" }, { date: "b" }]), { a: 2, b: 1 });
  // novembro/2026 começa num domingo: 6 casas vazias (semana começa na segunda), 30 dias
  assert.deepEqual(monthGrid(new Date(2026, 10, 1)), { year: 2026, m: 10, start: 6, nDays: 30 });
});

test("classesBody: dias marcados ou período", () => {
  assert.deepEqual(
    classesBody(
      true,
      [1],
      new Set(["2026-11-20", "2026-11-18"]),
      { from: "x", until: "y" },
      new Set([1]),
    ),
    { replace: true, classHourIds: [1], dates: ["2026-11-18", "2026-11-20"] },
  );
  assert.deepEqual(
    classesBody(
      false,
      [2],
      new Set(),
      { from: "2026-11-01", until: "2026-12-31" },
      new Set([1, 3]),
    ),
    {
      replace: false,
      classHourIds: [2],
      from: "2026-11-01",
      until: "2026-12-31",
      weekDays: [1, 3],
    },
  );
});
