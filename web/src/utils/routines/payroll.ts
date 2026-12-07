/* Regras puras do Exportar para a folha e da Limpeza de dias (testadas em payroll.test.ts) */
import { formatDateBr } from "../format.ts";

export interface PayrollPref {
  formato: string;
  horas: string;
  id: string;
  codificacao: string;
  desligados: boolean;
  cabecalho: boolean;
}

/** preferências salvas (texto JSON lido por `get`) sobre o padrão; qualquer falha = padrão */
export const readPayrollPref = (get: () => string | null): PayrollPref => {
  const p0: PayrollPref = {
    formato: "csv",
    horas: "decimal",
    id: "folha",
    codificacao: "ansi",
    desligados: false,
    cabecalho: true,
  };
  try {
    return {
      ...p0,
      ...(JSON.parse(get() ?? "{}") as Partial<PayrollPref>),
    };
  } catch {
    return p0;
  }
};

/** corpo de POST /api/routines/payroll a partir das preferências da tela (gravadas em PT no navegador) */
export function payrollBody(
  pref: PayrollPref,
  referenceDate: string,
  companyId: string | number | null,
  format: "preview" | "csv" | "txt" | string,
) {
  return {
    referenceDate,
    companyId: Number(companyId) || null,
    format,
    hours: pref.horas,
    idField: pref.id === "cracha" ? "badge" : "payrollCode",
    encoding: pref.codificacao,
    includeDismissed: pref.desligados,
    header: pref.cabecalho,
  };
}

/** texto do que a limpeza vai apagar ("anterior à admissão", "de X a Y", "até Y") */
export const cleanupDescription = (mode: string, from: string, until: string) =>
  mode === "admission"
    ? "anterior à admissão"
    : from
      ? `de ${formatDateBr(from)} a ${formatDateBr(until)}`
      : `até ${formatDateBr(until)}`;
