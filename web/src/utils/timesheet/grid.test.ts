import { test } from "node:test";
import assert from "node:assert/strict";
import type { Day, Employee, Punch, Suggestion } from "../../model/timesheet.ts";
import {
  approvalBody,
  approvalItems,
  dayPunches,
  inclusionBatch,
  punchMenuItems,
  punchTitle,
  searchEmployees,
  slotCount,
  suggestionMap,
  suggestionTotals,
  toggled,
  idOrNull,
} from "./grid.ts";

const punch = (time: string, type: Punch["type"], extra: Partial<Punch> = {}): Punch => ({
  id: 1,
  time,
  type,
  dayOffset: 0,
  ...extra,
});
const day = (date: string, punches: Punch[]): Day =>
  ({ date, punches, dayEvents: [], status: "ok" }) as unknown as Day;

test("toggled inverte sem mexer no original", () => {
  const s = new Set(["a"]);
  assert.deepEqual([...toggled(s, "b")], ["a", "b"]);
  assert.deepEqual([...toggled(s, "a")], []);
  assert.deepEqual([...s], ["a"]);
});

test("inclusionBatch junta os dias digitados e para no primeiro erro", () => {
  const days = [day("2026-11-02", [punch("08:00", "O")]), day("2026-11-03", [])];
  const ok = inclusionBatch(days, { "2026-11-02": "12:00", "2026-11-03": " " });
  assert.equal(ok.error, undefined);
  assert.equal(ok.items.length, 1);
  assert.equal(ok.items[0]?.date, "2026-11-02");
  const bad = inclusionBatch(days, { "2026-11-02": "xx" });
  assert.ok(bad.error);
  assert.deepEqual(bad.items, []);
});

test("dayPunches esconde F/D sem fm e mistura as sugestões em ordem", () => {
  const d = day("2026-11-02", [
    punch("12:00", "O", { id: 7 }),
    punch("08:00", "D", { id: 8 }),
    punch("00:00", "F", { id: 9 }),
  ]);
  assert.deepEqual(
    dayPunches(d, false, undefined).map((m) => m.type),
    ["O"],
  );
  assert.equal(dayPunches(d, true, undefined).length, 3);
  const withSug = dayPunches(d, true, {
    include: [{ time: "13:00", dayOffset: 0, reason: null }],
    disregard: [{ id: 7, time: "12:00", reason: "repetida" }],
    result: null,
  });
  assert.deepEqual(
    withSug.map((m) => [m.time, m.type]),
    [
      ["08:00", "D"],
      ["12:00", "SD"],
      ["13:00", "S"],
    ],
  );
});

test("slotCount: mínimo 6 e sempre um par livre", () => {
  assert.equal(slotCount([]), 6);
  assert.equal(slotCount([[punch("1", "O")], new Array(6).fill(punch("1", "O"))]), 8);
});

test("punchTitle, menu e sugestões", () => {
  assert.equal(
    punchTitle(punch("08:00", "S", { reason: "previsto" })),
    "Sugestão: aprove na barra acima (previsto)",
  );
  assert.equal(
    punchTitle(punch("08:00", "I", { justification: "X" })),
    "Incluída manualmente — justificativa: X",
  );
  assert.deepEqual(
    punchMenuItems(punch("08:00", "O")).map((x) => x[0]),
    ["corrigir", "desconsiderar", "incluir"],
  );
  assert.deepEqual(
    punchMenuItems(punch("08:00", "F")).map((x) => x[0]),
    ["excluir", "incluir"],
  );
  const sugs = suggestionMap([
    {
      date: "a",
      include: [{ time: "08:00", dayOffset: 0, reason: null }],
      disregard: [],
      result: { ok: true, text: "" },
    },
    {
      date: "b",
      include: [],
      disregard: [{ id: 1, time: "09:00", reason: null }],
      result: { ok: false, text: "" },
    },
  ] as unknown as Suggestion[]);
  assert.deepEqual(suggestionTotals([...sugs.values()]), { nb: 1, nd: 1, zeroed: 1, surplus: 1 });
  assert.deepEqual(
    approvalItems(sugs, new Set(["b"]), true).map((x) => x.date),
    ["b"],
  );
  assert.equal(approvalItems(sugs, new Set(), false).length, 2);
  assert.deepEqual(
    approvalBody([
      {
        date: "2026-10-02",
        include: [{ time: "02:00", dayOffset: 1, reason: "costume" }],
        disregard: [{ id: 9, time: "02:05", reason: "repetida" }],
      },
    ]),
    [{ date: "2026-10-02", disregard: [9], include: [{ time: "02:00", dayOffset: 1 }] }],
  );
  assert.equal(idOrNull(""), null);
  assert.equal(idOrNull("12"), 12);
});

test("searchEmployees por nome ou crachá", () => {
  const list = [
    { id: 1, name: "Ana Souza", badge: 10 },
    { id: 2, name: "Bruno", badge: 20 },
  ] as Employee[];
  assert.deepEqual(
    searchEmployees(list, " souza").map((x) => x.i),
    [0],
  );
  assert.deepEqual(
    searchEmployees(list, "20").map((x) => x.id),
    [2],
  );
  assert.equal(searchEmployees(list, "").length, 2);
});
