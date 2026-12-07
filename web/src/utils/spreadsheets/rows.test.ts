import { test } from "node:test";
import assert from "node:assert/strict";
import { CHECK_LABEL, resultText } from "./rows.ts";

test("resultado de cada linha como a tela sempre mostrou", () => {
  assert.equal(resultText({ row: 2, key: "1", action: "created" }), "criado");
  assert.equal(resultText({ row: 2, key: "1", action: "updated" }), "alterado");
  assert.equal(
    resultText({
      row: 2,
      key: "1",
      action: "updated",
      message: "horário trocado a partir de hoje",
    }),
    "alterado (horário trocado a partir de hoje)",
  );
  assert.equal(
    resultText({ row: 2, key: "1", action: "unchanged", message: "já cadastrado" }),
    "sem alteração: já cadastrado",
  );
  assert.equal(
    resultText({ row: 2, key: "1", action: "error", message: 'Preencha "Nome".' }),
    'erro: Preencha "Nome".',
  );
});

test("etiquetas da conferência", () => {
  assert.deepEqual(CHECK_LABEL.create, ["Criar", "verde"]);
  assert.deepEqual(CHECK_LABEL.error, ["Erro", "vermelho"]);
});
