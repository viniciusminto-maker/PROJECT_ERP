/*
 * What the warehouse screens call: try the network and, without connection, answer from the offline bundle and
 * write to the queue. Dashboard, report and material editing need internet (they call api/warehouse directly).
 */
import { RequestError, isNetworkError } from '@/api/request';
import {
  cancelMovement,
  completeMovement,
  createMovement,
  fetchEmployee,
  fetchInventory,
  fetchMaterials,
  fetchPendingMovements,
  fetchSupport,
  saveInventoryCount,
  searchEmployees,
} from '@/api/warehouse';
import {
  ConfirmationMode,
  QueueItemType,
  type CompleteBody,
  type Completion,
  type EmployeeRecord,
  type Inventory,
  type InventoryCount,
  type Material,
  type MovementBody,
  type SupportData,
  type WarehouseContext,
} from '@/types/warehouse';
import {
  authFrom,
  balance,
  holdingsOf,
  isLocalId,
  localPending,
  newLocalId,
  newOfflineId,
  searchPeople,
} from './warehouse';
import { readBundle, readQueue, saveQueue } from './offlineQueue';

const OFFLINE_LOGIN_NEEDED = 'Sem internet: entre de novo no almoxarifado com internet.';
const INVENTORY_NOTE = 'Inventário pelo app';

export interface Sourced<T> {
  data: T;
  offline: boolean;
}

async function attempt<T>(
  online: () => Promise<T>,
  offline: () => Promise<T>,
): Promise<Sourced<T>> {
  try {
    return { data: await online(), offline: false };
  } catch (error) {
    if (!isNetworkError(error)) throw error;
    return { data: await offline(), offline: true };
  }
}

export const pending = (context: WarehouseContext) =>
  attempt(
    () => fetchPendingMovements(context),
    async () => localPending(await readBundle(context.access), await readQueue()),
  );

export const employees = (context: WarehouseContext, search: string) =>
  attempt(
    () => searchEmployees(context, search),
    async () => searchPeople(await readBundle(context.access), search),
  );

export const employee = (context: WarehouseContext, pk: number) =>
  attempt(
    () => fetchEmployee(context, pk),
    async (): Promise<EmployeeRecord> => {
      const bundle = await readBundle(context.access);
      const person = bundle?.people.find((candidate) => candidate.pk === pk);
      if (!person)
        throw new Error('Colaborador fora do pacote deste aparelho: conecte para atualizar.');
      return {
        employee: person,
        profiles: (bundle?.profiles ?? []).filter((profile) => profile.roleId === person.roleId),
        holdings: holdingsOf(bundle, await readQueue(), pk),
      };
    },
  );

export const materials = (context: WarehouseContext) =>
  attempt(
    () => fetchMaterials(context),
    async (): Promise<Material[]> => (await readBundle(context.access))?.materials ?? [],
  );

export const support = (context: WarehouseContext) =>
  attempt(
    () => fetchSupport(context),
    async (): Promise<SupportData> =>
      (await readBundle(context.access))?.support ?? { warehouses: [], reasons: [] },
  );

export const inventory = (context: WarehouseContext, warehouse: string) =>
  attempt(
    () => fetchInventory(context, warehouse),
    async (): Promise<Inventory> => {
      const bundle = await readBundle(context.access);
      const queue = await readQueue();
      return {
        warehouse,
        items: (bundle?.materials ?? [])
          .filter((material) => material.tracksStock !== false)
          .map((material) => ({
            id: material.id,
            code: material.code,
            description: material.description,
            ca: material.ca,
            quantity: balance(bundle, queue, warehouse, material.id),
          })),
      };
    },
  );

/** balance of a material in a warehouse, with the queue (offline) */
export async function currentBalance(
  context: WarehouseContext,
  warehouse: string,
  materialId: number,
  online?: Material[],
): Promise<number> {
  const material = online?.find((candidate) => candidate.id === materialId);
  if (material?.stockByWarehouse) return material.stockByWarehouse[warehouse] ?? 0;
  return balance(await readBundle(context.access), await readQueue(), warehouse, materialId);
}

