/* testes das regras puras das janelas do tratamento (campos, abono, calendário, correção, armazenamento) */
import { test } from "node:test";
import assert from "node:assert/strict";
import type { CodeItem, Day, Punch, TimesheetOptions } from "../../model/timesheet.ts";
import { codeLabel, fieldList, FIELD_NAME } from "./dayFields.ts";
import { allowanceDestinations, isAllowanceEvent, occurredEvents } from "./allowance.ts";
import { iso, monthCells, monthStart } from "./calendar.ts";
import {
  fixExplanation,
  fixOkLabel,
  fixTitle,
  initialFixAction,
  needsFixJustification,
  removePunchUrl,
} from "./fixPunch.ts";
import { lastPk, lastReason, readLS, storeLS } from "./storage.ts";

test("codeLabel e fieldList", () => {
  assert.equal(codeLabel({ code: 3, description: "X" }), "3 – X");
  const o = {
    activities: { "1": "Normal" },
    schedules: [{ id: null, code: 5, description: "Comercial" }],
    parameters: [{ id: 9, code: 2, description: "Padrão" }],
  } as unknown as TimesheetOptions;
  assert.deepEqual(fieldList(o, "atividade"), [{ value: "1", code: "1", name: "Normal" }]);
  assert.deepEqual(fieldList(o, "horario"), [{ value: "5", code: 5, name: "Comercial" }]);
  assert.deepEqual(fieldList(o, "parametro"), [{ value: "9", code: 2, name: "Padrão" }]);
  assert.equal(FIELD_NAME.horario, "horário");
});

test("abono: soma os eventos do cálculo e ordena os destinos", () => {
  const ev = (id: number, code: number, minutes: number, source?: string) => ({
    id,
    code,
    description: "E" + id,
    minutes,
    total: "",
    source: source ?? null,
  });
  const days = [
    { dayEvents: [ev(2, 20, 30), ev(1, 10, 15, "allowance")] },
    { dayEvents: [ev(2, 20, 30, "calculation"), ev(3, 5, 10)] },
  ] as unknown as Day[];
  assert.deepEqual(
    occurredEvents(days).map((e) => [e.id, e.minutes, e.days]),
    [
      [3, 10, 1],
      [2, 60, 2],
    ],
  );
  const c = (code: number, description: string): CodeItem => ({ id: code, code, description });
  assert.equal(isAllowanceEvent(c(1, "FALTA INJUSTIFICADA")), false);
  assert.equal(isAllowanceEvent(c(1, "falta justificada")), true);
  assert.deepEqual(
    allowanceDestinations([c(3, "HORA EXTRA"), c(9, "ABONO"), c(1, "ATRASO")]).map((x) => x.code),
    [9, 1, 3],
  );
});

test("calendário começa na segunda e tem 42 dias", () => {
  const m = monthStart("2026-11-18");
  assert.equal(iso(m), "2026-11-01");
  const cells = monthCells(m);
  assert.equal(cells.length, 42);
  assert.equal(iso(cells[0] as Date), "2026-10-26");
  assert.equal((cells[0] as Date).getDay(), 1);
});

test("textos da correção de batida", () => {
  const m = (type: Punch["type"]): Punch => ({ id: 4, time: "08:00", type, dayOffset: 0 });
  assert.equal(initialFixAction(m("D")), "restaurar");
  assert.equal(initialFixAction(m("F")), "incluir");
  assert.equal(initialFixAction(m("O")), "editar");
  assert.equal(fixTitle(m("O"), "02/11/2026"), "Batida 08:00 — 02/11/2026");
  assert.match(fixExplanation(m("F"), "02/11/2026"), /^02\/11\/2026: incluir/);
  assert.equal(fixOkLabel(m("O"), "excluir"), "Desconsiderar");
  assert.equal(fixOkLabel(m("F"), "excluir"), "Continuar");
  assert.equal(fixOkLabel(m("I"), "editar"), "Aplicar");
  assert.equal(needsFixJustification(m("I"), "editar"), true);
  assert.equal(needsFixJustification(m("D"), "restaurar"), false);
  assert.equal(removePunchUrl(m("O")), "/api/timesheet/punches/4/disregard");
  assert.equal(removePunchUrl(m("I")), "/api/timesheet/punches/4/delete");
});

test("armazenamento com e sem localStorage", () => {
  const g = globalThis as { localStorage?: unknown };
  const mem = new Map<string, string>();
  g.localStorage = {
    getItem: (k: string) => mem.get(k) ?? null,
    setItem: (k: string, v: string) => void mem.set(k, v),
  };
  storeLS("ultimoMotivo", "7");
  assert.equal(mem.get("trat_ultimoMotivo"), '"7"');
  assert.equal(lastReason(), "7");
  storeLS("pk", 12);
  assert.equal(lastPk(), 12);
  assert.deepEqual(readLS("nada", { a: 1 }), { a: 1 });
  delete g.localStorage;
  assert.equal(lastReason(), "");
  assert.equal(lastPk(), null);
  storeLS("x", 1); // sem armazenamento: não quebra
});
