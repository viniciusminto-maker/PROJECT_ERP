import { test } from "node:test";
import assert from "node:assert/strict";
import {
  HOW_TO,
  WANT_NOW,
  KEY,
  STATUS_CLASS,
  fromStored,
  read,
  store,
  updateAction,
  type Msg,
} from "./maya.ts";

test("pergunta de como fazer e pedido de passo a passo", () => {
  assert.equal(HOW_TO.test("Como entrego um EPI?"), true);
  assert.equal(HOW_TO.test("onde fica o fechamento"), true);
  assert.equal(HOW_TO.test("quem faltou hoje?"), false);
  assert.equal(WANT_NOW.test("me mostra o passo a passo"), true);
  assert.equal(WANT_NOW.test("como fecho o período?"), false);
});

test("conversa guardada na aba (últimas 40)", () => {
  const mem = new Map<string, string>();
  (globalThis as { sessionStorage?: unknown }).sessionStorage = {
    getItem: (k: string) => mem.get(k) ?? null,
    setItem: (k: string, v: string) => void mem.set(k, v),
  };
  assert.deepEqual(read(), []);
  const c: Msg[] = Array.from({ length: 45 }, (_, i) => ({ role: "user", content: String(i) }));
  store(c);
  const back = read();
  assert.equal(back.length, 40);
  assert.equal(back[0]?.content, "5");
  mem.set(KEY, "{quebrado");
  assert.deepEqual(read(), []);
  delete (globalThis as { sessionStorage?: unknown }).sessionStorage;
});

test("muda só a ação escolhida", () => {
  const c: Msg[] = [
    { role: "user", content: "a" },
    {
      role: "assistant",
      content: "b",
      actions: [
        { type: "confirm", description: "x" },
        { type: "confirm", description: "y" },
      ],
    },
  ];
  const n = updateAction(c, 1, 1, { status: "done" });
  assert.equal(n[0], c[0]);
  assert.equal(n[1]?.actions?.[0], c[1]?.actions?.[0]);
  assert.deepEqual(n[1]?.actions?.[1], { type: "confirm", description: "y", status: "done" });
  assert.equal(c[1]?.actions?.[1]?.status, undefined);
});

test("ação no formato atual passa direto; a guardada em português (versão anterior) é convertida", () => {
  const nav = { type: "navigate", screen: "pessoas", description: "Abri: Cadastro de pessoas" };
  assert.equal(fromStored(nav), nav);
  assert.deepEqual(fromStored({ tipo: "navegar", tela: "pessoas", descricao: "Abri" } as never), {
    type: "navigate",
    screen: "pessoas",
    description: "Abri",
  });
  assert.deepEqual(
    fromStored({
      tipo: "confirmar",
      descricao: "Cancelar",
      metodo: "POST",
      rota: "/api/ppe/movements/1/cancel",
      corpo: { reason: "x" },
      estado: "feita",
      resultado: "ok",
    } as never),
    {
      type: "confirm",
      description: "Cancelar",
      method: "POST",
      route: "/api/ppe/movements/1/cancel",
      body: { reason: "x" },
      status: "done",
      result: "ok",
    },
  );
  assert.equal(STATUS_CLASS.done, "feita");
});

test("conversa antiga na aba (acoes em português) é lida no formato novo", () => {
  const mem = new Map<string, string>();
  (globalThis as { sessionStorage?: unknown }).sessionStorage = {
    getItem: (k: string) => mem.get(k) ?? null,
    setItem: (k: string, v: string) => void mem.set(k, v),
  };
  mem.set(
    KEY,
    JSON.stringify([
      {
        role: "assistant",
        content: "b",
        acoes: [{ tipo: "confirmar", descricao: "y", estado: "cancelada" }],
      },
    ]),
  );
  assert.deepEqual(read(), [
    {
      role: "assistant",
      content: "b",
      actions: [{ type: "confirm", description: "y", status: "cancelled" }],
    },
  ]);
  delete (globalThis as { sessionStorage?: unknown }).sessionStorage;
});
