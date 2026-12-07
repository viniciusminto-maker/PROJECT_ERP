/* Formatação e regras puras da tela Bases de clientes (testadas em format.test.ts) */
import { formatDateTimeBr, unaccent } from "../format.ts";

/** número no padrão pt-BR; vazio = "—" */
export const countText = (v?: number | null) =>
  v === null || v === undefined ? "—" : Number(v).toLocaleString("pt-BR");
/** data e hora no padrão pt-BR; vazio = "—" */
export const dateTimeText = (v?: string | null) => (v ? formatDateTimeBr(v) : "—");
/** identificador da base a partir do nome do cliente */
export const slug = (s: string) =>
  unaccent(s)
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .replace(/^(\d)/, "c$1")
    .slice(0, 30);
/** situação do cancelamento (status da API: pending | offline | closed | restored | error | undone | activated) -> [classe, texto] */
export const TENANT_STATUS: Record<string, [string, string]> = {
  pending: ["laranja", "Agendado: sai do ar na data"],
  offline: ["laranja", "Fora do ar (nada apagado)"],
  closed: ["", "Encerrado à mão (dados em zip)"],
  restored: ["", "Restaurado"],
  error: ["", "Erro (veja o detalhe)"],
  undone: ["", "desfeito"],
  activated: ["", "ativado"],
};
/** motivo da ativação (reason da API: reversal | payment | other) -> texto */
export const REASONS: Record<string, string> = {
  reversal: "Reversão do cancelamento",
  payment: "Pagamento / liberação de dívida",
  other: "Outro (descreva)",
};
/** classe do quadro do processamento da base nova (status: running | done | error) */
export const jobClass = (status: string) =>
  status === "running" ? "rodando" : status === "done" ? "ok" : "erro";

/** resultado de POST /api/admin/import/registration (contrato novo) */
export interface ImportCount {
  created: number;
  existing: number;
}
export interface ImportResult {
  simulated: boolean;
  companies: ImportCount;
  departments: ImportCount;
  costCenters: ImportCount;
  jobs: ImportCount;
  schedules: ImportCount;
  employees: { imported: number; skipped: number; reasons: string[] };
}
/** linhas do resultado da importação, com os mesmos textos da tela de antes ("3 novas, 1 existentes") */
export function importRows(r: ImportResult): Array<[string, string]> {
  const c = (o: ImportCount | undefined, created: string) =>
    `${o?.created ?? 0} ${created}, ${o?.existing ?? 0} existentes`;
  return [
    ["Empresas", c(r.companies, "novas")],
    ["Departamentos", c(r.departments, "novos")],
    ["Centros de custo", c(r.costCenters, "novos")],
    ["Cargos", c(r.jobs, "novos")],
    ["Horários", c(r.schedules, "novos")],
    [
      "Funcionários",
      `${r.employees?.imported ?? 0} importados, ${r.employees?.skipped ?? 0} pulados`,
    ],
  ];
}
/** hoje (AAAA-MM-DD) no fuso local */
export const todayLocal = () =>
  new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);

/** porcentagem de funcionários ativos com foto */
export const photoPercent = (withPhoto: number | undefined, active: number) =>
  Math.round(((withPhoto ?? 0) * 100) / active);

/** validação do cancelamento ("" = ok) */
export const cancelError = (v: { data: string; motivo: string; ciente: boolean }) =>
  !v.data
    ? "Informe a data."
    : v.motivo.trim().length < 10
      ? "Informe o motivo (mínimo 10 caracteres)."
      : !v.ciente
        ? "Marque o termo."
        : "";

/** validação da ativação ("" = ok) */
export const activateError = (
  v: { motivo: string; documento: string },
  fileObj: { size: number } | null,
) =>
  !v.motivo
    ? "Escolha o motivo."
    : v.documento.trim().length < 5
      ? "Descreva a documentação que libera a base."
      : fileObj && fileObj.size > 8 * 1024 * 1024
        ? "Anexo maior que 8 MB."
        : "";
