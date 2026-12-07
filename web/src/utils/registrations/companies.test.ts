import { test } from "node:test";
import assert from "node:assert/strict";
import { companyBody, EMPTY_COMPANY, maskCaepf, maskCno } from "./companies.ts";

test("maskCaepf formata e limita a 14 dígitos", () => {
  assert.equal(maskCaepf("12345678901234"), "123.456.789/012-34");
  assert.equal(maskCaepf("123.4"), "123.4");
  assert.equal(maskCaepf("1234567890123499"), "123.456.789/012-34");
});

test("maskCno formata e limita a 12 dígitos", () => {
  assert.equal(maskCno("123456789012"), "12.345.67890/12");
  assert.equal(maskCno("12a3"), "12.3");
});

test("EMPTY_COMPANY começa com CNPJ e sem logo", () => {
  assert.equal(EMPTY_COMPANY.documentType, "CNPJ");
  assert.equal(EMPTY_COMPANY.hasLogo, false);
});

test("companyBody: código número, datas vazias null, UF maiúscula e logo só quando mudou", () => {
  const e = { ...EMPTY_COMPANY, code: "12", legalName: "ACME", state: "sp", hasLogo: true };
  const b = companyBody(e, { changed: false });
  assert.equal(b.code, 12);
  assert.equal(b.legalName, "ACME");
  assert.equal(b.state, "SP");
  assert.equal(b.periodStart, null);
  assert.equal(b.cityId, null);
  assert.equal("hasLogo" in b, false);
  assert.equal("logoBase64" in b, false);
  assert.equal("removeLogo" in b, false);
  assert.equal(
    companyBody({ ...e, periodStart: "2026-11-01" }, { changed: false }).periodStart,
    "2026-11-01",
  );
  assert.equal(companyBody(e, { changed: true, base64: "data:x" }).logoBase64, "data:x");
  assert.equal(companyBody(e, { changed: true, base64: null }).removeLogo, true);
});
