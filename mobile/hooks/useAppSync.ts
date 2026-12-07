/*
 * App synchronization (kept out of AppProvider): faces, stored punches, HR photos, PPE queue and company/device names.
 * Runs on start, every SYNC_INTERVAL_MS and when the network comes back. One at a time: a caller arriving while a sync
 * is running waits for that one.
 */
import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';
import * as Network from 'expo-network';
import { toast } from '@/components/Toast';
import { checkHealth, fetchDeviceIdentity } from '@/api/auth';
import { RequestError } from '@/api/request';
import type { DeviceSession } from '@/api/session';
import { ME_TIMEOUT_MS, SYNC_HEALTH_TIMEOUT_MS } from '@/constants/timeouts';
import { saveMeta, readMeta } from '@/storage/database';
import { MetaKey } from '@/storage/keys';
import { type Device } from '@/storage/secrets';
import { downloadFaces, sendHrPhotos, sendPending } from '@/services/sync';
import { sendQueue as sendPpeQueue } from '@/services/ppe/offlineQueue';
import { needsFaces } from '@/utils/appState';
import { errorMessage } from '@/utils/errors';
import { HOUR_MS, MINUTE_MS, SECOND_MS } from '@/constants/time';

/** full face download every hour, as in 2.x */
const FACES_VALIDITY_MS = HOUR_MS;
/** everything else (stored punches, server time) every 15 s */
const SYNC_INTERVAL_MS = 15 * SECOND_MS;
/** company/device names are refreshed at most every 10 min (a rename in the panel shows up by itself) */
const NAMES_REFRESH_MS = 10 * MINUTE_MS;
/** after a failed names refresh, try again in 1 min */
const NAMES_RETRY_MS = MINUTE_MS;

interface AppSyncDeps {
  api: DeviceSession | null;
  device: Device | null;
  revoked: boolean;
  setRevoked: (v: boolean) => void;
  reloadPeople: () => Promise<void>;
  peopleCount: RefObject<number>;
  setOnline: (v: boolean) => void;
  setStatusText: (v: string) => void;
  setCompany: (v: string) => void;
  setDeviceName: (v: string) => void;
}

