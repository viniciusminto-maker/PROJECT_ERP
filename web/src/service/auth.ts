/* Sessão e conta (/api/auth/*): as telas e o useSession chamam estas funções */
import { api } from "./api";
import type { MfaStatus, User } from "../model/user";

type Message = { message?: string };

export const me = () => api<User>("/api/auth/me");
export const mfaStatus = () => api<MfaStatus>("/api/auth/mfa");
export const login = (body: { username: string; password: string; code?: string }) =>
  api("/api/auth/login", { body });
export const logout = () => api("/api/auth/logout", { body: {} });
export const switchTenant = (tenant: string) => api("/api/auth/switchTenant", { body: { tenant } });
export const changePassword = (currentPassword: string, newPassword: string) =>
  api<Message>("/api/auth/changePassword", { body: { currentPassword, newPassword } });
export const disableMfa = (password: string, code: string) =>
  api<Message>("/api/auth/mfa/disable", { body: { password, code } });
export const startMfa = (password: string) =>
  api<{ uri: string; secret: string }>("/api/auth/mfa/start", { body: { password } });
export const activateMfa = (code: string) =>
  api<Message>("/api/auth/mfa/activate", { body: { code } });
