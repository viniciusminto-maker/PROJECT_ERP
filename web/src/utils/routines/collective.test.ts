import { test } from "node:test";
import assert from "node:assert/strict";
import {
  key,
  groupBy,
  countByType,
  companyPeriod,
  datesByEvent,
  pendingBody,
  type PendingItem,
} from "./collective.ts";

const it = (
  employeeId: number,
  date: string,
  type: string,
  eventId?: number | null,
): PendingItem => ({
  employeeId,
  name: "P" + employeeId,
  badge: employeeId,
  date,
  type,
  eventId,
});

test("key inclui evento (vazio sem evento)", () => {
  assert.equal(key(it(1, "2026-11-01", "missing_punch")), "1|2026-11-01|missing_punch|");
  assert.equal(key(it(1, "2026-11-01", "absence", 5)), "1|2026-11-01|absence|5");
});

test("groupBy mantém a ordem", () => {
  const g = groupBy([it(2, "a", "missing_punch"), it(1, "b", "missing_punch"), it(2, "c", "late")]);
  assert.deepEqual([...g.keys()], [2, 1]);
  assert.deepEqual(
    g.get(2)?.map((x) => x.date),
    ["a", "c"],
  );
});

test("countByType", () => {
  assert.deepEqual(
    countByType([it(1, "a", "missing_punch"), it(2, "a", "missing_punch"), it(1, "b", "absence")]),
    { missing_punch: 2, absence: 1 },
  );
});

test("companyPeriod: escolhida, senão a primeira", () => {
  const fl = {
    companies: [
      { id: 1, code: 1, description: "A", start: "2026-11-01", end: "2026-11-30" },
      { id: 2, code: 2, description: "B", start: "2026-10-16", end: "2026-11-15" },
    ],
    departments: [],
    jobTitles: [],
  };
  assert.deepEqual(companyPeriod(fl, "2"), { start: "2026-10-16", end: "2026-11-15" });
  assert.deepEqual(companyPeriod(fl, ""), { start: "2026-11-01", end: "2026-11-30" });
  assert.deepEqual(companyPeriod({ ...fl, companies: [] }, ""), { start: "", end: "" });
});

test("datesByEvent", () => {
  const m = datesByEvent([
    it(1, "a", "absence", 5),
    it(1, "b", "late", 6),
    it(1, "c", "absence", 5),
  ]);
  assert.deepEqual(
    [...m.entries()],
    [
      [5, ["a", "c"]],
      [6, ["b"]],
    ],
  );
});

test("pendingBody: filtros da tela -> corpo do contrato novo", () => {
  assert.deepEqual(
    pendingBody(
      {
        companyId: "3",
        departmentId: "",
        roleId: "7",
        start: "2026-11-01",
        end: "2026-11-30",
        minimumLateMinutes: "5",
      },
      { missing_punch: true, absence: false, late: true, early_leave: false },
    ),
    {
      start: "2026-11-01",
      end: "2026-11-30",
      companyId: 3,
      departmentId: null,
      roleId: 7,
      minimumLateMinutes: 5,
      types: { missingPunch: true, absence: false, late: true, earlyLeave: false },
    },
  );
});
