/*
 * Warehouse / PPE offline rules (pure, tested with `node --test`): who queued an operation, offline ids, and the
 * stock / holdings / pending list seen offline (bundle + operations still in the queue).
 */
import {
  MovementStatus,
  MovementType,
  QueueItemType,
  WarehouseAccessType,
  type Bundle,
  type Holding,
  type MovementSummary,
  type PpePerson,
  type QueueAuth,
  type QueueItem,
  type Reason,
  type WarehouseAccess,
} from '../../types/warehouse.ts';

/** label of a delivery created on this device (pending list) */
const LOCAL_MOVEMENT_CODE = 'no aparelho';
/** people search needs at least this many characters and returns at most this many people */
const PEOPLE_SEARCH_MIN_CHARS = 2;
const PEOPLE_SEARCH_LIMIT = 40;
/** prefix of the local id of a movement created offline */
export const LOCAL_ID_PREFIX = 'L';

export function authFrom(access: WarehouseAccess): QueueAuth | null {
  if (access.type === WarehouseAccessType.Manager)
    return { type: WarehouseAccessType.Manager, pk: access.pk };
  return access.credential
    ? { type: WarehouseAccessType.Portal, credential: access.credential, login: access.login }
    : null;
}

export function newOfflineId(deviceToken: string): string {
  return (
    'off-' +
    deviceToken.slice(0, 8) +
    '-' +
    Date.now().toString(36) +
    Math.random().toString(36).slice(2, 7)
  );
}

export const newLocalId = () => LOCAL_ID_PREFIX + Date.now().toString(36);
export const isLocalId = (id: string | undefined) => !!id?.startsWith(LOCAL_ID_PREFIX);

type MovementQueueItem = Extract<QueueItem, { type: typeof QueueItemType.Movement }>;
const isMovement = (item: QueueItem): item is MovementQueueItem =>
  item.type === QueueItemType.Movement;

/** stock and holdings changes of the movements still in the queue (so the screen never shows stale numbers offline) */
export function adjustments(
  queue: QueueItem[],
  reasons: Reason[],
): { stock: Map<string, number>; holdings: Map<string, number> } {
  const stock = new Map<string, number>();
  const holdings = new Map<string, number>();
  const add = (map: Map<string, number>, key: string, value: number) =>
    map.set(key, (map.get(key) ?? 0) + value);
  for (const item of queue) {
    if (!isMovement(item) || !item.complete) continue;
    const { body } = item;
    for (const line of body.items) {
      const stockKey = `${body.warehouse}:${line.materialId}`;
      const holdingKey = `${body.personId}:${line.materialId}`;
      if (body.type === MovementType.Delivery) {
        add(stock, stockKey, -line.quantity);
        add(holdings, holdingKey, line.quantity);
      } else if (body.type === MovementType.Disposal) add(stock, stockKey, -line.quantity);
      else {
        add(holdings, holdingKey, -line.quantity);
        const reason = reasons.find((candidate) => candidate.id === line.reasonId);
        if (!reason || reason.returnsToStock !== false) add(stock, stockKey, line.quantity);
      }
    }
  }
  return { stock, holdings };
}

/** balance of a material in a warehouse (bundle + queue) */
export function balance(
  bundle: Bundle | null,
  queue: QueueItem[],
  warehouse: string,
  materialId: number,
): number {
  const base =
    bundle?.stock.find((entry) => entry.warehouse === warehouse && entry.materialId === materialId)
      ?.quantity ??
    bundle?.materials.find((material) => material.id === materialId)?.stockByWarehouse?.[
      warehouse
    ] ??
    0;
  return (
    base +
    (adjustments(queue, bundle?.support.reasons ?? []).stock.get(`${warehouse}:${materialId}`) ?? 0)
  );
}

/** holdings of one person (bundle + queue) */
export function holdingsOf(bundle: Bundle | null, queue: QueueItem[], person: number): Holding[] {
  const pending = adjustments(queue, bundle?.support.reasons ?? []).holdings;
  const byMaterial = new Map<number, Holding>();
  for (const holding of bundle?.holdings ?? [])
    if (holding.personId === person) byMaterial.set(holding.materialId, { ...holding });
  for (const [key, change] of pending) {
    const [personId, materialId] = key.split(':').map(Number);
    if (personId !== person || materialId == null) continue;
    const current = byMaterial.get(materialId) ?? { personId: person, materialId, balance: 0 };
    byMaterial.set(materialId, { ...current, balance: current.balance + change });
  }
  return [...byMaterial.values()]
    .filter((holding) => holding.balance > 0)
    .map((holding) => ({
      ...holding,
      description:
        holding.description ??
        bundle?.materials.find((material) => material.id === holding.materialId)?.description,
    }));
}

/** pending of the bundle minus the ones completed in the queue, plus the deliveries created on this device */
export function localPending(bundle: Bundle | null, queue: QueueItem[]): MovementSummary[] {
  const completed = new Set(
    queue.flatMap((item) => (item.type === QueueItemType.Complete ? [item.id] : [])),
  );
  const fromBundle = (bundle?.pending ?? []).filter(
    (movement) => !completed.has(Number(movement.id)),
  );
  const created = queue
    .filter(
      (item): item is MovementQueueItem =>
        isMovement(item) && !item.complete && item.body.type === MovementType.Delivery,
    )
    .map(
      (item): MovementSummary => ({
        id: item.localId,
        code: LOCAL_MOVEMENT_CODE,
        type: MovementType.Delivery,
        status: MovementStatus.Pending,
        personId: item.body.personId,
        name: item.name,
        warehouse: item.body.warehouse,
        createdAt: item.queuedAt,
        items: item.body.items
          .map(
            (line) =>
              `${line.quantity}x ${bundle?.materials.find((material) => material.id === line.materialId)?.description ?? line.materialId}`,
          )
          .join(', '),
      }),
    );
  return [...fromBundle, ...created];
}

const withoutAccents = (text: string) => text.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();

export function searchPeople(bundle: Bundle | null, search: string): PpePerson[] {
  const term = withoutAccents(search.trim());
  if (term.length < PEOPLE_SEARCH_MIN_CHARS) return [];
  return (bundle?.people ?? [])
    .filter(
      (person) =>
        withoutAccents(person.name).includes(term) || String(person.badge ?? '') === search.trim(),
    )
    .slice(0, PEOPLE_SEARCH_LIMIT);
}
