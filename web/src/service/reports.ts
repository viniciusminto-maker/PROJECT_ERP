/* Relatórios (/api/reports/*) e os eventos que o relatório de totais escolhe (/api/registrations/events) */
import { api } from "./api";
import type { EventDTO, ReportFiltersDTO } from "../model/reports";

export const reportsService = {
  /** GET /api/reports/filters: empresas, colaboradores e períodos (as telas tipam o que usam) */
  filters: <T = ReportFiltersDTO>() => api<T>("/api/reports/filters"),
  events: () => api<EventDTO[]>("/api/registrations/events"),
  /** POST /api/reports/{type}: o corpo vem montado pela tela */
  generate: (type: string, body: unknown) => api<unknown>("/api/reports/" + type, { body }),
};
