import { test } from "node:test";
import assert from "node:assert/strict";
import {
  REPORTS,
  REPORT_PATH,
  reportBody,
  OCCURRENCE_TYPES,
  periodOf,
  filterPeople,
  type Filters,
} from "./reportConfig.ts";

const person = (
  id: number,
  name: string,
  badge: number,
  companyId: number,
  departmentId: number,
  jobTitleId: number,
  dismissed = false,
) => ({ id, name, badge, companyId, departmentId, jobTitleId, dismissed });
const F: Filters = {
  companies: [
    { id: 1, code: 1, description: "Matriz", start: "2026-10-26T00:00:00", end: "2026-11-25" },
    { id: 2, code: 2, description: "Filial", start: "2026-11-01", end: "2026-11-30" },
  ],
  departments: [],
  jobTitles: [],
  employees: [
    person(1, "Ana Souza", 10, 1, 5, 7),
    person(2, "Bruno", 20, 2, 5, 8, true),
    person(3, "Carla", 30, 2, 6, 7),
  ],
};
const V = { companyId: "", departmentId: "", jobTitleId: "", includeDismissed: false };

test("configuração dos relatórios", () => {
  assert.equal(REPORT_PATH.timeCard, "time-card");
  assert.equal(REPORT_PATH.hourBank, "hour-bank");
  assert.equal(REPORTS.closure.landscape, false);
  assert.equal(OCCURRENCE_TYPES.filter(([, , on]) => on).length, 6);
});

test("período da empresa", () => {
  assert.deepEqual(periodOf(F, ""), { start: "2026-10-26", end: "2026-11-25" });
  assert.deepEqual(periodOf(F, "2"), { start: "2026-11-01", end: "2026-11-30" });
  assert.deepEqual(periodOf({ ...F, companies: [] }, "9"), { start: "", end: "" });
});

test("filtro de colaboradores", () => {
  assert.deepEqual(
    filterPeople(F.employees, V).map((p) => p.id),
    [1, 3],
  );
  assert.deepEqual(
    filterPeople(F.employees, { ...V, includeDismissed: true, companyId: "2" }).map((p) => p.id),
    [2, 3],
  );
  assert.deepEqual(
    filterPeople(F.employees, { ...V, jobTitleId: "7", departmentId: "6" }).map((p) => p.id),
    [3],
  );
  assert.deepEqual(
    filterPeople(F.employees, V, "  ana ").map((p) => p.id),
    [1],
  );
  assert.deepEqual(
    filterPeople(F.employees, { ...V, includeDismissed: true }, "20").map((p) => p.id),
    [2],
  );
});

test("corpo dos relatórios no contrato novo", () => {
  const v = {
    companyId: "2",
    departmentId: "",
    jobTitleId: "7",
    start: "2026-11-01",
    end: "2026-11-30",
    referenceDate: "2026-11-15",
    includeDismissed: true,
    minimumLateness: "5",
    minimumOvertime: "",
    showZeros: true,
    subtotals: true,
    summaryOnly: true,
    payrollOnly: false,
  };
  assert.deepEqual(reportBody("timeCard", v, [1, 2], [], {}), {
    companyId: 2,
    departmentId: null,
    jobTitleId: 7,
    employeeIds: [1, 2],
    includeDismissed: true,
    start: "2026-11-01",
    end: "2026-11-30",
  });
  const c = reportBody("closure", v, [1], [], {});
  assert.equal(c.referenceDate, "2026-11-15");
  assert.equal(c.summaryOnly, true);
  assert.equal(c.payrollOnly, false);
  assert.equal(c.start, undefined);
  const o = reportBody("occurrences", v, [1], [], { absence: true });
  assert.deepEqual(o.types, { absence: true });
  assert.equal(o.minimumLateness, 5);
  assert.equal(o.minimumOvertime, 0);
  const t = reportBody("totals", v, [1], [9], {});
  assert.deepEqual(t.eventIds, [9]);
  assert.equal(t.showZeros, true);
});
