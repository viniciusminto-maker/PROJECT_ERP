/* Cadastro de pessoa (/api/persons/*): ficha, foto, jornada, situações, mensagens do app, aulas, cerca virtual e as
   marcações que gravam na hora (gestor de pessoas e gestor de materiais/EPI) */
import { api, qs } from "./api";

export interface ManagerFlag {
  manager: boolean;
  message?: string;
}
type Message = { message?: string };
type Alerts = { message?: string; alerts?: string[] };
type Id = number | string;
type Method = "POST" | "PUT" | "DELETE";

/** GET /api/persons/{id}/peopleManager */
export const getPeopleManager = (pk: number) =>
  api<ManagerFlag>(`/api/persons/${pk}/peopleManager`);

/** PUT /api/persons/{id}/peopleManager */
export const setPeopleManager = (pk: number, manager: boolean) =>
  api<ManagerFlag>(`/api/persons/${pk}/peopleManager`, { method: "PUT", body: { manager } });

/** GET /api/ppe/managers/{id} */
export const getPpeManager = (pk: number) => api<ManagerFlag>("/api/ppe/managers/" + pk);

/** POST /api/ppe/managers/{id} */
export const setPpeManager = (pk: number, manager: boolean) =>
  api<ManagerFlag>("/api/ppe/managers/" + pk, { method: "POST", body: { manager } });

export const personsService = {
  /* ---------- lista e ficha ---------- */
  /** GET /api/persons (lista paginada com filtros) */
  list: <T>(query: Record<string, string | number | boolean | null | undefined>) =>
    api<T>("/api/persons" + qs(query)),
  get: <T>(pk: Id) => api<T>(`/api/persons/${pk}`),
  /** próximo crachá livre e valores mais usados (cadastro novo) */
  suggestions: <T>() => api<T>("/api/persons/suggestions"),
  /** outras pessoas com o mesmo CPF */
  cpfLinks: <T>(cpf: string, personId: Id) =>
    api<T>("/api/persons/cpfLinks" + qs({ cpf, personId })),
  /** PUT /api/persons/{id} com id; POST /api/persons sem id */
  save: (pk: Id | null | undefined, body: unknown) =>
    api<{ id: number; warning?: string | null }>(pk ? `/api/persons/${pk}` : "/api/persons", {
      method: pk ? "PUT" : "POST",
      body,
    }),

  /* ---------- foto (rosto) ---------- */
  /** foto cadastrada (Response cru); `w` = largura pedida */
  image: (pk: Id, w: number) =>
    api<Response>(`/api/persons/${pk}/image` + qs({ w }), { raw: true }),
  removeFace: (pk: Id) => api(`/api/persons/${pk}/face`, { method: "DELETE" }),
  saveFace: (pk: Id, body: { imageBase64: string; descriptors?: number[][]; force?: boolean }) =>
    api(`/api/persons/${pk}/face`, { body }),

  /* ---------- jornada (vigências) ---------- */
  workday: <T>(pk: Id) => api<T>(`/api/persons/${pk}/workday`),
  /** troca a jornada a partir de uma data (PUT /api/persons/{id}/workday) */
  setWorkday: (pk: Id, body: unknown) =>
    api<Alerts>(`/api/persons/${pk}/workday`, { method: "PUT", body }),
  /** inclui (sem validityId), altera ou exclui uma vigência; `confirm` = o usuário aceitou a prévia (409) */
  sendWorkday: (
    pk: Id,
    validityId: Id | null | undefined,
    method: Method,
    body: Record<string, unknown> | undefined,
    confirm = false,
  ) => {
    const url =
      validityId != null
        ? `/api/persons/${pk}/workday/${validityId}`
        : `/api/persons/${pk}/workday`;
    if (!confirm) return api<Message>(url, { method, body });
    return method === "DELETE"
      ? api<Message>(url + "?confirm=true", { method })
      : api<Message>(url, { method, body: { ...body, confirm: true } });
  },

  /* ---------- situações (afastamentos, férias, desligamento) ---------- */
  situations: <T>(pk: Id) => api<T>(`/api/persons/${pk}/situations`),
  /** PUT com id; POST sem id */
  saveSituation: (pk: Id, id: Id | null | undefined, body: unknown) =>
    api<Alerts>(id ? `/api/persons/${pk}/situations/${id}` : `/api/persons/${pk}/situations`, {
      method: id ? "PUT" : "POST",
      body,
    }),
  removeSituation: (pk: Id, id: Id) =>
    api<Alerts>(`/api/persons/${pk}/situations/${id}`, { method: "DELETE" }),

  /* ---------- mensagens do app ---------- */
  messages: <T>(pk: Id) => api<T>(`/api/persons/${pk}/messages`),
  addMessage: <T>(pk: Id, body: unknown) => api<T>(`/api/persons/${pk}/messages`, { body }),
  deactivateMessage: (id: Id) => api(`/api/persons/messages/${id}`, { method: "DELETE" }),

  /* ---------- aulas do professor ---------- */
  classes: <T>(pk: Id, from: string, until: string) =>
    api<T>(`/api/persons/${pk}/classes` + qs({ from, until })),
  launchClasses: (pk: Id, body: unknown) =>
    api<{ launched?: number; replaced?: number; message?: string }>(`/api/persons/${pk}/classes`, {
      body,
    }),
  /** tira uma aula ({ id }) ou as aulas de um período ({ from, until }) */
  removeClasses: (pk: Id, query: { id: Id } | { from: string; until: string }) =>
    api<Message>(`/api/persons/${pk}/classes` + qs(query), { method: "DELETE" }),

  /* ---------- cerca virtual ---------- */
  geofence: <T>(pk: Id) => api<T>(`/api/persons/${pk}/geofence`),
  saveGeofence: <T>(pk: Id, body: unknown) => api<T>(`/api/persons/${pk}/geofence`, { body }),
  deactivateGeofence: (pk: Id, id: Id) =>
    api(`/api/persons/${pk}/geofence` + qs({ id }), { method: "DELETE" }),
};
