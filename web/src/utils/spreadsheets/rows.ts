/*
 * Planilhas (docs/contrato/spreadsheets.md): o que a tela mostra de cada linha conferida ou importada.
 */

/** uma linha do resultado: create/update/error (conferir) ou created/updated/unchanged/error (importar) */
export interface ImportRow {
  row: number;
  key: string;
  action: string;
  message?: string;
}

/** resultado da importação ou da conferência */
export interface ImportResult {
  checkOnly: boolean;
  rows: ImportRow[];
  created: number;
  updated: number;
  errors: number;
  total: number;
  message?: string;
}

/** etiqueta e cor da linha conferida */
export const CHECK_LABEL: Record<string, [string, string]> = {
  create: ["Criar", "verde"],
  update: ["Alterar", "azul"],
  error: ["Erro", "vermelho"],
};

/** o texto do resultado de uma linha importada, como a tela sempre mostrou */
export function resultText(r: ImportRow): string {
  switch (r.action) {
    case "created":
      return "criado";
    case "updated":
      return r.message ? `alterado (${r.message})` : "alterado";
    case "unchanged":
      return `sem alteração${r.message ? ": " + r.message : ""}`;
    case "error":
      return "erro: " + (r.message ?? "");
    default:
      return r.action;
  }
}
