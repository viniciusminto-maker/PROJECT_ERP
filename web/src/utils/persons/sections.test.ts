import { test } from "node:test";
import assert from "node:assert/strict";
import {
  validityValues,
  validityBody,
  situationRowClass,
  situationRemoveText,
  newTolerance,
  toleranceBody,
} from "./sections.ts";

test("validityValues: edição e nova", () => {
  const j = { scheduleId: 3, rosterId: null };
  assert.deepEqual(
    validityValues({ type: "E", referenceId: 9, start: "2026-01-01", end: null }, j),
    {
      type: "E",
      scheduleId: "3",
      rosterId: "9",
      start: "2026-01-01",
      end: "",
    },
  );
  const n = validityValues(null, j);
  assert.equal(n.type, "H");
  assert.equal(n.scheduleId, "3");
  assert.equal(n.rosterId, "");
  assert.match(n.start, /^\d{4}-\d{2}-\d{2}$/);
  assert.equal(validityValues(null, null).scheduleId, "");
});

test("situationRowClass", () => {
  assert.equal(situationRowClass("Desligado", false), "salvo sit-desl");
  assert.equal(situationRowClass("Férias", true), "salvo sit-ferias editando");
  assert.equal(situationRowClass("Afastamento", false), "salvo sit-afast");
});

test("situationRemoveText", () => {
  assert.equal(
    situationRemoveText({ type: "Férias", start: "2026-01-05", end: "2026-01-20" }),
    "Excluir Férias de 05/01/2026 a 20/01/2026?",
  );
  assert.equal(
    situationRemoveText({ type: "Desligado", end: "2026-02-01" }),
    "Excluir Desligado a 01/02/2026?\nO colaborador volta a ficar ativo.",
  );
});

test("newTolerance: próximo código", () => {
  assert.equal(newTolerance([{ code: 3 }, { code: "7" }, { code: "x" }]).code, 8);
  assert.equal(newTolerance([]).code, 1);
  assert.equal(newTolerance([]).dailyMinutes, 10);
});

test("toleranceBody: campos da API, minutos vazios = null", () => {
  assert.deepEqual(
    toleranceBody(
      { code: "4", description: "10 MIN", entryMinutes: "5", exitDeduct: true, dailyMinutes: 10 },
      7,
    ),
    {
      id: 7,
      code: 4,
      description: "10 MIN",
      entryMinutes: 5,
      entryDeduct: false,
      breakMinutes: null,
      breakDeduct: false,
      exitMinutes: null,
      exitDeduct: true,
      dailyMinutes: 10,
      dailyDeduct: false,
    },
  );
  assert.equal(toleranceBody(newTolerance([]), null).id, null);
});

test("validityBody: só o id do tipo escolhido", () => {
  assert.deepEqual(
    validityBody({ type: "E", scheduleId: "0", rosterId: "9", start: "2026-01-01", end: "" }),
    { type: "E", scheduleId: null, rosterId: 9, start: "2026-01-01", end: "" },
  );
  assert.deepEqual(
    validityBody({
      type: "H",
      scheduleId: "3",
      rosterId: "9",
      start: "2026-01-01",
      end: "2026-02-01",
    }),
    { type: "H", scheduleId: 3, rosterId: null, start: "2026-01-01", end: "2026-02-01" },
  );
  assert.equal(
    validityBody({ type: "H", scheduleId: "", rosterId: "", start: "", end: "" }).scheduleId,
    null,
  );
});
