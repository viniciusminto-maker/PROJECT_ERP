import { test } from "node:test";
import assert from "node:assert/strict";
import {
  applyDayQuestion,
  applyDayTo,
  changeOvertimeDay,
  clone,
  fieldText,
  lowHourBankTransfers,
  lowTransferQuestion,
  newOvertimeTable,
  overtimeDayConfig,
  overtimeDayEnabled,
  parameterBody,
  tabHasError,
  wizardBlocked,
  wizardBody,
  wizardMode,
  wizardPct,
  wizardSummary,
  type Param,
  type Simple,
} from "./parameters.ts";

const simple = (x: Partial<Simple>): Simple => ({
  description: "",
  mode: null,
  percentages: {},
  weeklyRestBank: "overtime100",
  weeklyRestCompensation: "pay100",
  ...x,
});

test("wizardMode aceita só as modalidades do assistente", () => {
  assert.equal(wizardMode(simple({ mode: "bank" })), "bank");
  assert.equal(wizardMode(simple({ mode: "compensation" })), "compensation");
  assert.equal(wizardMode(simple({ mode: "other" })), null);
  assert.equal(wizardMode(simple({ mode: null })), null);
});

test("wizardPct completa com os padrões e converte para texto", () => {
  assert.deepEqual(wizardPct(simple({ percentages: {} })), {
    weekdays: "50",
    saturday: "60",
    sunday: "100",
  });
  const percentages = { weekdays: 70, saturday: "80" } as unknown as Record<string, string>;
  assert.deepEqual(wizardPct(simple({ percentages })), {
    weekdays: "70",
    saturday: "80",
    sunday: "100",
  });
});

test("wizardBody manda os percentuais em número e os campos do contrato novo", () => {
  assert.deepEqual(
    wizardBody(
      "overtime",
      { weekdays: "50", saturday: "60", sunday: "" },
      "bank",
      "pay100",
      "LOJA",
    ),
    {
      mode: "overtime",
      percentages: { weekdays: 50, saturday: 60, sunday: null },
      weeklyRestBank: "bank",
      weeklyRestCompensation: "pay100",
      description: "LOJA",
    },
  );
});

test("wizardSummary monta a revisão de cada modalidade", () => {
  const pct = { weekdays: "50", saturday: "60", sunday: "100" };
  assert.deepEqual(wizardSummary(null, pct, "overtime100", "pay100"), [["Modalidade", "—"]]);
  assert.deepEqual(wizardSummary("bank", pct, "bank100", "pay100"), [
    ["Modalidade", "Banco de horas"],
    ["Segunda a sábado", "Banco de horas 1:1"],
    ["Domingos e feriados", "Banco de horas 100% (1h = 2h)"],
  ]);
  assert.deepEqual(wizardSummary("overtime", pct, "overtime100", "pay100").slice(1), [
    ["Segunda a sexta", "50%"],
    ["Sábado", "60%"],
    ["Domingos e feriados", "100%"],
  ]);
  assert.deepEqual(wizardSummary("compensation", pct, "overtime100", "x").at(-1), [
    "Domingos e feriados",
    "",
  ]);
  assert.deepEqual(wizardSummary("compensation", pct, "overtime100", "compensation").at(-1), [
    "Domingos e feriados",
    "Compensar 1:1",
  ]);
});

test("wizardBlocked trava cada passo pela regra certa", () => {
  const ok = { weekdays: "50", saturday: "60", sunday: "100" };
  assert.equal(wizardBlocked(1, null, 3, "", ok, false), true);
  assert.equal(wizardBlocked(1, "bank", null, "  ", ok, false), true);
  assert.equal(wizardBlocked(1, "bank", null, "LOJA", ok, false), false);
  assert.equal(wizardBlocked(2, "overtime", 3, "", { ...ok, saturday: "40" }, false), true);
  assert.equal(wizardBlocked(2, "bank", 3, "", { ...ok, saturday: "40" }, false), false);
  assert.equal(wizardBlocked(3, "bank", 3, "", ok, true), true);
  assert.equal(wizardBlocked(3, "bank", 3, "", ok, false), false);
});

test("fieldText devolve vazio para null/undefined", () => {
  assert.equal(fieldText({ a: null, b: 0, c: "x" }, "a"), "");
  assert.equal(fieldText({ a: null, b: 0, c: "x" }, "b"), "0");
  assert.equal(fieldText({}, "z"), "");
});

