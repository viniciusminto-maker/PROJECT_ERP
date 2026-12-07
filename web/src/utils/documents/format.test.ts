import { test } from "node:test";
import assert from "node:assert/strict";
import { unaccent } from "../format.ts";
import { pct, dh, keyOpens, searchQuery, batchFilter } from "./format.ts";

test("porcentagem e data/hora", () => {
  assert.equal(pct(1, 3), 33);
  assert.equal(pct(5, 0), 0);
  assert.equal(dh(null), "");
  assert.equal(
    dh("2026-11-16T08:30:00"),
    new Date("2026-11-16T08:30:00").toLocaleString("pt-BR", {
      dateStyle: "short",
      timeStyle: "short",
    }),
  );
});

test("Enter e Espaço abrem a linha", () => {
  let opened = 0;
  let prevented = 0;
  const h = keyOpens(() => opened++);
  const ev = (key: string) =>
    ({ key, preventDefault: () => prevented++ }) as unknown as Parameters<typeof h>[0];
  h(ev("Enter"));
  h(ev(" "));
  h(ev("a"));
  assert.equal(opened, 2);
  assert.equal(prevented, 2);
});

test("query string da busca ignora filtros vazios", () => {
  assert.equal(
    searchQuery({ person: "ana", companyId: "", status: "signed" }),
    "person=ana&status=signed",
  );
  assert.equal(searchQuery({ person: "" }), "");
});

test("filtro do lote: sem vazios e ids em número", () => {
  assert.deepEqual(
    batchFilter({
      person: "123",
      companyId: "4",
      departmentId: "",
      jobTitleId: "7",
      status: "signed",
      source: "",
      from: "2026-01-01",
    }),
    { person: "123", companyId: 4, jobTitleId: 7, status: "signed", from: "2026-01-01" },
  );
  assert.deepEqual(batchFilter({ person: "" }), {});
});

test("busca sem acento", () => {
  assert.equal(unaccent("João ÁVILA").toLowerCase(), "joao avila");
});
