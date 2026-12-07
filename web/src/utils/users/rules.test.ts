import { test } from "node:test";
import assert from "node:assert/strict";
import { companyLabel, editOf, toggleCompany, type ApiUser } from "./rules.ts";

test("companyLabel usa fantasia, razão social ou código", () => {
  const l = [
    { id: 1, code: 10, legalName: "R", tradeName: "F" },
    { id: 2, code: 20, legalName: "R2" },
    { id: 3, code: 30 },
  ];
  assert.equal(companyLabel(l, 1), "F");
  assert.equal(companyLabel(l, 2), "R2");
  assert.equal(companyLabel(l, 3), "30");
  assert.equal(companyLabel(l, 9), "9");
});

test("editOf monta a edição com a senha em branco", () => {
  const u: ApiUser = {
    id: 5,
    login: "ana",
    tenant: "t1",
    active: true,
    master: false,
    manageUsers: true,
    createdAt: "2026-11-01T08:00:00",
    lastLoginAt: null,
    companyIds: [1],
  };
  assert.deepEqual(editOf(u), {
    id: 5,
    login: "ana",
    tenant: "t1",
    companyIds: [1],
    manageUsers: true,
    master: false,
    password: "",
  });
});

test("toggleCompany", () => {
  assert.deepEqual(toggleCompany([1], 2, true), [1, 2]);
  assert.deepEqual(toggleCompany([1, 2], 1, false), [2]);
});
