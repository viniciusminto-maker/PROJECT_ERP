import { test } from "node:test";
import assert from "node:assert/strict";
import {
  consolidate,
  hm,
  relativeMonth,
  losses,
  filtersWithLists,
  dataWithLists,
  type DashboardData,
  type State,
  type DashboardFilters,
} from "./data.ts";

const F: DashboardFilters = {
  companies: [{ id: 1, description: "X" }],
  departments: [
    { id: 10, description: "RH" },
    { id: 11, description: "TI" },
  ],
  jobTitles: [{ id: 20, description: "Analista" }],
  employees: [
    { id: 1, name: "Ana", companyId: 1, departmentId: 10, jobTitleId: 20 },
    { id: 2, name: "Bia", companyId: 1, departmentId: 11, jobTitleId: 20 },
  ],
};
const tot = (
  employeeId: number,
  eventId: number,
  minutes: number,
  estimatedValue: number,
  days: number,
) => ({
  employeeId,
  eventId,
  minutes,
  estimatedValue,
  days,
});
const D: DashboardData = {
  events: [
    { id: 1, description: "NORMAIS", cssClass: "normal" },
    { id: 2, description: "HE 50%", cssClass: "overtime" },
    { id: 3, description: "FALTA", cssClass: "negative", absenceType: "Faltas" },
    { id: 4, description: "ATESTADO", cssClass: "leave" },
  ],
  totals: [
    tot(1, 1, 9600, 0, 20),
    tot(1, 2, 120, 50, 2),
    tot(1, 3, 480, 80, 1),
    tot(2, 1, 9600, 0, 20),
    tot(2, 4, 480, 0, 1),
  ],
  days: [
    ["2026-11-02", 1, 3, 480],
    ["2026-11-02", 1, 1, 0],
    ["2026-11-03", 2, 4, 480],
    ["2026-11-03", 2, 1, 0],
  ],
};
const state: State = {
  start: "2026-11-01",
  end: "2026-11-07",
  company: "",
  department: "",
  jobTitle: "",
  employee: "",
  group: "department",
  includeLeave: true,
};

test("consolidar soma por classe, grupo e ausência", () => {
  const C = consolidate(D, F, state);
  assert.equal(C.tot.v.normal, 19200);
  assert.equal(C.tot.v.overtime, 120);
  assert.equal(C.tot.r.overtime, 50);
  assert.equal(C.tot.diasFalta, 1);
  assert.equal(C.tot.porAus.get("Faltas"), 480);
  assert.equal(C.tot.porAus.get("Afastamentos/atestados"), 480);
  assert.equal(C.grupos.size, 2);
  assert.deepEqual([...C.tot.pessoasAus].sort(), [1, 2]);
  assert.equal(C.dias.length, 7);
  assert.equal(C.dias[1]?.v.perd, 480); // 02/11
});

test("filtro por departamento e afastamento fora da taxa", () => {
  const C = consolidate(D, F, { ...state, department: "11", includeLeave: false });
  assert.equal(C.porPessoa.size, 1);
  assert.deepEqual(losses(C.tot.v, false), { perd: 0, prev: 10080 });
  assert.deepEqual(losses(C.tot.v, true), { perd: 480, prev: 10080 });
});

test("hm e mesRel", () => {
  assert.equal(hm(125), "2:05");
  assert.equal(hm(-61), "-1:01");
  assert.deepEqual(relativeMonth(-1, new Date(2026, 0, 15)), ["2025-12-01", "2025-12-31"]);
  assert.deepEqual(relativeMonth(0, new Date(2026, 1, 10)), ["2026-02-01", "2026-02-28"]);
});

test("listas ausentes da API viram vazias, com os mesmos nomes", () => {
  assert.deepEqual(filtersWithLists({}), {
    companies: [],
    departments: [],
    jobTitles: [],
    employees: [],
  });
  assert.deepEqual(filtersWithLists(F), F);
  assert.deepEqual(dataWithLists({ startDate: "2026-11-01" }), {
    startDate: "2026-11-01",
    events: [],
    totals: [],
    days: [],
  });
});

test("ausência sem tipo vira Outros débitos e classe desconhecida não entra nas somas conhecidas", () => {
  const C = consolidate(
    {
      events: [
        { id: 3, description: "ATRASO", cssClass: "negative", absenceType: null },
        { id: 5, description: "?", cssClass: "nova" },
      ],
      totals: [tot(1, 3, 30, 0, 1), tot(1, 5, 10, 0, 1)],
      days: [],
    },
    F,
    state,
  );
  assert.equal(C.tot.porAus.get("Outros débitos"), 30);
  assert.equal(C.tot.v.negative, 30);
  assert.equal(C.tot.v.overtime, undefined);
});
