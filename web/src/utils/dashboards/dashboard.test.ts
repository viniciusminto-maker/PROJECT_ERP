import { test } from "node:test";
import assert from "node:assert/strict";
import {
  hN,
  rs,
  upper,
  GROUP_LABEL,
  drillDownState,
  groupLabelOf,
  filterTrail,
} from "./dashboard.ts";
import type { DashboardFilters, State } from "./data.ts";

const F: DashboardFilters = {
  companies: [{ id: 1, description: "Matriz" }],
  departments: [{ id: 2, description: "RH" }],
  jobTitles: [{ id: 3, description: "Analista" }],
  employees: [{ id: 9, name: "Ana", companyId: 1, departmentId: 2, jobTitleId: 3 }],
};
const S: State = {
  start: "2026-11-01",
  end: "2026-11-30",
  company: "",
  department: "",
  jobTitle: "",
  employee: "",
  group: "company",
  includeLeave: true,
};

test("formatação", () => {
  assert.equal(hN(150), (2.5).toLocaleString("pt-BR", { maximumFractionDigits: 0 }) + "h");
  assert.equal(rs(undefined), (0).toLocaleString("pt-BR", { style: "currency", currency: "BRL" }));
  assert.equal(upper(GROUP_LABEL.company), "Empresa");
});

test("descer um nível ao clicar", () => {
  assert.deepEqual(drillDownState(S, "1"), { ...S, company: "1", group: "department" });
  assert.deepEqual(drillDownState({ ...S, group: "department" }, "2"), {
    ...S,
    department: "2",
    group: "employee",
  });
  assert.deepEqual(drillDownState({ ...S, group: "jobTitle" }, "3"), {
    ...S,
    jobTitle: "3",
    group: "employee",
  });
  assert.deepEqual(drillDownState({ ...S, group: "employee" }, "9"), {
    ...S,
    group: "employee",
    employee: "9",
  });
});

test("rótulo do grupo e trilha de filtros", () => {
  assert.equal(groupLabelOf(null, S, 1), "1");
  assert.equal(groupLabelOf(F, S, 1), "Matriz");
  assert.equal(groupLabelOf(F, { ...S, group: "jobTitle" }, 7), "(sem cargo)");
  assert.equal(groupLabelOf(F, { ...S, group: "employee" }, 9), "Ana");
  assert.equal(groupLabelOf(F, { ...S, group: "employee" }, 8), "#8");
  assert.deepEqual(filterTrail(F, S), []);
  assert.deepEqual(filterTrail(F, { ...S, company: "1", jobTitle: "3", employee: "9" }), [
    ["company", "Matriz"],
    ["jobTitle", "Analista"],
    ["employee", "Ana"],
  ]);
});
