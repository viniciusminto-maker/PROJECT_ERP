/* usuário logado, como vem de /api/auth/me */
export interface User {
  username: string;
  tenant: string;
  companyName: string;
  master: boolean;
  manageUsers: boolean;
  passwordExpired: boolean;
  /** empresas que o usuário vê (null = todas) */
  companyIds: number[] | null;
  /** bases que o master alcança (ausente para os outros) */
  tenants?: Array<{ id: string; label: string }>;
  /** master sem o autenticador com MFA_MASTER=1: só pode cadastrá-lo */
  mfaPending?: boolean;
}

/** GET /api/auth/mfa */
export interface MfaStatus {
  enabled?: boolean;
  required?: boolean;
}
