/*
 * Sending ONE queued warehouse operation. The queue keeps the operation type and the body in the app types
 * (types/warehouse.ts), never the API JSON: the route, the method and the body of the API are built here, at send
 * time, by api/warehouse. So items queued by an older version (or converted from the 3.1.0 queue) go out on the routes
 * and in the format of the current contract.
 */
import { completeMovement, createMovement, saveInventoryCount } from '../../api/warehouse/index.ts';
import { QueueItemType, type QueueItem, type WarehouseContext } from '../../types/warehouse.ts';

/** sends one queued operation; `persist` saves the queue after the movement got its server id */
export async function sendQueueItem(
  context: WarehouseContext,
  item: QueueItem,
  persist: () => Promise<void>,
): Promise<void> {
  const meta = { offlineId: item.offlineId };
  if (item.type === QueueItemType.Movement) {
    if (!item.serverId) {
      item.serverId = await createMovement(context, item.body, {
        ...meta,
        happenedAt: item.queuedAt,
      });
      await persist();
    }
    if (item.complete) {
      const { completedAt, ...body } = item.complete;
      await completeMovement(context, item.serverId, body, { ...meta, happenedAt: completedAt });
    }
  } else if (item.type === QueueItemType.Complete)
    await completeMovement(context, item.id, item.body, { ...meta, happenedAt: item.queuedAt });
  else await saveInventoryCount(context, item.body, { ...meta, happenedAt: item.queuedAt });
}
