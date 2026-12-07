/* Regras puras do cadastro de pessoa (sem React; testadas em rules.test.ts): o formulário usa os nomes da API (PersonDetail) */
import { MS_PER_DAY } from "../constants.ts";

/** formulário: os campos de PersonDetail, como texto (ou marcado/desmarcado) */
export type PersonRecord = Record<string, string | boolean>;

/** campos que a API exige (POST/PUT /api/persons) */
export const REQUIRED_FIELDS: Array<[string, string]> = [
  ["name", "nome"],
  ["sex", "sexo"],
  ["badge", "crachá"],
  ["payrollCode", "folha"],
  ["admissionDate", "admissão"],
  ["companyCode", "empresa"],
  ["departmentCode", "departamento"],
  ["costCenterCode", "centro de custo"],
  ["jobTitleCode", "cargo"],
  ["scheduleCode", "horário"],
  ["parameterCode", "parâmetros"],
  ["lateToleranceCode", "tolerância de atrasos"],
  ["overtimeToleranceCode", "tolerância de hora extra"],
  ["monthlyHours", "base mensal"],
  ["phoneAreaCode", "DDD do telefone"],
  ["mobileAreaCode", "DDD do celular"],
];

export const EMPTY_RECORD: PersonRecord = {
  name: "",
  sex: "M",
  cpf: "",
  dualLink: false,
  linkNumber: "",
  pis: "",
  birthDate: "",
  badge: "",
  payrollCode: "",
  admissionDate: "",
  salary: "",
  category: "0",
  companyCode: "",
  departmentCode: "",
  costCenterCode: "",
  jobTitleCode: "",
  scheduleCode: "",
  parameterCode: "",
  calendarCode: "",
  locationCode: "",
  lateToleranceCode: "",
  overtimeToleranceCode: "",
  monthlyHours: "220",
  unhealthy: false,
  hazardous: false,
  phoneAreaCode: "",
  phone: "",
  mobileAreaCode: "",
  mobile: "",
  email: "",
};

/** GET /api/persons/{id} (PersonDetailDTO) */
export interface PersonDetail {
  id: number;
  name: string;
  badge: string;
  payrollCode: string;
  pis: string;
  companyCode: string | null;
  departmentCode: string | null;
  costCenterCode: string | null;
  jobTitleCode: string | null;
  scheduleCode: string | null;
  parameterCode: string | null;
  calendarCode: string | null;
  lateToleranceCode: string | null;
  overtimeToleranceCode: string | null;
  locationCode: string | null;
  admissionDate: string;
  salary: number | null;
  category: number;
  monthlyHours: number | null;
  birthDate: string;
  cpf: string;
  linkNumber: string;
  sex: string;
  phoneAreaCode: string;
  phone: string;
  mobileAreaCode: string;
  mobile: string;
  email: string;
  unhealthy: boolean;
  hazardous: boolean;
  dualLink: boolean;
}

/** corpo do POST/PUT /api/persons (PersonSaveDTO) */
export interface PersonSave {
  name: string;
  badge: string;
  payrollCode: string;
  pis: string;
  companyCode: string;
  departmentCode: string;
  costCenterCode: string;
  jobTitleCode: string;
  scheduleCode: string;
  parameterCode: string;
  calendarCode: string;
  lateToleranceCode: string;
  overtimeToleranceCode: string;
  locationCode: string;
  admissionDate: string;
  salary: number | null;
  category: number;
  monthlyHours: string;
  birthDate: string;
  cpf: string;
  linkNumber: number | null;
  sex: string;
  phoneAreaCode: string;
  phone: string;
  mobileAreaCode: string;
  mobile: string;
  email: string;
  unhealthy: boolean;
  hazardous: boolean;
  dualLink: boolean;
}

/** o que a API devolve em GET /api/persons/{id} (números, nulos) vira texto de formulário */
export function toRecord(p: Partial<PersonDetail> | Record<string, unknown>): PersonRecord {
  const src = p as Record<string, unknown>;
  const f: PersonRecord = { ...EMPTY_RECORD };
  for (const k of Object.keys(EMPTY_RECORD)) {
    const v = src[k];
    if (typeof EMPTY_RECORD[k] === "boolean") f[k] = !!v;
    else f[k] = v === null || v === undefined ? (EMPTY_RECORD[k] as string) : String(v);
  }
  return f;
}

