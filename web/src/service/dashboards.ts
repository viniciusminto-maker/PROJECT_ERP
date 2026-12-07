/* Rotas dos painéis gerencial, absenteísmo e NR-1 (filtros e dados consolidados) */
import { api, qs } from "./api";
import {
  dataWithLists,
  filtersWithLists,
  type DashboardData,
  type DashboardFilters,
} from "../utils/dashboards/data";

export const dashboardsService = {
  /** GET /api/reports/filters (empresas, departamentos, cargos e colaboradores) */
  filters: () => api<Partial<DashboardFilters>>("/api/reports/filters").then(filtersWithLists),
  data: (startDate: string, endDate: string) =>
    api<Partial<DashboardData>>("/api/dashboard/data" + qs({ startDate, endDate })).then(
      dataWithLists,
    ),
};
