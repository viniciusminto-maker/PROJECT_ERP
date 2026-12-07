import { test } from "node:test";
import assert from "node:assert/strict";
import { readPayrollPref, cleanupDescription, payrollBody } from "./payroll.ts";

test("readPayrollPref: padrão, salvo por cima e falhas", () => {
  const p0 = readPayrollPref(() => null);
  assert.deepEqual(p0, {
    formato: "csv",
    horas: "decimal",
    id: "folha",
    codificacao: "ansi",
    desligados: false,
    cabecalho: true,
  });
  assert.equal(readPayrollPref(() => '{"formato":"txt"}').formato, "txt");
  assert.equal(readPayrollPref(() => '{"formato":"txt"}').horas, "decimal");
  assert.deepEqual(
    readPayrollPref(() => "{quebrado"),
    p0,
  );
  assert.deepEqual(
    readPayrollPref(() => {
      throw new Error("sem armazenamento");
    }),
    p0,
  );
});

test("cleanupDescription", () => {
  assert.equal(cleanupDescription("admission", "", ""), "anterior à admissão");
  assert.equal(
    cleanupDescription("days", "2026-01-01", "2026-01-31"),
    "de 01/01/2026 a 31/01/2026",
  );
  assert.equal(cleanupDescription("days", "", "2026-01-31"), "até 31/01/2026");
});

test("payrollBody: preferências da tela -> corpo do contrato novo", () => {
  const p = readPayrollPref(() => null);
  assert.deepEqual(payrollBody(p, "2026-11-10", "3", "preview"), {
    referenceDate: "2026-11-10",
    companyId: 3,
    format: "preview",
    hours: "decimal",
    idField: "payrollCode",
    encoding: "ansi",
    includeDismissed: false,
    header: true,
  });
  const b = payrollBody({ ...p, id: "cracha", codificacao: "utf8" }, "2026-11-10", "", "txt");
  assert.equal(b.idField, "badge");
  assert.equal(b.encoding, "utf8");
  assert.equal(b.companyId, null);
  assert.equal(b.format, "txt");
});
