import { test } from "node:test";
import assert from "node:assert/strict";
import { unaccent } from "../format.ts";
import {
  ddmm,
  filterJustifications,
  holidayOrder,
  holidaysBody,
  newHolidays,
  pastChangedDates,
  searchTerms,
  type Holiday,
} from "./calendars.ts";

const h = (date: string, repeatsYearly: boolean, description = "X", isNew = false): Holiday => ({
  date,
  repeatsYearly,
  description,
  isNew,
});

test("unaccent e ddmm", () => {
  assert.equal(unaccent("Ação São"), "Acao Sao");
  assert.equal(ddmm("2026-12-25"), "25/12");
  assert.equal(ddmm(""), "");
});

test("holidayOrder: novos, depois os que repetem por dia/mês, depois por data", () => {
  const l = [
    h("2026-04-03", false),
    h("2020-12-25", true),
    h("2021-01-01", true),
    h("", true, "", true),
  ];
  assert.deepEqual(
    holidayOrder(l).map((x) => x.i),
    [3, 2, 1, 0],
  );
});

test("newHolidays ignora o que já existe (inclusive o que repete no mesmo dia/mês)", () => {
  const atuais = [h("2020-12-25", true), h("2026-04-03", false)];
  const achados = [h("2026-12-25", false), h("2026-04-03", false), h("2026-11-20", true)];
  assert.deepEqual(
    newHolidays(achados, atuais).map((x) => x.date),
    ["2026-11-20"],
  );
});

test("pastChangedDates só devolve datas mudadas até hoje", () => {
  const antes = [h("2026-01-20", false, "SAO SEBASTIAO")];
  const depois = [h("2026-12-08", false, "IMACULADA"), h("2020-03-19", true, "SAO JOSE")];
  assert.deepEqual(pastChangedDates(antes, depois, 2026, "2026-06-30"), [
    "2026-01-20",
    "2026-03-19",
  ]);
});

test("holidaysBody manda só os campos do HolidayInputDTO", () => {
  assert.deepEqual(
    holidaysBody([
      { ...h("2020-11-20", true, "CONSCIENCIA NEGRA", true), source: "Nacional" },
      { ...h("2026-06-13", false, "SANTO ANTONIO"), municipal: true },
    ]),
    [
      {
        date: "2020-11-20",
        description: "CONSCIENCIA NEGRA",
        repeatsYearly: true,
        municipal: false,
      },
      { date: "2026-06-13", description: "SANTO ANTONIO", repeatsYearly: false, municipal: true },
    ],
  );
});

test("searchTerms e filterJustifications", () => {
  const terms = searchTerms("  Atestádo  med ");
  assert.deepEqual(terms, ["atestado", "med"]);
  const l = [
    { code: 2, description: "ATESTADO MEDICO" },
    { code: 10, description: "ATESTADO MÉDICO (ACOMPANHANTE)" },
    { code: 1, description: "ESQUECEU" },
  ];
  assert.deepEqual(
    filterJustifications(l, terms, { col: "code", dir: -1 }).map((x) => x.code),
    [10, 2],
  );
  assert.deepEqual(
    filterJustifications(l, [], { col: "description", dir: 1 }).map((x) => x.code),
    [2, 10, 1],
  );
});
