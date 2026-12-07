/*
 * State of the warehouse screen: session (manager by face or portal login), open tab, device queue, sync (sends the
 * queue and downloads the bundle to work offline), term PDF and the "done" notice.
 */
import { useCallback, useMemo, useState } from 'react';
import { router, useLocalSearchParams } from 'expo-router';
import { LoginResultType, panelLogin } from '@/api/auth';
import { isNetworkError, RequestError, RequestErrorType } from '@/api/request';
import { fetchMovementTerm, fetchWarehouseCredential } from '@/api/warehouse';
import { readMeta } from '@/storage/database';
import { MetaKey } from '@/storage/keys';
import { verifyOffline, storeVerifier, VerifierScope } from '@/storage/localPassword';
import {
  downloadBundle,
  sendQueue,
  readFailures,
  readQueue,
  readBundle,
} from '@/services/ppe/offlineQueue';
import {
  openWarehouseSession,
  closeWarehouseSession,
  useWarehouseSession,
} from '@/services/ppe/warehouseSession';
import {
  WarehouseAccessType,
  type Completion,
  type WarehouseAccess,
  type WarehouseContext,
} from '@/types/warehouse';
import { SignInResult } from '@/types/signIn';
import { useApp } from '@/context/AppContext';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';
import type { Pdf } from '@/types/pdf';

export const WarehouseTab = {
  Pending: 'pending',
  Delivery: 'delivery',
  Return: 'return',
  Disposal: 'disposal',
  Inventory: 'inventory',
  Report: 'report',
  Dashboard: 'dashboard',
  Materials: 'materials',
} as const;
export type WarehouseTab = (typeof WarehouseTab)[keyof typeof WarehouseTab];

export const TABS: [WarehouseTab, string][] = [
  [WarehouseTab.Pending, 'Pendentes'],
  [WarehouseTab.Delivery, 'Nova entrega'],
  [WarehouseTab.Return, 'Devolução'],
  [WarehouseTab.Disposal, 'Descarte'],
  [WarehouseTab.Inventory, 'Inventário'],
  [WarehouseTab.Report, 'Apuração'],
  [WarehouseTab.Dashboard, 'Painel'],
  [WarehouseTab.Materials, 'Materiais'],
];

const isTab = (value: unknown): value is WarehouseTab => TABS.some(([tab]) => tab === value);

export function useWarehouse() {
  const { device } = useApp();
  const access = useWarehouseSession();
  const params = useLocalSearchParams<{ tab?: string }>();
  // opened from the PPE menu: goes straight to the chosen function
  const [tab, setTab] = useState<WarehouseTab>(
    isTab(params.tab) ? params.tab : WarehouseTab.Pending,
  );
  const [status, setStatus] = useState<{ queue: number; failures: string[]; offline: boolean }>({
    queue: 0,
    failures: [],
    offline: false,
  });
  const [term, setTerm] = useState<(() => Promise<Pdf>) | null>(null);
  const [success, setSuccess] = useState<{ message: string; id?: number } | null>(null);
  const base = device?.base ?? '';
  const context = useMemo<WarehouseContext | null>(
    () => (access && device ? { base: device.base, deviceToken: device.token, access } : null),
    [access, device],
  );

  const refreshStatus = useCallback(async () => {
    setStatus({
      queue: (await readQueue()).length,
      failures: (await readFailures()).map((failure) => failure.message),
      offline: status.offline,
    });
  }, [status.offline]);

  /** online: sends the queue and downloads the bundle to work offline */
  const sync = useCallback(async () => {
    if (!context || !device) return;
    try {
      await sendQueue(device.base, device.token);
      await downloadBundle(context);
      setStatus((current) => ({ ...current, offline: false }));
    } catch {
      setStatus((current) => ({ ...current, offline: true }));
    }
    refreshStatus();
  }, [context, device, refreshStatus]);

  useDeferredLoad(sync, !!context);

  async function signIn(user: string, password: string, code?: string): Promise<SignInResult> {
    if (!device) return SignInResult.Ok;
    const tenant = (await readMeta<string>(MetaKey.tenant)) ?? '';
    try {
      const result = await panelLogin(base, user, password, code, tenant || undefined);
      if (result.type === LoginResultType.Mfa) return SignInResult.Mfa;
      // keeps the API code (MFA_CODE_INVALID...) so the form decides by it, not by the message text
      if (result.type === LoginResultType.Error)
        throw new RequestError(result.message, RequestErrorType.Http, result.status, {
          code: result.code,
        });
      let credential: string | null = null;
      try {
        const warehouseCredential = await fetchWarehouseCredential(
          base,
          result.token,
          device.token,
        );
        credential = warehouseCredential.credential;
        await storeVerifier(VerifierScope.Warehouse, result.user, password, {
          credential: warehouseCredential.credential,
          expiresAt: warehouseCredential.expiresAt,
        });
      } catch {
        /* no credential: works only online */
      }
      openWarehouseSession({
        type: WarehouseAccessType.Portal,
        login: result.user,
        token: result.token,
        credential,
      });
      return SignInResult.Ok;
    } catch (error) {
      if (!isNetworkError(error)) throw error;
      const verifier = await verifyOffline(VerifierScope.Warehouse, user, password);
      const expires = String(verifier.extra?.expiresAt ?? '');
      if (!verifier.extra?.credential || (expires && new Date(expires) < new Date()))
        throw new Error('A credencial offline venceu (30 dias). Entre de novo com internet.');
      const offlineAccess: WarehouseAccess = {
        type: WarehouseAccessType.Portal,
        login: verifier.login,
        token: null,
        credential: String(verifier.extra.credential),
      };
      if (!(await readBundle(offlineAccess)))
        throw new Error('Sem os dados do almoxarifado neste aparelho. Entre uma vez com internet.');
      openWarehouseSession(offlineAccess);
      return SignInResult.Ok;
    }
  }

  function signOut() {
    closeWarehouseSession(base);
    router.back();
  }

  const completed = (completion: Completion) => {
    setSuccess({
      message: completion.message || (completion.offline ? 'Guardado no aparelho.' : 'Concluído.'),
      id: completion.offline ? undefined : completion.id,
    });
    refreshStatus();
  };

  /** term PDF of a completed movement */
  const openTerm = (id: number) => {
    if (!context) return;
    setTerm(() => async () => ({
      base64: await fetchMovementTerm(context, id),
      name: `termo-${id}.pdf`,
    }));
  };

  return {
    device,
    access,
    context,
    tab,
    setTab,
    status,
    term,
    setTerm,
    openTerm,
    success,
    setSuccess,
    refreshStatus,
    signIn,
    signOut,
    completed,
  };
}
