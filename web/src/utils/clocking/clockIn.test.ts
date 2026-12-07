import { test } from "node:test";
import assert from "node:assert/strict";
import { hm, NONE, TEXT, confidence, isNewRecord, sealText, sealColorOf } from "./clockIn.ts";

test("horas e dias da semana", () => {
  assert.equal(hm(0), "00:00");
  assert.equal(hm(125), "02:05");
  assert.equal(hm(-90), "-01:30");
  assert.equal(hm(59.6), "01:00");
  assert.equal(NONE[0], "Dom");
  assert.equal(TEXT.procurando, "Procurando rosto…");
});

test("confiança e nova confirmação", () => {
  assert.equal(confidence(0.25), 75);
  assert.equal(confidence(1.4), 0);
  assert.equal(confidence(-0.5), 100);
  assert.equal(isNewRecord(null, 1, 1000), true);
  assert.equal(isNewRecord({ pk: 1, em: 1000 }, 1, 5000), false);
  assert.equal(isNewRecord({ pk: 1, em: 1000 }, 1, 9001), true);
  assert.equal(isNewRecord({ pk: 1, em: 1000 }, 2, 2000), true);
});

test("selo do desafio de vivacidade", () => {
  assert.match(sealText("desafio1"), /ESQUERDA/);
  assert.match(sealText("desafio2"), /DIREITA/);
  assert.equal(sealText("procurando"), "");
  assert.equal(sealColorOf("identificando"), "rgba(16,185,129,.95)");
  assert.equal(sealColorOf("desafio1"), "rgba(251,191,36,.95)");
});
