/* Cadastros auxiliares (/api/registrations/*, justificativas e o recálculo oferecido pelos calendários):
   as telas chamam estas funções em vez de montar URL e método */
import { api, qs } from "./api";

export type Message = { message?: string };
export type Saved = { id: number; message?: string };

/** recursos com a mesma forma de lista/detalhe/gravação/remoção em /api/registrations/<recurso> */
export type RegistrationResource =
  | "calendars"
  | "classHours"
  | "companies"
  | "eventRegistrations"
  | "events"
  | "overtimeTables"
  | "parameters"
  | "rosters"
  | "schedules"
  | "summaries";

type Id = number | string;
const base = (r: RegistrationResource) => "/api/registrations/" + r;

/** GET /api/registrations/<recurso> */
export const listRegistrations = <T>(r: RegistrationResource) => api<T>(base(r));
/** GET /api/registrations/<recurso>/<id> */
export const getRegistration = <T>(r: RegistrationResource, id: Id) => api<T>(base(r) + "/" + id);
/** PUT /api/registrations/<recurso>/<id> com id; POST /api/registrations/<recurso> sem id */
export const saveRegistration = <T = Saved>(
  r: RegistrationResource,
  id: Id | null | undefined,
  body: unknown,
) => api<T>(id ? base(r) + "/" + id : base(r), { method: id ? "PUT" : "POST", body });
/** POST /api/registrations/<recurso> (o id, se houver, vai no corpo) */
export const createRegistration = <T = Saved>(r: RegistrationResource, body: unknown) =>
  api<T>(base(r), { body });
/** DELETE /api/registrations/<recurso>/<id> */
export const deleteRegistration = (r: RegistrationResource, id: Id) =>
  api<Message>(base(r) + "/" + id, { method: "DELETE" });

/* ---------- calendários ---------- */
export const searchCities = <T>(q: string) =>
  api<T>("/api/registrations/calendars/cities" + qs({ q }));
export const holidaySuggestions = <T>(cityId: number | null | undefined, carnival: boolean) =>
  api<T>("/api/registrations/calendars/suggestions" + qs({ cityId, carnival }));
/** quem usa o calendário (para oferecer o recálculo) */
export const calendarPersons = (calendarId: Id) =>
  api<Array<{ id: number }>>("/api/routines/persons" + qs({ calendarId }));
/** recalcula os dias alterados de quem usa o calendário */
export const recalculateCalendar = (body: {
  dates: string[];
  employeeIds: number[];
  calendarId: Id;
}) => api("/api/routines/recalculate", { body });

/* ---------- empresas ---------- */
export const companyLogo = (id: Id) =>
  api<Response>(`/api/registrations/companies/${id}/logo`, { raw: true });

/* ---------- parâmetros (assistente simples) ---------- */
export const getSimpleParameter = <T>(id: Id) =>
  api<T>(`/api/registrations/parameters/${id}/simple`);
export const saveSimpleParameter = (id: Id | null | undefined, body: unknown) =>
  api<Saved>(
    id ? `/api/registrations/parameters/${id}/simple` : "/api/registrations/parameters/simple",
    { method: id ? "PUT" : "POST", body },
  );

/* ---------- hora-aula: professores ---------- */
export const classHourTeachers = <T>(classHourId: Id) =>
  api<T>(`/api/registrations/classHours/${classHourId}/teachers`);
export const classHourPersons = <T>() => api<T>("/api/registrations/classHours/persons");
export const linkClasses = (personId: Id, body: unknown) =>
  api<Message>(`/api/persons/${personId}/classes`, { body });
export const unlinkClasses = (
  personId: Id,
  query: { from: string; until: string; classHourId: Id },
) => api<Message>(`/api/persons/${personId}/classes` + qs(query), { method: "DELETE" });

/* ---------- justificativas ---------- */
/** GET /api/justifications: todas as justificativas (de todos os tipos) */
export const listAllJustifications = <T>() => api<T>("/api/justifications");
export const listJustifications = <T>(type: string) => api<T>("/api/justifications/" + type);
export const createJustification = (type: string, description: string) =>
  api<Message & { alreadyExisted?: boolean }>("/api/justifications/" + type, {
    body: { description },
  });
export const updateJustification = (type: string, id: Id, description: string) =>
  api<Message>(`/api/justifications/${type}/${id}`, { method: "PUT", body: { description } });
export const deleteJustification = (type: string, id: Id) =>
  api<Message>(`/api/justifications/${type}/${id}`, { method: "DELETE" });

/* ---------- tabelas do cadastro de pessoa (/api/lookups) ---------- */
export const listLookups = <T>() => api<T>("/api/lookups");
/** POST /api/lookups/<tabela> */
export const createLookup = (type: string, body: { code: number; description: string }) =>
  api(`/api/lookups/${type}`, { body });

/* ---------- tolerâncias (hora extra / atrasos) ---------- */
export const listTolerances = <T>(type: string) => api<T>(`/api/registrations/tolerances/${type}`);
export const saveTolerance = (type: string, body: unknown) =>
  api(`/api/registrations/tolerances/${type}`, { body });
