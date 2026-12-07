import { test } from "node:test";
import assert from "node:assert/strict";
import {
  isValidCpf,
  daysBetween,
  missing,
  EMPTY_RECORD,
  toRecord,
  doubleLinkText,
  saveBody,
} from "./rules.ts";

test("cpfValido confere os dígitos e recusa repetidos", () => {
  assert.equal(isValidCpf("529.982.247-25"), true);
  assert.equal(isValidCpf("52998224724"), false);
  assert.equal(isValidCpf("111.111.111-11"), false);
  assert.equal(isValidCpf("123"), false);
});

test("toRecord transforma a resposta da API (campos em inglês) em texto de formulário", () => {
  const f = toRecord({
    name: "Ana",
    companyCode: "3",
    salary: null,
    unhealthy: true,
    monthlyHours: 220,
    category: 3,
    linkNumber: "",
    dualLink: false,
    admissionDate: "2026-01-05",
    lateToleranceCode: null,
  });
  assert.equal(f.name, "Ana");
  assert.equal(f.companyCode, "3");
  assert.equal(f.salary, "");
  assert.equal(f.unhealthy, true);
  assert.equal(f.monthlyHours, "220");
  assert.equal(f.category, "3");
  assert.equal(f.linkNumber, "");
  assert.equal(f.dualLink, false);
  assert.equal(f.admissionDate, "2026-01-05");
  assert.equal(f.lateToleranceCode, "");
  assert.equal(f.sex, "M");
});

test("saveBody monta o corpo em inglês; o vínculo só vai com duplo vínculo", () => {
  const b = saveBody({
    ...EMPTY_RECORD,
    name: "Ana",
    badge: "10",
    payrollCode: "",
    companyCode: "3",
    scheduleCode: "7",
    salary: "1500,50",
    category: "1",
    monthlyHours: "220",
    unhealthy: true,
    dualLink: true,
    linkNumber: "",
  });
  assert.equal(b.name, "Ana");
  assert.equal(b.badge, "10");
  assert.equal(b.payrollCode, "");
  assert.equal(b.companyCode, "3");
  assert.equal(b.scheduleCode, "7");
  assert.equal(b.salary, 1500.5);
  assert.equal(b.category, 1);
  assert.equal(b.monthlyHours, "220");
  assert.equal(b.unhealthy, true);
  assert.equal(b.hazardous, false);
  assert.equal(b.dualLink, true);
  assert.equal(b.linkNumber, 1);
  const s = saveBody({ ...EMPTY_RECORD, dualLink: false, linkNumber: "2" });
  assert.equal(s.linkNumber, null);
  assert.equal(s.salary, null);
  assert.equal(s.category, 0);
  assert.equal(saveBody({ ...EMPTY_RECORD, dualLink: true, linkNumber: "3" }).linkNumber, 3);
  assert.equal(typeof s.category, "number");
});

test("faltando lista os obrigatórios vazios", () => {
  const f = { ...EMPTY_RECORD, name: "Ana", badge: "10" };
  const l = missing(f);
  assert.ok(l.includes("empresa"));
  assert.ok(!l.includes("nome"));
  assert.ok(!l.includes("crachá"));
  assert.ok(!l.includes("base mensal"));
});

test("textoDuploVinculo monta o CPF de 12 dígitos", () => {
  assert.deepEqual(doubleLinkText({ ...EMPTY_RECORD }), { text: "", error: false });
  assert.equal(doubleLinkText({ ...EMPTY_RECORD, dualLink: true, cpf: "123" }).error, true);
  assert.match(
    doubleLinkText({ ...EMPTY_RECORD, dualLink: true, linkNumber: "2", cpf: "529.982.247-25" })
      .text,
    /2 52998224725/,
  );
});

test("diasEntre conta inclusive", () => {
  assert.equal(daysBetween("2026-11-01", "2026-11-30"), 30);
  assert.equal(daysBetween("2026-11-05", "2026-11-05"), 1);
  assert.equal(daysBetween("", "2026-11-05"), null);
});

test("professor não exige horário", () => {
  assert.ok(missing({ ...EMPTY_RECORD, category: "0" }).includes("horário"));
  assert.ok(!missing({ ...EMPTY_RECORD, category: "3" }).includes("horário"));
});