test("lowHourBankTransfers e lowTransferQuestion apontam % abaixo de 100", () => {
  const bh = { creditPercentage: "50", debitPercentage: " " };
  const keys = lowHourBankTransfers(bh);
  assert.deepEqual(keys, ["creditPercentage"]);
  assert.match(lowTransferQuestion(bh, keys), /\(crédito 50%\)/);
  assert.deepEqual(lowHourBankTransfers({ creditPercentage: 100, debitPercentage: 10 }), [
    "debitPercentage",
  ]);
  assert.deepEqual(lowHourBankTransfers({ creditPercentage: null, debitPercentage: null }), []);
});

test("tabHasError liga o campo com erro à aba", () => {
  assert.equal(tabHasError("eventos", new Set(["events.absences"])), true);
  assert.equal(tabHasError("calculos", ["dayOvertimeTable"]), true);
  assert.equal(tabHasError("calculos", ["calculations.nightPremiumStart"]), true);
  assert.equal(tabHasError("bh", ["hourBank.cycleStart"]), true);
  assert.equal(tabHasError("hen", ["overtimeTable.code"]), true);
  assert.equal(tabHasError("mensal", ["overtimeTable.code", "events.x"]), false);
});

const param = { code: 7, description: "LOJA" } as Param;

test("newOvertimeTable cria os 11 dias vazios", () => {
  const t = newOvertimeTable(4, param, false);
  assert.equal(t.code, 4);
  assert.equal(t.type, "N");
  assert.equal(t.description, "CD_PAR: 7 | LOJA");
  assert.equal(t.week.length, 11);
  assert.deepEqual(t.week[3], {
    weekday: 3,
    name: "Quarta",
    overtime: [null, null, null, null],
    standby: null,
    meal: null,
    art71: null,
  });
});

test("overtimeDayEnabled só libera descanso/compensado quando diferenciados", () => {
  const t = newOvertimeTable(1, param, true);
  assert.equal(overtimeDayEnabled(t, 9), false);
  assert.equal(overtimeDayEnabled(t, 10), false);
  assert.equal(overtimeDayEnabled(t, 1), true);
  assert.equal(overtimeDayEnabled({ ...t, distinguishesRest: true }, 9), true);
});

test("changeOvertimeDay, applyDayTo e overtimeDayConfig copiam sem compartilhar referência", () => {
  const t0 = newOvertimeTable(1, param, true);
  const faixa = { eventId: 5, until: "99:59" };
  const t = changeOvertimeDay(t0, 1, { overtime: [faixa, null, null, null] });
  assert.equal(t0.week[1].overtime[0], null);
  assert.deepEqual(t.week[1].overtime[0], faixa);
  const r = applyDayTo(t, t.week[1], 1, [1, 2, 3]);
  assert.deepEqual(r.week[2].overtime[0], faixa);
  assert.notEqual(r.week[2].overtime, t.week[1].overtime);
  assert.equal(r.week[4].overtime[0], null);
  assert.equal(r.week[1], t.week[1]);
  const cfg = overtimeDayConfig(t.week[1]);
  assert.deepEqual(cfg.overtime, t.week[1].overtime);
  assert.deepEqual(clone(cfg), cfg);
});

test("applyDayQuestion lista os dias alvo sem o próprio dia", () => {
  assert.equal(
    applyDayQuestion(1, [1, 2, 3]),
    "Copiar a configuração de Segunda para Terça, Quarta?",
  );
});

test("parameterBody converte os números da tela e põe os padrões", () => {
  const p: Param = {
    code: "8",
    description: "LOJA",
    events: { normalHours: { eventId: 3 } },
    calculations: { nightPremiumBreakDeductionType: "", overtimeType: "" },
    hourBank: {
      creditPercentage: "",
      debitPercentage: "50",
      tolerance: "10",
      creditValidity: "",
      cycleStart: "",
      credits: [{ origin: { eventId: 1 }, percentage: "" }],
      debits: [{ origin: { eventId: 2 }, percentage: "1.5" }],
    },
    monthly: {},
    dayOvertimeTable: { ...newOvertimeTable(4, param, true), code: "4" },
    nightOvertimeTable: null,
  };
  const b = parameterBody(p);
  assert.equal(b.code, 8);
  assert.equal(b.calculations.nightPremiumBreakDeductionType, 1);
  assert.equal(b.calculations.overtimeType, "entryDay");
  assert.equal(b.hourBank.creditPercentage, null);
  assert.equal(b.hourBank.debitPercentage, 50);
  assert.equal(b.hourBank.tolerance, 10);
  assert.equal(b.hourBank.creditValidity, null);
  assert.equal(b.hourBank.cycleStart, null);
  assert.equal(b.hourBank.credits[0]?.percentage, 0);
  assert.equal(b.hourBank.debits[0]?.percentage, 1.5);
  assert.equal(b.dayOvertimeTable?.code, 4);
  assert.equal(p.code, "8"); // não mexe no objeto da tela
});