/** texto do formulário -> número (vazio = null) */
const numberOrNull = (v: unknown): number | null => {
  const t = String(v ?? "")
    .trim()
    .replace(",", ".");
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
};

/** corpo do POST/PUT /api/persons: campos em inglês; o vínculo só vai com duplo vínculo marcado */
export function saveBody(record: PersonRecord): PersonSave {
  const s = (k: string) => (typeof record[k] === "string" ? (record[k] as string) : "");
  return {
    name: s("name"),
    badge: s("badge"),
    payrollCode: s("payrollCode"),
    pis: s("pis"),
    companyCode: s("companyCode"),
    departmentCode: s("departmentCode"),
    costCenterCode: s("costCenterCode"),
    jobTitleCode: s("jobTitleCode"),
    scheduleCode: s("scheduleCode"),
    parameterCode: s("parameterCode"),
    calendarCode: s("calendarCode"),
    lateToleranceCode: s("lateToleranceCode"),
    overtimeToleranceCode: s("overtimeToleranceCode"),
    locationCode: s("locationCode"),
    admissionDate: s("admissionDate"),
    salary: numberOrNull(record.salary),
    category: Number(s("category")) || 0,
    monthlyHours: s("monthlyHours"),
    birthDate: s("birthDate"),
    cpf: s("cpf"),
    linkNumber: record.dualLink ? (numberOrNull(record.linkNumber) ?? 1) : null,
    sex: s("sex"),
    phoneAreaCode: s("phoneAreaCode"),
    phone: s("phone"),
    mobileAreaCode: s("mobileAreaCode"),
    mobile: s("mobile"),
    email: s("email"),
    unhealthy: !!record.unhealthy,
    hazardous: !!record.hazardous,
    dualLink: !!record.dualLink,
  };
}

/** campos obrigatórios ainda vazios (rótulos para a mensagem) */
export function missing(f: PersonRecord): string[] {
  // professor não usa horário (as aulas fazem a jornada); o horário que já estava fica guardado
  return REQUIRED_FIELDS.filter(
    ([k]) => !(k === "scheduleCode" && f.category === "3") && !String(f[k] ?? "").trim(),
  ).map(([, r]) => r);
}

export const digitsOnly = (v: unknown): string => String(v ?? "").replace(/\D/g, "");

/** dígitos verificadores do CPF (mesma regra da API: Rosto.cpfValido) */
export function isValidCpf(v: string): boolean {
  const c = digitsOnly(v);
  if (c.length !== 11 || /^(\d)\1{10}$/.test(c)) return false;
  const dv = (n: number) => {
    let s = 0;
    for (let i = 0; i < n; i++) s += Number(c[i]) * (n + 1 - i);
    const r = (s * 10) % 11;
    return r === 10 ? 0 : r;
  };
  return dv(9) === Number(c[9]) && dv(10) === Number(c[10]);
}

/** duplo vínculo: CPF de 12 dígitos na batida/AFD = nº do vínculo (1 a 9) + CPF */
export function doubleLinkText(f: PersonRecord): { text: string; error: boolean } {
  if (!f.dualLink) return { text: "", error: false };
  const cpf = digitsOnly(f.cpf).slice(0, 11);
  if (cpf.length !== 11) return { text: "Informe o CPF (11 dígitos)", error: true };
  return {
    text: `CPF na batida/AFD: ${f.linkNumber || "1"} ${cpf} (vínculo ${f.linkNumber || "1"} + CPF; o PIS não muda)`,
    error: false,
  };
}

/** dias de um lançamento (inclusive); null se faltar data */
export function daysBetween(start: string, end: string): number | null {
  if (!start || !end) return null;
  return (
    Math.round(
      (new Date(end + "T00:00").getTime() - new Date(start + "T00:00").getTime()) / MS_PER_DAY,
    ) + 1
  );
}

/** "AAAA-MM-DD" de hoje no fuso local */
export const todayIso = (): string => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