export function useAppSync({
  api,
  device,
  revoked,
  setRevoked,
  reloadPeople,
  peopleCount,
  setOnline,
  setStatusText,
  setCompany,
  setDeviceName,
}: AppSyncDeps) {
  const [syncing, setSyncing] = useState(false);
  const syncingRef = useRef(false);
  /** the sync that is running (callers in the middle wait for it) */
  const inProgress = useRef<Promise<boolean> | null>(null);
  const lastError = useRef('');
  const namesAt = useRef(0);

  const sync = useCallback(
    async (forceFaces = false): Promise<boolean> => {
      if (!api) {
        lastError.current = 'Aparelho não conectado: leia o QR em Mais opções › Este aparelho.';
        return false;
      }
      // one is already running (the automatic one): wait for it instead of reporting no connection
      if (syncingRef.current && inProgress.current) return inProgress.current;
      syncingRef.current = true;
      const task = (async (): Promise<boolean> => {
        setSyncing(true);
        try {
          const ok = await checkHealth(api, SYNC_HEALTH_TIMEOUT_MS);
          setOnline(ok);
          if (!ok) {
            lastError.current =
              'Sem resposta do servidor: confira a internet do celular (o servidor responde em ' +
              (device?.base ?? '') +
              ').';
            setStatusText(`Offline — ${peopleCount.current} pessoa(s) no aparelho`);
            return false;
          }
          if (revoked) {
            // disabled in the panel: check whether it was enabled again; otherwise keep the notice and the punches
            try {
              await fetchDeviceIdentity(api, ME_TIMEOUT_MS);
              setRevoked(false);
            } catch (error) {
              if (error instanceof RequestError && error.revoked) {
                lastError.current =
                  'Aparelho desativado ou QR antigo: gere um QR novo em Dispositivos e leia em Mais opções.';
                return false;
              }
            }
          }
          setStatusText('Online — sincronizando…');
          const facesSyncedAt = (await readMeta<number>(MetaKey.facesSyncedAt)) ?? 0;
          const hrPhotos = await sendHrPhotos(api).catch(() => 0);
          if (
            needsFaces(
              hrPhotos,
              forceFaces,
              peopleCount.current,
              facesSyncedAt,
              Date.now,
              FACES_VALIDITY_MS,
            )
          ) {
            const received = await downloadFaces(api);
            await reloadPeople();
            if (!received)
              lastError.current =
                'O servidor não mandou nenhum rosto para este aparelho (confira em Dispositivos as empresas liberadas).';
          }
          if (Date.now() - namesAt.current > NAMES_REFRESH_MS) {
            namesAt.current = Date.now();
            fetchDeviceIdentity(api, ME_TIMEOUT_MS)
              .then(async ({ companyName, deviceName }) => {
                if (companyName) {
                  setCompany(companyName);
                  await saveMeta(MetaKey.companyName, companyName);
                }
                setDeviceName(deviceName);
                await saveMeta(MetaKey.deviceName, deviceName);
              })
              .catch(() => {
                namesAt.current = Date.now() - NAMES_REFRESH_MS + NAMES_RETRY_MS;
              });
          }
          setStatusText(`Online — ${peopleCount.current} pessoa(s) prontas`);
          const sent = await sendPending(api);
          if (sent > 0) toast(sent + ' ponto(s) enviado(s)');
          if (device) await sendPpeQueue(device.base, device.token).catch(() => {});
          return true;
        } catch (error) {
          // device disabled in the panel: do NOT disconnect (only "Desconectar" does); warn and keep storing punches
          if (error instanceof RequestError && error.revoked) {
            setRevoked(true);
            lastError.current =
              'Aparelho desativado ou QR antigo: os pontos ficam guardados. Gere um QR novo em Dispositivos e leia em Mais opções.';
            return false;
          }
          const statusSuffix =
            error instanceof RequestError && error.status ? ' (erro ' + error.status + ')' : '';
          lastError.current = errorMessage(error) + statusSuffix;
          return false;
        } finally {
          syncingRef.current = false;
          inProgress.current = null;
          setSyncing(false);
        }
      })();
      inProgress.current = task;
      return task;
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [api, device, reloadPeople, revoked],
  );

  useEffect(() => {
    if (!revoked) return;
    const timer = setTimeout(
      () =>
        setStatusText(
          'Aparelho desativado no painel — pontos guardados no celular. Menu › Desconectar e leia um novo QR.',
        ),
      0,
    );
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [revoked, syncing]);

  // online/offline notices as in 2.x; syncs when the network comes back
  const syncRef = useRef(sync);
  useEffect(() => {
    syncRef.current = sync;
  }, [sync]);
  useEffect(() => {
    if (!device) return;
    let wasOnline: boolean | null = null;
    const subscription = Network.addNetworkStateListener((state) => {
      const online = !!state.isConnected && state.isInternetReachable !== false;
      if (wasOnline !== null && online !== wasOnline) {
        if (online) {
          toast('Online');
          syncRef.current().catch(() => {});
        } else {
          toast('Offline — os pontos ficam no aparelho', 'warn');
          setOnline(false);
          setStatusText('Offline — modo local');
        }
      }
      wasOnline = online;
    });
    return () => subscription.remove();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [device]);

  // sync on start and every SYNC_INTERVAL_MS (punches stored offline leave as soon as the network is back)
  useEffect(() => {
    if (!api) return;
    const first = setTimeout(() => syncRef.current(), 0);
    const interval = setInterval(() => syncRef.current(), SYNC_INTERVAL_MS);
    return () => {
      clearTimeout(first);
      clearInterval(interval);
    };
  }, [api]);

  return { sync, syncing, lastError };
}
