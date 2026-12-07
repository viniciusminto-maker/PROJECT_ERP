import { test } from "node:test";
import assert from "node:assert/strict";
import {
  groupBy,
  csvClosure,
  csvHourBank,
  csvOccurrences,
  csvTimeCard,
  csvTotalizer,
  fmtDoc,
  hhmmNum,
  slug,
  csvText,
  totalValue,
  type TimeCard,
} from "./formats.ts";

test("hhmmNum, fmtDoc e slug", () => {
  assert.equal(hhmmNum(150), "02:30");
  assert.equal(hhmmNum(-61), "-01:01");
  assert.equal(hhmmNum("x"), "00:00");
  assert.equal(fmtDoc("12345678000199"), "12.345.678/0001-99");
  assert.equal(fmtDoc("52998224725"), "529.982.247-25");
  assert.equal(slug("Hora extra / Saída"), "hora-extra-saida");
});

test("textoCsv escapa ; e aspas e começa com BOM", () => {
  const t = csvText([
    ["a;b", 'c"d', 1],
    ["x", null, ""],
  ]);
  assert.equal(t, '﻿"a;b";"c""d";1\r\nx;;');
});

test("csvEspelho: colunas de eventos entram uma vez e F.M. sai como texto", () => {
  const l = csvTimeCard([
    {
      header: { name: "Ana", badge: 1 },
      columns: ["Faltas"],
      days: [
        {
          date: "2026-11-02",
          weekday: "Seg",
          workday: "08:00",
          punches: [
            { time: "08:00", type: "O" },
            { time: "12:00", type: "D" },
            { time: "00:00", type: "F" },
          ],
          columnTotals: ["01:00"],
        },
      ],
      totals: [],
      otherTotals: [],
      summary: [],
      justifications: [],
    },
  ] as unknown as TimeCard[]);
  assert.equal(l[0]?.length, 12);
  assert.deepEqual(l[1], [
    "Ana",
    1,
    "02/11/2026",
    "Seg",
    "08:00",
    "08:00",
    "F.M.",
    "",
    "",
    "",
    "",
    "01:00",
  ]);
});

test("valorTot e agrupar", () => {
  assert.equal(totalValue({ id: 1, code: 1, description: "x", monetary: false }, 90), "01:30");
  assert.equal(totalValue({ id: 1, code: 1, description: "x", monetary: true }, 12345), "123,45");
  assert.deepEqual(
    groupBy([1, 2, 3, 4], (n) => (n % 2 ? "i" : "p")),
    [
      ["i", [1, 3]],
      ["p", [2, 4]],
    ],
  );
});

test("planilhas usam os campos do contrato (nulos viram vazio no CSV)", () => {
  const closure = csvClosure([
    {
      company: "ACME",
      cnpj: null,
      period: { start: "2026-10-26", end: "2026-11-25" },
      department: null,
      badge: "10",
      payrollCode: null,
      name: "Ana",
      jobTitle: "Analista",
      status: "Ativo",
      events: [
        {
          code: 5,
          description: "HORAS EXTRAS",
          value: 90,
          valueType: "H",
          display: "01:30",
          payroll: true,
          summary: true,
        },
      ],
    },
  ]);
  assert.deepEqual(closure[1], [
    "ACME",
    null,
    "10",
    null,
    "Ana",
    "Analista",
    "Ativo",
    5,
    "HORAS EXTRAS",
    "01:30",
  ]);
  assert.equal(
    csvText(closure).split(String.fromCharCode(13, 10))[1],
    "ACME;;10;;Ana;Analista;Ativo;5;HORAS EXTRAS;01:30",
  );
  const occ = csvOccurrences([
    {
      date: "02/11/2026",
      weekday: "Seg",
      company: null,
      department: "TI",
      jobTitle: null,
      employeeId: 1,
      badge: "10",
      name: "Ana",
      type: "Falta",
      hours: null,
    },
  ]);
  assert.deepEqual(occ[1], ["02/11/2026", "Seg", "10", "Ana", "TI", null, "Falta", ""]);
  const hb = csvHourBank([
    {
      company: "ACME",
      badge: "10",
      name: "Ana",
      department: null,
      jobTitle: null,
      previousBalance: "-01:00",
      credit: "02:00",
      debit: "00:30",
      currentBalance: "00:30",
      employeeId: 1,
    },
  ]);
  assert.deepEqual(hb[1], ["ACME", "10", "Ana", null, null, "-01:00", "02:00", "00:30", "00:30"]);
  const tot = csvTotalizer(
    [
      { id: 7, code: null, description: "EXTRAS", monetary: false },
      { id: 8, code: 3, description: "VALOR", monetary: true },
    ],
    [
      {
        employeeId: 1,
        company: "ACME",
        department: null,
        badge: "10",
        name: "Ana",
        values: { "7": 60 },
      },
    ],
  );
  assert.deepEqual(tot[0], ["Empresa", "Departamento", "Crachá", "Nome", " EXTRAS", "3 VALOR"]);
  assert.deepEqual(tot[1], ["ACME", null, "10", "Ana", "01:00", "0,00"]);
});
