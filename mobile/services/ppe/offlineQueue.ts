/* Warehouse offline bundle and queue, kept in the encrypted local database (offline rules in warehouse.ts). */
import { RequestError, isNetworkError } from '@/api/request';
import { fetchBundle } from '@/api/warehouse';
import { sendQueueItem } from '@/services/ppe/queueSend';
import { deleteMeta, readMeta, saveMeta } from '@/storage/database';
import { errorMessage } from '@/utils/errors';
import { MetaKey } from '@/storage/keys';
import type { MetaStore } from '@/storage/legacyPpe';
import {
  LegacyWarehouseKey,
  bundleFromLegacy,
  bundleWithCurrentCodes,
  failuresFromLegacy,
  queueFromLegacy,
  readWithLegacyKeepingUnknown,
} from '@/storage/legacyWarehouse';
import {
  QueueItemType,
  WarehouseAccessType,
  type Bundle,
  type QueueAuth,
  type QueueFailure,
  type QueueItem,
  type WarehouseAccess,
  type WarehouseContext,
} from '@/types/warehouse';
import {
  HTTP_CONFLICT,
  HTTP_NOT_FOUND,
  HTTP_SERVER_ERROR,
  HTTP_UNAUTHORIZED,
} from '@/constants/http';

/** a 5xx answer is retried this many times before the operation is given up */
const SERVER_ERROR_RETRIES = 5;
/** failures kept for the warning on the warehouse screen */
const FAILURES_KEPT = 20;

const metaStore: MetaStore = { read: readMeta, save: saveMeta, remove: deleteMeta };

const bundleKeys = (access: WarehouseAccess) =>
  access.type === WarehouseAccessType.Manager
    ? { key: MetaKey.ppeManagerBundle, legacyKey: LegacyWarehouseKey.managerBundle }
    : {
        key: MetaKey.ppeUserBundle(access.login),
        legacyKey: LegacyWarehouseKey.userBundle(access.login),
      };

/**
 * The bundle is re-downloaded on every sync, but it is also what lets a portal user sign in offline (useWarehouse):
 * so a bundle saved with the old Portuguese status codes is converted in place instead of being dropped by a key bump.
 */
export async function readBundle(access: WarehouseAccess): Promise<Bundle | null> {
  const { key, legacyKey } = bundleKeys(access);
  const bundle = await readWithLegacyKeepingUnknown(metaStore, key, legacyKey, bundleFromLegacy);
  const current = bundle && bundleWithCurrentCodes(bundle);
  if (!current) return bundle;
  await saveMeta(key, current);
  return current;
}

export const readQueue = async (): Promise<QueueItem[]> =>
  (await readWithLegacyKeepingUnknown(
    metaStore,
    MetaKey.ppeQueue,
    LegacyWarehouseKey.queue,
    queueFromLegacy,
  )) ?? [];

export const saveQueue = (queue: QueueItem[]) => saveMeta(MetaKey.ppeQueue, queue);

export const readFailures = async (): Promise<QueueFailure[]> =>
  (await readWithLegacyKeepingUnknown(
    metaStore,
    MetaKey.ppeFailures,
    LegacyWarehouseKey.failures,
    failuresFromLegacy,
  )) ?? [];

export async function downloadBundle(context: WarehouseContext): Promise<void> {
  const { key } = bundleKeys(context.access);
  await saveMeta(key, await fetchBundle(context));
}

/* ---------------- sending the queue ---------------- */

export interface SendResult {
  sent: number;
  rejected: number;
}

/** sends the queue in order; stops at the first network error. Final refusals go to the failures (without photos). */
export async function sendQueue(base: string, deviceToken: string): Promise<SendResult> {
  let queue = await readQueue();
  const failures = await readFailures();
  let sent = 0;
  let rejected = 0;
  const contextFor = (auth: QueueAuth): WarehouseContext => ({
    base,
    deviceToken,
    access:
      auth.type === WarehouseAccessType.Manager
        ? { type: WarehouseAccessType.Manager, pk: auth.pk, name: '' }
        : {
            type: WarehouseAccessType.Portal,
            login: auth.login,
            token: null,
            credential: auth.credential,
          },
  });
  while (queue.length) {
    const item = queue[0]!;
    try {
      await sendQueueItem(contextFor(item.auth), item, () => saveQueue(queue));
      queue = queue.slice(1);
      sent++;
    } catch (error) {
      if (isNetworkError(error)) break;
      const status = error instanceof RequestError ? (error.status ?? 0) : 0;
      // expired warehouse credential: wait for the next online login
      if (status === HTTP_UNAUTHORIZED && item.auth.type === WarehouseAccessType.Portal) break;
      if (status >= HTTP_SERVER_ERROR && (item.attempts ?? 0) < SERVER_ERROR_RETRIES) {
        item.attempts = (item.attempts ?? 0) + 1;
        await saveQueue(queue);
        break;
      }
      const alreadyOnServer =
        item.type === QueueItemType.Complete ||
        (item.type === QueueItemType.Movement && !!item.serverId);
      // (a movement already completed/cancelled on the site answers 422 with the server's own message)
      const reason =
        (status === HTTP_NOT_FOUND || status === HTTP_CONFLICT) && alreadyOnServer
          ? 'A requisição foi apagada ou cancelada no site.'
          : errorMessage(error);
      failures.unshift({ message: reason, at: new Date().toISOString() });
      queue = queue.slice(1);
      rejected++;
    }
  }
  await saveQueue(queue);
  await saveMeta(MetaKey.ppeFailures, failures.slice(0, FAILURES_KEPT));
  return { sent, rejected };
}
