/* rótulos do tratamento de ponto (ícone Tabler e texto de cada situação e tipo de batida) */
import type { Status, PunchType } from "../model/timesheet";

/** situação do dia (status da API) ou "excused" (dia abonado, só na tela) -> [ícone, texto] */
export const STATUS_LABEL: Record<Status | "excused", [string, string]> = {
  ok: ["ti-circle-check", "Dia correto"],
  alert: ["ti-alert-triangle", "Batidas ímpares ou falta de marcação (F.M.)"],
  absence: ["ti-circle-x", "Falta"],
  day_off: ["ti-sofa", "Folga / DSR"],
  holiday: ["ti-beach", "Feriado"],
  vacation: ["ti-plane", "Férias"],
  leave: ["ti-first-aid-kit", "Afastamento"],
  dismissed: ["ti-user-off", "Desligado"],
  not_calculated: ["ti-clock-question", "Dia ainda não calculado"],
  excused: ["ti-circle-check", "Abonado"],
};

export const BAND: Partial<Record<Status, string>> = {
  day_off: "Folga - DSR",
  holiday: "Feriado",
  vacation: "Férias",
  leave: "Afastamento",
  dismissed: "Desligado",
  absence: "Falta",
};

export const PUNCH_TITLE: Record<PunchType, string> = {
  O: "Batida do relógio",
  I: "Incluída manualmente",
  F: "Falta de marcação",
  D: "Desconsiderada",
  S: "Sugestão: aprove na barra acima",
  SD: "Sugestão: desconsiderar (batida repetida)",
};

export const PUNCH_ORIGIN: Partial<Record<PunchType, string>> = {
  O: "relógio",
  I: "incluída",
  D: "desconsiderada",
  F: "falta de marcação",
};

/** classe CSS de cada situação (as folhas de estilo usam os nomes antigos: .tr-st.falta, .tr-faixa.folga, .st-ferias) */
export const STATUS_CSS: Record<Status, string> = {
  ok: "ok",
  alert: "alerta",
  absence: "falta",
  day_off: "folga",
  holiday: "feriado",
  vacation: "ferias",
  leave: "afastamento",
  dismissed: "desligado",
  not_calculated: "nao_calculado",
};
