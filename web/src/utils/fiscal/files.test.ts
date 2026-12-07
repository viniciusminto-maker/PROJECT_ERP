import { test } from "node:test";
import assert from "node:assert/strict";
import {
  bytes,
  companyIdOf,
  companyPeriod,
  filterPersons,
  physicalReps,
  reppOf,
  type Filters,
  type Rep,
} from "./files.ts";

const F: Filters = {
  companies: [
    { id: 1, code: 1, description: "A", start: "2026-11-01T00:00:00", end: "2026-11-30" },
    { id: 2, code: 2, description: "B" },
  ],
  employees: [
    { id: 10, name: "Ana Lima", badge: 55, companyId: 1 },
    { id: 11, name: "Bruno", badge: 7, companyId: 1 },
    { id: 12, name: "Carla", badge: 8, companyId: 2 },
  ],
};

test("bytes decodifica base64", () => {
  assert.deepEqual([...bytes("QUI=")], [65, 66]);
});

test("companyPeriod corta as datas em AAAA-MM-DD", () => {
  assert.deepEqual(companyPeriod(F, "1"), { start: "2026-11-01", end: "2026-11-30" });
  assert.deepEqual(companyPeriod(F, "2"), { start: "", end: "" });
  assert.deepEqual(companyPeriod(F, "9"), { start: "", end: "" });
});

test("reppOf e physicalReps", () => {
  const reps: Rep[] = [
    { serial: "P1", type: "repp", companyId: 1 },
    { serial: "OLD", type: "legacy" },
    { serial: "C1", type: "repc" },
    { serial: "R1", type: "rep1510" },
  ];
  assert.equal(reppOf(reps, "1")?.serial, "P1");
  assert.equal(reppOf(reps, "2"), undefined);
  assert.deepEqual(
    physicalReps(reps).map((x) => x.serial),
    ["C1", "R1"],
  );
});

test("filterPersons filtra pela empresa e pela busca (nome ou crachá exato)", () => {
  assert.deepEqual(
    filterPersons(F, "1", "").map((p) => p.id),
    [10, 11],
  );
  assert.deepEqual(
    filterPersons(F, "1", " LIMA ").map((p) => p.id),
    [10],
  );
  assert.deepEqual(
    filterPersons(F, "1", "7").map((p) => p.id),
    [11],
  );
  assert.deepEqual(filterPersons(null, "1", ""), []);
});

test("companyIdOf converte o id do select", () => {
  assert.equal(companyIdOf("3"), 3);
  assert.equal(companyIdOf(""), null);
});
