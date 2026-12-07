/* Máscaras, valores iniciais e corpo do POST/PUT do cadastro de Empresas (testados em companies.test.ts) */
import { intOrNull } from "./rules.ts";

/** item de GET /api/registrations/companies (CompanyDTO) */
export interface CompanyListItem {
  id: number;
  code: number;
  legalName: string;
  tradeName?: string | null;
  document?: string | null;
  city?: string | null;
  state?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  activeEmployeeCount?: number | null;
}
/** empresa na tela de edição: os campos do CompanyDTO (texto onde a tela edita) */
export type Company = Record<string, string | number | boolean | null | undefined>;

/** CAEPF: 000.000.000/000-00 */
export const maskCaepf = (v: string) =>
  v
    .replace(/\D/g, "")
    .slice(0, 14)
    .replace(/^(\d{3})(\d)/, "$1.$2")
    .replace(/^(\d{3})\.(\d{3})(\d)/, "$1.$2.$3")
    .replace(/^(\d{3})\.(\d{3})\.(\d{3})(\d)/, "$1.$2.$3/$4")
    .replace(/\/(\d{3})(\d)/, "/$1-$2");
/** CNO: 00.000.00000/00 */
export const maskCno = (v: string) =>
  v
    .replace(/\D/g, "")
    .slice(0, 12)
    .replace(/^(\d{2})(\d)/, "$1.$2")
    .replace(/^(\d{2})\.(\d{3})(\d)/, "$1.$2.$3")
    .replace(/^(\d{2})\.(\d{3})\.(\d{5})(\d)/, "$1.$2.$3/$4");

/** empresa nova (campos em branco) */
export const EMPTY_COMPANY: Company = {
  code: "",
  legalName: "",
  tradeName: "",
  documentType: "CNPJ",
  document: "",
  cei: "",
  caepf: "",
  cno: "",
  stateRegistration: "",
  zipCode: "",
  address: "",
  number: "",
  complement: "",
  district: "",
  cityId: null,
  city: "",
  state: "",
  phone: "",
  hourBankReceiptMessage: "",
  periodStart: "",
  periodEnd: "",
  hasLogo: false,
};

/** campos de texto que o CompanySaveDTO recebe */
const TEXT_FIELDS = [
  "legalName",
  "tradeName",
  "documentType",
  "document",
  "cei",
  "caepf",
  "cno",
  "stateRegistration",
  "zipCode",
  "address",
  "number",
  "complement",
  "district",
  "city",
  "phone",
  "hourBankReceiptMessage",
] as const;

/**
 * corpo do POST/PUT /api/registrations/companies: datas vazias viram null, UF em maiúsculas; o logo só vai quando
 * mudou (`logoBase64` novo, ou `removeLogo: true` quando foi tirado). Sem mudança no logo, ele fica como está.
 */
export function companyBody(e: Company, logo: { changed: boolean; base64?: string | null }) {
  const text = (k: string) => (e[k] === null || e[k] === undefined ? "" : String(e[k]));
  const body: Record<string, unknown> = Object.fromEntries(TEXT_FIELDS.map((k) => [k, text(k)]));
  body.code = intOrNull(e.code);
  body.cityId = intOrNull(e.cityId);
  body.state = text("state").toUpperCase();
  body.periodStart = text("periodStart") || null;
  body.periodEnd = text("periodEnd") || null;
  if (logo.changed) {
    if (logo.base64) body.logoBase64 = logo.base64;
    else body.removeLogo = true;
  }
  return body;
}
