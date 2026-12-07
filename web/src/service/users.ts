/* Usuários do painel (/api/users/*) */
import { api } from "./api";

type Id = number | string;

export const usersService = {
  list: <T>() => api<T>("/api/users"),
  create: <T>(body: unknown) => api<T>("/api/users", { body }),
  update: (id: Id, body: unknown) => api(`/api/users/${id}`, { method: "PUT", body }),
  reactivate: (id: Id) => api(`/api/users/${id}/reactivate`, { body: {} }),
  deactivate: (id: Id) => api(`/api/users/${id}`, { method: "DELETE" }),
  /** senha provisória definida pelo administrador (confirma com a senha dele) */
  newPassword: <T>(id: Id | undefined, body: { myPassword: string; password?: string }) =>
    api<T>(`/api/users/${id}/newPassword`, { body }),
};
