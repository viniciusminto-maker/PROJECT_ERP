import { test } from "node:test";
import assert from "node:assert/strict";
import { findTutorial, type Tutorial } from "./target.ts";
import { SCREEN_ROUTE, screenFromRoute } from "./screens.ts";

const L: Tutorial[] = [
  {
    id: "entregar-epi",
    title: "Entregar EPI",
    platform: "site",
    keywords: ["entregar epi", "entrega de epi"],
    steps: [{ text: "x" }],
  },
  {
    id: "epi-app",
    title: "EPI no app",
    platform: "app",
    keywords: ["entregar epi"],
    steps: [{ text: "x" }],
  },
  {
    id: "fechar-periodo",
    title: "Fechar o período",
    platform: "site",
    keywords: ["fechar periodo", "fechamento"],
    steps: [{ text: "x" }],
  },
];

test("acharTutorial: frase, raiz e plataforma", () => {
  assert.equal(findTutorial("Como entrego um EPI?", L)?.id, "entregar-epi");
  assert.equal(findTutorial("como entregar epi pelo celular", L)?.id, "epi-app");
  assert.equal(findTutorial("Como fecho o período?", L)?.id, "fechar-periodo");
  assert.equal(findTutorial("qual a previsão do tempo", L), null);
});

test("telas: rota mais longa e ida e volta", () => {
  assert.equal(screenFromRoute("/timesheet/collective"), "coletivo");
  assert.equal(screenFromRoute("/timesheet"), "tratamento");
  assert.equal(screenFromRoute("/persons/7"), "pessoas");
  assert.equal(screenFromRoute("/"), "");
  for (const [id, r] of Object.entries(SCREEN_ROUTE)) assert.equal(screenFromRoute(r), id);
});