/** only saves the request (it stays pending) */
export async function createRequest(
  context: WarehouseContext,
  body: MovementBody,
  name: string,
): Promise<Sourced<string>> {
  return attempt(
    async () => String(await createMovement(context, body)),
    async () => {
      const auth = authFrom(context.access);
      if (!auth) throw new Error(OFFLINE_LOGIN_NEEDED);
      const localId = newLocalId();
      await saveQueue([
        ...(await readQueue()),
        {
          type: QueueItemType.Movement,
          localId,
          body,
          offlineId: newOfflineId(context.deviceToken),
          auth,
          queuedAt: new Date().toISOString(),
          name,
          complete: null,
        },
      ]);
      return localId;
    },
  );
}

/**
 * Completes a delivery/return/disposal (signature and photo or password). `id` = existing movement (server pending
 * or "L..." created on this device); `create` = new movement (created only after the confirmation, like app 2.x).
 * Without network it goes to the queue (with the password already checked locally, never the password itself).
 */
export async function complete(
  context: WarehouseContext,
  target: { id?: string; create?: { body: MovementBody; name: string } },
  body: CompleteBody,
): Promise<Completion> {
  const now = new Date().toISOString();
  const auth = authFrom(context.access);
  const toQueue = async (serverId?: number): Promise<Completion> => {
    if (!auth) throw new Error(OFFLINE_LOGIN_NEEDED);
    const clean: CompleteBody = { ...body };
    if (clean.mode === ConfirmationMode.Password) {
      delete clean.password;
      clean.passwordCheckedOffline = true;
    }
    const queue = await readQueue();
    if (isLocalId(target.id)) {
      const item = queue.find(
        (candidate) => candidate.type === QueueItemType.Movement && candidate.localId === target.id,
      );
      if (!item || item.type !== QueueItemType.Movement)
        throw new Error('Requisição do aparelho não encontrada');
      item.complete = { ...clean, completedAt: now };
    } else if (serverId || target.id)
      queue.push({
        type: QueueItemType.Complete,
        id: serverId ?? Number(target.id),
        body: clean,
        offlineId: newOfflineId(context.deviceToken),
        auth,
        queuedAt: now,
      });
    else if (target.create)
      queue.push({
        type: QueueItemType.Movement,
        localId: newLocalId(),
        body: target.create.body,
        offlineId: newOfflineId(context.deviceToken),
        auth,
        queuedAt: now,
        name: target.create.name,
        complete: { ...clean, completedAt: now },
      });
    await saveQueue(queue);
    return {
      offline: true,
      message: 'Sem internet: guardado no aparelho. Vai para o servidor quando a rede voltar.',
    };
  };
  if (isLocalId(target.id)) return toQueue();
  let id = target.id ? Number(target.id) : undefined;
  let created = false;
  try {
    if (!id && target.create) {
      id = await createMovement(context, target.create.body);
      created = true;
    }
    if (!id) throw new Error('Movimento não informado');
    const answer = await completeMovement(context, id, body);
    return { offline: false, id, ...answer };
  } catch (error) {
    if (isNetworkError(error)) return toQueue(id);
    // created now and the confirmation failed: cancel it so no request is left behind (like app 2.x)
    if (created && id && error instanceof RequestError)
      cancelMovement(context, id, 'Confirmação não concluída no app: ' + error.message).catch(
        () => {},
      );
    throw error;
  }
}

export async function saveInventory(
  context: WarehouseContext,
  warehouse: string,
  items: InventoryCount[],
): Promise<Sourced<string>> {
  const body = { warehouse, items, note: INVENTORY_NOTE };
  return attempt(
    async () => (await saveInventoryCount(context, body)) ?? 'Inventário gravado.',
    async () => {
      const auth = authFrom(context.access);
      if (!auth) throw new Error(OFFLINE_LOGIN_NEEDED);
      await saveQueue([
        ...(await readQueue()),
        {
          type: QueueItemType.Inventory,
          body,
          offlineId: newOfflineId(context.deviceToken),
          auth,
          queuedAt: new Date().toISOString(),
        },
      ]);
      return 'Sem internet: inventário guardado no aparelho.';
    },
  );
}
