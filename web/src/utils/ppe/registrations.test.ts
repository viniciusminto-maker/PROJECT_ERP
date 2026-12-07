import { test } from "node:test";
import assert from "node:assert/strict";
import {
  nextMaterialCode,
  materialForm,
  materialBody,
  optionalNumber,
  isCaOutsideRegistry,
  firstUriLine,
  droppedPhotoLink,
  profileSheetRows,
} from "./registrations.ts";

const mat = (code: string, extra: Record<string, unknown> = {}) => ({
  id: Number(code) || 0,
  code,
  description: "M",
  type: "EPI",
  ...extra,
});

test("nextMaterialCode", () => {
  assert.equal(nextMaterialCode([]), "0001");
  assert.equal(nextMaterialCode([mat("0007"), mat("X1"), mat("12")]), "0013");
});

test("materialForm", () => {
  assert.deepEqual(materialForm(mat("1", { replacementDays: 30, controlsStock: false })), {
    code: "1",
    description: "M",
    type: "EPI",
    caNumber: "",
    replacementDays: "30",
    minimumStock: "0",
    unitPrice: "",
    controlsStock: false,
    active: true,
  });
});

test("materialBody manda números e o caManual só quando confirmado", () => {
  const f = {
    code: "0001",
    description: "BOTA",
    type: "EPI",
    caNumber: "123",
    replacementDays: "30",
    minimumStock: "",
    unitPrice: "12.5",
    controlsStock: true,
    active: true,
  };
  assert.deepEqual(materialBody(f), {
    code: "0001",
    description: "BOTA",
    type: "EPI",
    caNumber: "123",
    replacementDays: 30,
    minimumStock: null,
    unitPrice: 12.5,
    controlsStock: true,
    active: true,
  });
  assert.equal(materialBody(f, true).caManual, true);
  assert.equal(optionalNumber(" "), null);
  assert.equal(optionalNumber("x"), null);
  assert.equal(optionalNumber("0"), 0);
});

test("isCaOutsideRegistry: 422 com código, descrição e CA preenchidos", () => {
  const f = { code: "1", description: "BOTA", caNumber: "123" };
  const e = { status: 422, code: "BUSINESS_RULE" };
  assert.equal(isCaOutsideRegistry(e, f, false), true);
  assert.equal(isCaOutsideRegistry(e, f, true), false);
  assert.equal(isCaOutsideRegistry(e, { ...f, caNumber: "" }, false), false);
  assert.equal(isCaOutsideRegistry(e, { ...f, description: " " }, false), false);
  assert.equal(isCaOutsideRegistry({ status: 409, code: "DUPLICATED" }, f, false), false);
});

test("foto arrastada do ConsultaCA", () => {
  assert.equal(firstUriLine(" https://a/b.jpg \nhttps://c"), "https://a/b.jpg");
  assert.equal(firstUriLine(""), "");
  assert.equal(
    droppedPhotoLink("https://pagina", '<img src="https://x/fotos_ca/1.jpg">'),
    "https://x/fotos_ca/1.jpg",
  );
  assert.equal(
    droppedPhotoLink("https://pagina", '<img src="https://x/outra.jpg">'),
    "https://pagina",
  );
});

test("profileSheetRows: cabeçalho, cargo sem perfil e itens do perfil", () => {
  const rows = profileSheetRows(
    [
      { id: 1, code: 11, description: "Op", activeEmployeeCount: 3 },
      { id: 2, description: "Adm", activeEmployeeCount: 1 },
    ],
    [
      {
        code: "P1",
        description: "Perfil",
        materials: [{ materialId: 5, quantity: 2 }],
        jobTitles: [{ jobTitleId: 1 }],
      },
      {
        code: "P2",
        description: "Inativo",
        active: false,
        materials: [],
        jobTitles: [{ jobTitleId: 2 }],
      },
    ],
    new Map([[5, mat("5", { caNumber: "123", caValidUntil: "2027-01-31", replacementDays: 90 })]]),
  );
  assert.equal(rows.length, 3);
  assert.equal(rows[0]?.[0], "Código do cargo");
  assert.deepEqual(rows[1], [
    11,
    "Op",
    3,
    "Perfil",
    "5",
    "M",
    "EPI",
    "123",
    "31/01/2027",
    2,
    90,
    "",
  ]);
  assert.deepEqual(rows[2], [undefined, "Adm", 1, "", "", "", "", "", "", "", "", ""]);
});
