/*
 * Ids de tela que o servidor da Maya conhece (TELAS em IaRotas.java, os mesmos do painel atual) ↔ rotas do painel novo.
 * Ida: a Maya pede "abrir_tela" com o id → abrimos a rota. Volta: mandamos o id da tela aberta como contexto da pergunta.
 */
export const SCREEN_ROUTE: Record<string, string> = {
  "dash-geral": "/dashboards/management",
  "dash-abs": "/dashboards/absenteeism",
  nr1: "/dashboards/nr1",
  "nr1-chaves": "/nr1/keys",
  pessoas: "/persons",
  empresas: "/registrations/companies",
  horarios: "/registrations/schedules",
  escalas: "/registrations/rosters",
  horasaula: "/registrations/class-hours",
  eventos: "/registrations/events",
  calendarios: "/registrations/calendars",
  parametros: "/registrations/parameters",
  justificativas: "/registrations/justifications",
  tratamento: "/timesheet",
  coletivo: "/timesheet/collective",
  solicitacoes: "/solicitations",
  "rot-diario": "/routines/daily",
  "rot-progabono": "/routines/allowance-schedules",
  "fechamento-periodo": "/closure",
  "rot-recalculo": "/routines/recalculation",
  "rot-afd": "/routines/import-afd",
  "rot-limpeza": "/routines/cleanup",
  "rot-folha": "/routines/payroll",
  "rot-manutencao": "/routines/maintenance",
  "rel-espelho": "/reports/time-card",
  "rel-fechamento": "/reports/closure",
  "rel-ocorrencias": "/reports/occurrences",
  "rel-bh": "/reports/hour-bank",
  "rel-totalizador": "/reports/totals",
  "mapa-locais": "/reports/locations",
  "fis-afd": "/fiscal/afd",
  "fis-aej": "/fiscal/aej",
  documentos: "/documents",
  "epi-painel": "/ppe/dashboard",
  "epi-entrega": "/ppe/deliver",
  "epi-materiais": "/ppe/materials",
  "epi-perfis": "/ppe/profiles",
  "epi-estoque": "/ppe/stock",
  "epi-movs": "/ppe/movements",
  "epi-config": "/ppe/config",
  ponto: "/clock-in",
  usuarios: "/users",
  bases: "/tenants",
  "log-api": "/log/changes",
  "log-sistema": "/log/system",
  planilhas: "/spreadsheets",
};

/** id da tela aberta (a rota mais longa que bate com o caminho) para o contexto da pergunta */
export function screenFromRoute(path: string): string {
  let id = "";
  let size = -1;
  for (const [k, r] of Object.entries(SCREEN_ROUTE))
    if ((path === r || path.startsWith(r + "/")) && r.length > size) {
      id = k;
      size = r.length;
    }
  if (!id && path.startsWith("/persons")) id = "pessoas";
  return id;
}
