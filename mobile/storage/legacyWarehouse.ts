/*
 * Warehouse queue, failures and offline bundle written by app 3.1.0 (epi:fila, epi:falhas, epi:pacote:*), converted
 * when they are read for the first time. The converted copy is saved under the new key before the old key is
 * deleted. The queue is converted only when every item is understood; otherwise the old key stays untouched, so no
 * pending operation is ever lost.
 */
import {
  bundleFromLegacyApi,
  listedMovementTypeFromLegacy,
  movementStatusFromLegacy,
  movementTypeFromLegacy,
} from './legacyApi.ts';
import {
  ConfirmationMode,
  MovementType,
  QueueItemType,
  WarehouseAccessType,
  type Bundle,
  type CompleteBody,
  type MovementBody,
  type QueueAuth,
  type QueueFailure,
  type QueueItem,
} from '../types/warehouse.ts';
import type { MetaStore } from './legacyPpe.ts';
import { isObject } from '../utils/object.ts';

export const LegacyWarehouseKey = {
  queue: 'epi:fila',
  failures: 'epi:falhas',
  managerBundle: 'epi:pacote:g',
  userBundle: (login: string) => 'epi:pacote:u:' + login.toLowerCase(),
} as const;

const LEGACY_MANAGER = 'g';
const LEGACY_PORTAL = 'c';
const LegacyItemType = { Movement: 'mov', Complete: 'concluir', Inventory: 'inv' } as const;

function authFromLegacy(old: unknown): QueueAuth | null {
  if (!isObject(old)) return null;
  if (old.tipo === LEGACY_MANAGER && old.pk != null)
    return { type: WarehouseAccessType.Manager, pk: String(old.pk) };
  if (old.tipo === LEGACY_PORTAL && typeof old.cred === 'string')
    return {
      type: WarehouseAccessType.Portal,
      credential: old.cred,
      login: String(old.login ?? ''),
    };
  return null;
}

const isMovementType = (value: unknown): value is MovementType =>
  (Object.values(MovementType) as unknown[]).includes(value);

function movementBodyFromLegacy(old: unknown): MovementBody | null {
  if (!isObject(old) || !Array.isArray(old.itens)) return null;
  const type = movementTypeFromLegacy(typeof old.tipo === 'string' ? old.tipo : undefined);
  if (!isMovementType(type)) return null;
  return {
    type,
    personId: Number(old.pessoa),
    warehouse: String(old.almox ?? ''),
    items: old.itens.filter(isObject).map((item) => ({
      materialId: Number(item.materialId),
      quantity: Number(item.quantidade),
      ...(item.motivoId != null ? { reasonId: Number(item.motivoId) } : {}),
    })),
  };
}

function completeBodyFromLegacy(old: unknown): CompleteBody | null {
  if (!isObject(old) || typeof old.assinatura !== 'string') return null;
  const body: CompleteBody = { signature: old.assinatura };
  if (typeof old.foto === 'string') body.photo = old.foto;
  if (Array.isArray(old.descritor) || old.descritor === null)
    body.descriptor = old.descritor as number[] | null;
  if (typeof old.fotoItem === 'string') body.itemPhoto = old.fotoItem;
  if (typeof old.almox === 'string') body.warehouse = old.almox;
  if (old.modo === 'senha') body.mode = ConfirmationMode.Password;
  if (typeof old.senhaOffline === 'boolean') body.passwordCheckedOffline = old.senhaOffline;
  return body;
}

/** one 3.1.0 queue item -> QueueItem (null = not understood) */
export function queueItemFromLegacy(old: unknown): QueueItem | null {
  if (!isObject(old) || typeof old.offlineId !== 'string') return null;
  const auth = authFromLegacy(old.auth);
  if (!auth) return null;
  const base = {
    offlineId: old.offlineId,
    auth,
    queuedAt: String(old.quando ?? ''),
    ...(typeof old.tentativas === 'number' ? { attempts: old.tentativas } : {}),
  };
  if (old.tipo === LegacyItemType.Movement) {
    const body = movementBodyFromLegacy(old.corpo);
    if (!body || typeof old.localId !== 'string') return null;
    let complete: (CompleteBody & { completedAt: string }) | null = null;
    if (old.concluir != null) {
      const completeBody = completeBodyFromLegacy(old.concluir);
      if (!completeBody || !isObject(old.concluir)) return null;
      complete = { ...completeBody, completedAt: String(old.concluir.quando ?? base.queuedAt) };
    }
    return {
      ...base,
      type: QueueItemType.Movement,
      localId: old.localId,
      body,
      name: String(old.nome ?? ''),
      complete,
      ...(typeof old.serverId === 'number' ? { serverId: old.serverId } : {}),
    };
  }
  if (old.tipo === LegacyItemType.Complete) {
    const body = completeBodyFromLegacy(old.corpo);
    if (!body || old.id == null) return null;
    return { ...base, type: QueueItemType.Complete, id: Number(old.id), body };
  }
  if (old.tipo === LegacyItemType.Inventory) {
    if (!isObject(old.corpo) || !Array.isArray(old.corpo.itens)) return null;
    return {
      ...base,
      type: QueueItemType.Inventory,
      body: {
        warehouse: String(old.corpo.almox ?? ''),
        items: old.corpo.itens.filter(isObject).map((item) => ({
          materialId: Number(item.materialId),
          counted: Number(item.contado),
        })),
        note: String(old.corpo.obs ?? ''),
      },
    };
  }
  return null;
}

/** whole 3.1.0 queue (null = some item not understood: the old key is kept) */
export function queueFromLegacy(old: unknown): QueueItem[] | null {
  if (!Array.isArray(old)) return null;
  const items = old.map(queueItemFromLegacy);
  return items.every((item): item is QueueItem => item !== null) ? items : null;
}

export function failuresFromLegacy(old: unknown): QueueFailure[] | null {
  if (!Array.isArray(old)) return null;
  return old
    .filter(isObject)
    .map((failure) => ({ message: String(failure.msg ?? ''), at: String(failure.quando ?? '') }));
}

export function bundleFromLegacy(old: unknown): Bundle | null {
  if (!isObject(old)) return null;
  try {
    return bundleFromLegacyApi(old);
  } catch {
    return null;
  }
}

/**
 * Bundle saved by the app 3.x versions that kept the pending movements with the status (PENDENTE, EM_TRANSITO,
 * CONCLUIDO, CANCELADO) and the transport type (TRANSPORTE) as screen text: the same bundle with the app values;
 * null when it is already in the current format (nothing to save).
 */
export function bundleWithCurrentCodes(bundle: Bundle): Bundle | null {
  let changed = false;
  const pending = (bundle.pending ?? []).map((movement) => {
    const status = movementStatusFromLegacy(movement.status);
    const type = listedMovementTypeFromLegacy(movement.type);
    if (status === movement.status && type === movement.type) return movement;
    changed = true;
    return { ...movement, status, type };
  });
  return changed ? { ...bundle, pending } : null;
}

/** reads `key`; when empty converts `legacyKey`, saves it under `key` and only then deletes the legacy key.
 * Unlike readWithLegacy, an old value that cannot be converted is kept (pending data must never be dropped). */
export async function readWithLegacyKeepingUnknown<T>(
  store: MetaStore,
  key: string,
  legacyKey: string,
  convert: (old: unknown) => T | null,
): Promise<T | null> {
  const current = await store.read<T>(key);
  if (current !== null) return current;
  const old = await store.read<unknown>(legacyKey);
  if (old === null) return null;
  const converted = convert(old);
  if (converted === null) return null;
  await store.save(key, converted);
  await store.remove(legacyKey);
  return converted;
}
