/* Localização dos pontos (/api/locations/*): filtros, colaboradores, pontos de um colaborador e exportação */
import { api, qs } from "./api";
import type {
  Filter,
  LocationEmployees,
  LocationFilters,
  PersonData,
} from "../utils/locations/format";

/** query string da lista de colaboradores ("outside" só vai quando marcado, como o antigo fora=1) */
export const employeesQuery = (f: Filter) => qs({ ...f, outside: f.outside || undefined });

export const locationsService = {
  filters: () => api<LocationFilters>("/api/locations/filters"),
  /** `query` = employeesQuery(filtro) */
  employees: (query: string) => api<LocationEmployees>("/api/locations/employees" + query),
  person: (pk: number, from: string, until: string) =>
    api<PersonData>(`/api/locations/person/${pk}` + qs({ from, until })),
  /** CSV dos pontos fora da cerca (Response cru; o cabeçalho x-lines traz o número de linhas) */
  inconsistencies: (f: Filter) =>
    api<Response>("/api/locations/inconsistencies.csv" + qs({ ...f, outside: undefined }), {
      raw: true,
    }),
};
