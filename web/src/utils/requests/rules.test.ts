import { test } from "node:test";
import assert from "node:assert/strict";
import {
  allowanceApproval,
  idOrNull,
  missingAllowanceFields,
  missingPunchApproval,
  requestDays,
  splitHours,
  statusClass,
  type AppRequest,
} from "./rules.ts";

const br = (d: string) => d.split("-").reverse().join("/");
const base: AppRequest = {
  id: 1,
  type: "MEDICAL_CERTIFICATE",
  status: "PENDING",
  name: "Ana",
  day: "2026-11-10",
  createdAt: "2026-11-10T10:00:00",
};

test("requestDays mostra o dia ou o período", () => {
  assert.equal(requestDays(base, br), "10/11/2026");
  assert.equal(requestDays({ ...base, until: "2026-11-10" }, br), "10/11/2026");
  assert.equal(requestDays({ ...base, until: "2026-11-12" }, br), "10/11/2026 a 12/11/2026");
});

test("splitHours aceita vírgula, espaço e ponto e vírgula", () => {
  assert.deepEqual(splitHours("08:00, 12:00;13:00  17:00"), ["08:00", "12:00", "13:00", "17:00"]);
  assert.deepEqual(splitHours(""), []);
});

test("missingAllowanceFields", () => {
  assert.deepEqual(missingAllowanceFields("", ""), ["origem", "destino"]);
  assert.deepEqual(missingAllowanceFields("1", ""), ["destino"]);
  assert.deepEqual(missingAllowanceFields("1", "2"), []);
});

test("statusClass mantém as classes de antes", () => {
  assert.equal(statusClass("PENDING"), "st-pendente");
  assert.equal(statusClass("APPROVED"), "st-aprovada");
  assert.equal(statusClass("REJECTED"), "st-recusada");
  assert.equal(statusClass("CANCELLED"), "st-cancelada");
  assert.equal(statusClass("APPLYING"), "st-aplicando");
});

test("idOrNull converte o valor do select", () => {
  assert.equal(idOrNull("12"), 12);
  assert.equal(idOrNull(""), null);
  assert.equal(idOrNull("abc"), null);
});

test("corpos do aprovar no contrato novo", () => {
  assert.deepEqual(missingPunchApproval("3", "08:00, 12:00"), {
    justificationId: 3,
    hours: ["08:00", "12:00"],
  });
  assert.deepEqual(allowanceApproval("5", "7", "", false, "02:00"), {
    sourceEventId: 5,
    targetEventId: 7,
    justificationId: null,
    wholeDay: false,
    allowanceHours: "02:00",
  });
});
