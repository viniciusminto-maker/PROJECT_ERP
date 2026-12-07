/* textos e regras da janela "corrigir / excluir / restaurar uma batida" */
import type { Punch } from "../../model/timesheet.ts";

/** ação que a janela começa mostrando */
export const initialFixAction = (m: Punch): string =>
  m.type === "D" ? "restaurar" : m.type === "F" ? "incluir" : "editar";

export const fixTitle = (m: Punch, dateBr: string): string =>
  m.type === "F" ? `Falta de marcação — ${dateBr}` : `Batida ${m.time} — ${dateBr}`;

export const fixExplanation = (m: Punch, dateBr: string): string =>
  m.type === "O"
    ? "Batida original do relógio: pela Portaria 671 ela não é apagada. Ao corrigir, a original fica desconsiderada (guardada) e a hora certa entra como inclusão; ao excluir, ela é desconsiderada."
    : m.type === "D"
      ? "Batida desconsiderada: pode ser restaurada."
      : m.type === "F"
        ? `${dateBr}: incluir a batida que falta ou só remover a F.M.?`
        : "Batida incluída manualmente: pode ser corrigida ou excluída.";

/** texto do botão de confirmar */
export const fixOkLabel = (m: Punch, action: string): string =>
  action === "excluir" && m.type !== "F"
    ? m.type === "O"
      ? "Desconsiderar"
      : "Excluir"
    : m.type === "F"
      ? "Continuar"
      : "Aplicar";

export const needsFixJustification = (m: Punch, action: string): boolean =>
  m.type !== "D" && m.type !== "F" && action !== "restaurar";

/** rota de uma ação sobre a batida (POST /api/timesheet/punches/{id}/{action}) */
export const punchActionUrl = (id: number, action: "disregard" | "restore" | "delete"): string =>
  `/api/timesheet/punches/${id}/${action}`;

/** rota que tira a batida antiga (a do relógio é só desconsiderada) */
export const removePunchUrl = (m: Punch): string =>
  punchActionUrl(m.id, m.type === "O" ? "disregard" : "delete");
