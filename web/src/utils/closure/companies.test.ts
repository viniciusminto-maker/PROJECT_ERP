import { test } from "node:test";
import assert from "node:assert/strict";
import {
  companyName,
  runningJobIds,
  keepSelectable,
  totalPeople,
  sumHourBankTotals,
  closedAfter,
  monthBr,
} from "./companies.ts";

test("companyName usa o código quando existe", () => {
  assert.equal(companyName({ code: 3, name: "Alfa" }), "3 – Alfa");
  assert.equal(companyName({ code: 0, name: "Alfa" }), "0 – Alfa");
  assert.equal(companyName({ code: null, name: "Beta" }), "Beta");
  assert.equal(companyName({ name: "Beta" }), "Beta");
});

const items = [
  { id: 1, job: { id: 10, status: "running" } },
  { id: 2, job: { id: 20, status: "ok" } },
  { id: 3, job: null },
];

test("runningJobIds e keepSelectable", () => {
  assert.deepEqual(runningJobIds(items), ["10"]);
  assert.deepEqual([...keepSelectable(new Set([1, 2, 3, 9]), items)], [2, 3]);
});

test("somas e contagens", () => {
  assert.equal(totalPeople([{ activeEmployees: 2 }, { activeEmployees: 5 }]), 7);
  assert.deepEqual(
    sumHourBankTotals([
      { totals: { positive: 1, negative: 2 } },
      { totals: { positive: 3, negative: 0 } },
    ]),
    { positive: 4, negative: 2 },
  );
  const hist = [
    { start: "2026-09-01" },
    { start: "2026-10-01", open: true },
    { start: "2026-11-01" },
  ];
  assert.equal(closedAfter(hist, "2026-08-01"), 2);
  assert.equal(closedAfter(hist, "2026-10-01"), 1);
  assert.equal(monthBr("2026-11"), "11/2026");
});
