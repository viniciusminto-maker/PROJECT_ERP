/* Tipos e regras puras da tela Usuários (testadas em rules.test.ts) */

/** item de GET /api/users (UserDTO) */
export interface ApiUser {
  id: number;
  login: string;
  tenant: string;
  active: boolean;
  master: boolean;
  manageUsers: boolean;
  createdAt?: string | null;
  lastLoginAt?: string | null;
  /** empresas liberadas na base do usuário (vazio = todas) */
  companyIds: number[];
}
/** GET /api/users */
export interface UsersPage {
  items: ApiUser[];
  tenants: Array<{ id: string; label: string }>;
  admin: boolean;
}
/** POST /api/users (201): `password` só quando gerada pela API */
export interface UserCreated {
  id: number;
  login: string;
  password?: string | null;
  typed: boolean;
  companyCount: number;
}
/** POST /api/users/{id}/newPassword: `password` só quando gerada */
export interface NewPasswordResult {
  password?: string | null;
  typed: boolean;
}
/** item de GET /api/registrations/companies (os campos que a tela usa) */
export interface Company {
  id: number;
  code?: number | null;
  legalName?: string | null;
  tradeName?: string | null;
}
export type Edit = {
  id?: number;
  login: string;
  tenant: string;
  companyIds: number[];
  manageUsers: boolean;
  master: boolean;
  password: string;
};

/** nome da empresa para o chip (fantasia, razão social ou código) */
export const companyLabel = (companies: Company[], id: number) => {
  const e = companies.find((x) => x.id === id);
  return e ? e.tradeName || e.legalName || String(e.code) : String(id);
};

/** edição de um usuário existente (senha em branco) */
export const editOf = (u: ApiUser): Edit => ({
  id: u.id,
  login: u.login,
  tenant: u.tenant,
  companyIds: u.companyIds ?? [],
  manageUsers: u.manageUsers,
  master: u.master,
  password: "",
});

/** marca/desmarca uma empresa liberada */
export const toggleCompany = (companyIds: number[], id: number, checked: boolean) =>
  checked ? [...companyIds, id] : companyIds.filter((x) => x !== id);
