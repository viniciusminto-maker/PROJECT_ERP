import { test } from "node:test";
import assert from "node:assert/strict";
import { changeLogQuery, systemLogQuery } from "./params.ts";

test("filtro do log de alterações vai para a API sem o nome do colaborador", () => {
  assert.deepEqual(
    changeLogQuery({
      from: "2026-11-01",
      to: "2026-11-30",
      module: "API_CADASTRO",
      user: "rh",
      action: "ALTERAR",
      personId: "7",
      personName: "Ana",
      q: "x",
      page: 2,
    }),
    {
      from: "2026-11-01",
      to: "2026-11-30",
      module: "API_CADASTRO",
      action: "ALTERAR",
      user: "rh",
      personId: "7",
      q: "x",
      page: 2,
    },
  );
});

test("filtro do log do sistema vai para a API com o Nº sem espaços", () => {
  const f = {
    from: "a",
    to: "b",
    type: "D",
    table: "API_DOCUMENTOS",
    observation: "o",
    login: "l",
    ip: "i",
    user: "1",
    id: " 9 ",
    page: 1,
  };
  assert.deepEqual(systemLogQuery(f), { ...f, id: "9" });
});
