import { test } from "node:test";
import assert from "node:assert/strict";
import { ApiError, errorMessage, qs } from "./api.ts";

test("errorMessage lê message do contrato novo e error das rotas legadas", () => {
  assert.equal(
    errorMessage({ status: 422, message: "Escolha a cidade.", code: "BUSINESS_RULE" }, "x"),
    "Escolha a cidade.",
  );
  assert.equal(errorMessage({ ok: false, error: "token ausente" }, "x"), "token ausente");
  assert.equal(errorMessage({}, "Erro 500"), "Erro 500");
});

test("ApiError expõe code, details e errors do corpo de erro", () => {
  const e = new ApiError("Falta confirmar.", 409, {
    status: 409,
    message: "Falta confirmar.",
    code: "SKIP_NOT_CONFIRMED",
    details: { from: "2026-01-01", to: "2026-01-31", days: 31 },
  });
  assert.equal(e.code, "SKIP_NOT_CONFIRMED");
  assert.equal(e.status, 409);
  assert.deepEqual(e.details, { from: "2026-01-01", to: "2026-01-31", days: 31 });
  assert.deepEqual(e.errors, {});
  const v = new ApiError("Campos inválidos", 400, {
    code: "INVALID_FIELDS",
    errors: { description: "obrigatório" },
  });
  assert.deepEqual(v.errors, { description: "obrigatório" });
  assert.deepEqual(v.details, {});
  assert.equal(new ApiError("Sem conexão com o servidor", 0).code, "");
});

test("qs ignora vazios e manda booleanos como true/false", () => {
  assert.equal(
    qs({ cityId: 5, carnival: true, q: "", x: null, y: undefined }),
    "?cityId=5&carnival=true",
  );
  assert.equal(qs({}), "");
});
