import { test } from "node:test";
import assert from "node:assert/strict";
import { fileNameFromDisposition, inkBounds, signerLabel, filledQuery } from "./files.ts";

test("fileNameFromDisposition", () => {
  assert.equal(fileNameFromDisposition('attachment; filename="termo.pdf"', "x.pdf"), "termo.pdf");
  assert.equal(fileNameFromDisposition("", "x.pdf"), "x.pdf");
});

test("inkBounds acha a caixa do traço (de 2 em 2 pixels)", () => {
  const w = 10,
    h = 6;
  const px = new Uint8ClampedArray(w * h * 4);
  const ink = (x: number, y: number) => (px[(y * w + x) * 4 + 3] = 255);
  ink(2, 2);
  ink(6, 4);
  ink(7, 3); // ímpar: não é lido
  assert.deepEqual(inkBounds(px, w, h), { x0: 2, y0: 2, x1: 6, y1: 4 });
  assert.deepEqual(inkBounds(new Uint8ClampedArray(w * h * 4), w, h), {
    x0: w,
    y0: h,
    x1: 0,
    y1: 0,
  });
});

test("signerLabel pelo título", () => {
  assert.equal(signerLabel("Descarte"), "O responsável pelo descarte");
  assert.equal(signerLabel("Transporte"), "O transportador");
  assert.equal(signerLabel("Entrega"), "O colaborador");
});

test("filledQuery tira os vazios", () => {
  assert.equal(filledQuery({ a: "1", b: "", c: "x y" }), "a=1&c=x+y");
});
