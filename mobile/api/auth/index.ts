/*
 * Auth: panel login (site users: admin password, warehouse portal), logout, the identity of the paired device and the
 * server health (which also carries the server clock).
 */
import { AuthKind, request, requestRaw } from '../request.ts';
import { deviceRequest, type DeviceSession } from '../session.ts';
import { syncClock } from '../../utils/clock.ts';
import {
  HEALTH_OK,
  deviceInfoOf,
  loginFromApi,
  loginToApi,
  type DeviceIdentity,
  type HealthApi,
  type LoginAnswer,
  type LoginApi,
  type LoginCredentials,
  type MeApi,
} from './mapper.ts';
import { HTTP_UNAUTHORIZED } from '../../constants/http.ts';

export type { DeviceIdentity, LoginAnswer, LoginCredentials } from './mapper.ts';
export { isMfaCode } from './mapper.ts';

const routesAPI = {
  login: '/api/auth/login',
  logout: '/api/auth/logout',
  me: '/api/auth/me',
  health: '/api/health',
};

/** one login attempt; throws RequestError (network) only when the server cannot be reached */
export async function login(
  base: string,
  credentials: LoginCredentials,
  timeoutMs: number | null = null,
): Promise<LoginAnswer> {
  const answer = await requestRaw({
    base,
    path: routesAPI.login,
    method: 'POST',
    body: loginToApi(credentials),
    timeoutMs,
  });
  return loginFromApi(answer.status, answer.ok, answer.data as LoginApi);
}

/** ends a panel session without waiting (answers 204) */
export function logout(base: string, token: string | null | undefined): void {
  if (token)
    request({
      base,
      path: routesAPI.logout,
      method: 'POST',
      timeoutMs: null,
      auth: { kind: AuthKind.Bearer, token },
    }).catch(() => {});
}

export const LoginResultType = { Ok: 'ok', Mfa: 'mfa', Error: 'error' } as const;
export type LoginResultType = (typeof LoginResultType)[keyof typeof LoginResultType];

export type LoginResult =
  | { type: typeof LoginResultType.Ok; token: string; user: string; tenant?: string }
  | { type: typeof LoginResultType.Mfa }
  | {
      type: typeof LoginResultType.Error;
      message: string;
      /** HTTP status of the refusal (null when refused by the app, e.g. user of another base) */
      status: number | null;
      /** API error code ('' when absent) */
      code: string;
    };

/**
 * Login of a site user (warehouse portal): short Bearer session, ended on sign out. Checks the second factor (MFA) and
 * that the user belongs to the SAME base as the device. Throws a network RequestError so the caller can fall back to
 * the offline password check (storage/localPassword.ts).
 */
export async function panelLogin(
  base: string,
  user: string,
  password: string,
  code?: string,
  deviceTenant?: string,
): Promise<LoginResult> {
  const answer = await login(base, {
    user: user.trim(),
    password,
    tenantHint: deviceTenant,
    code: code?.trim(),
  });
  if (answer.status === HTTP_UNAUTHORIZED && answer.mfaRequired && !code)
    return { type: LoginResultType.Mfa };
  if (!answer.ok || !answer.token)
    return {
      type: LoginResultType.Error,
      message: answer.error || 'Usuário ou senha inválidos',
      status: answer.status,
      code: answer.code,
    };
  if (deviceTenant && answer.tenant && answer.tenant !== deviceTenant) {
    logout(base, answer.token);
    return {
      type: LoginResultType.Error,
      message: `Este usuário é de outra base (${answer.companyName || answer.tenant}).`,
      status: null,
      code: '',
    };
  }
  return {
    type: LoginResultType.Ok,
    token: answer.token,
    user: answer.user || user.trim(),
    tenant: answer.tenant,
  };
}

/** who the paired device is (company and device names); throws RequestError (revoked = device deactivated) */
export async function fetchDeviceIdentity(
  session: DeviceSession,
  timeoutMs: number,
): Promise<DeviceIdentity> {
  return deviceInfoOf(await deviceRequest<MeApi>(session, 'GET', routesAPI.me, { timeoutMs }));
}

/** server up? The answer also carries the server time ("timestamp", ms), which sets the punch clock */
export async function checkHealth(session: DeviceSession, timeoutMs: number): Promise<boolean> {
  const sentAt = Date.now();
  try {
    const answer = await request<HealthApi>({
      base: session.base,
      path: routesAPI.health,
      timeoutMs,
    });
    if (typeof answer.timestamp === 'number')
      session.onClockSync?.(syncClock(answer.timestamp, sentAt, Date.now()));
    return answer.status === HEALTH_OK;
  } catch {
    return false;
  }
}
