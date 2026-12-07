import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  LegacyWarehouseKey,
  bundleFromLegacy,
  bundleWithCurrentCodes,
  failuresFromLegacy,
  queueFromLegacy,
  readWithLegacyKeepingUnknown,
} from './legacyWarehouse.ts';
import type { MetaStore } from './legacyPpe.ts';
import { completeBodyToApi, movementBodyToApi } from '../api/warehouse/mapper.ts';
import {
  ListedMovementType,
  MovementStatus,
  MovementType,
  QueueItemType,
  WarehouseAccessType,
  type Bundle,
} from '../types/warehouse.ts';

/** queue exactly as app 3.1.0 wrote it under "epi:fila" */
const legacyQueue = [
  {
    tipo: 'mov',
    localId: 'La',
    corpo: {
      tipo: 'ENTREGA',
      pessoa: 7,
      almox: '1',
      itens: [{ materialId: 1, quantidade: 2 }],
    },
    offlineId: 'o1',
    auth: { tipo: 'g', pk: '3' },
    quando: '2026-11-10T10:00:00Z',
    nome: 'Ana',
    concluir: { assinatura: 'png', foto: 'f', descritor: [0.1], quando: '2026-11-10T10:05:00Z' },
    serverId: 99,
    tentativas: 2,
  },
  {
    tipo: 'concluir',
    id: 50,
    corpo: { assinatura: 'png', modo: 'senha', senhaOffline: true, almox: '2' },
    offlineId: 'o2',
    auth: { tipo: 'c', cred: 'cred-1', login: 'maria' },
    quando: 'q2',
  },
  {
    tipo: 'inv',
    corpo: { almox: '1', itens: [{ materialId: 4, contado: 3.5 }], obs: 'Inventário pelo app' },
    offlineId: 'o3',
    auth: { tipo: 'g', pk: '3' },
    quando: 'q3',
  },
];

const memoryStore = (initial: Record<string, unknown>) => {
  const data = new Map(Object.entries(initial));
  const store: MetaStore = {
    read: async <T>(key: string) => (data.has(key) ? (data.get(key) as T) : null),
    save: async (key, value) => void data.set(key, value),
    remove: async (key) => void data.delete(key),
  };
  return { data, store };
};

test('3.1.0 queue items are converted to English, keeping every field', () => {
  const queue = queueFromLegacy(legacyQueue);
  assert.ok(queue);
  assert.deepEqual(queue[0], {
    offlineId: 'o1',
    auth: { type: WarehouseAccessType.Manager, pk: '3' },
    queuedAt: '2026-11-10T10:00:00Z',
    attempts: 2,
    type: QueueItemType.Movement,
    localId: 'La',
    body: {
      type: MovementType.Delivery,
      personId: 7,
      warehouse: '1',
      items: [{ materialId: 1, quantity: 2 }],
    },
    name: 'Ana',
    complete: {
      signature: 'png',
      photo: 'f',
      descriptor: [0.1],
      completedAt: '2026-11-10T10:05:00Z',
    },
    serverId: 99,
  });
  assert.deepEqual(queue[1], {
    offlineId: 'o2',
    auth: { type: WarehouseAccessType.Portal, credential: 'cred-1', login: 'maria' },
    queuedAt: 'q2',
    type: QueueItemType.Complete,
    id: 50,
    body: { signature: 'png', warehouse: '2', mode: 'password', passwordCheckedOffline: true },
  });
  assert.deepEqual(queue[2]?.body, {
    warehouse: '1',
    items: [{ materialId: 4, counted: 3.5 }],
    note: 'Inventário pelo app',
  });
});

test('converted items are sent to the API in the format of the new contract', () => {
  const queue = queueFromLegacy(legacyQueue)!;
  const movement = queue[0]!;
  assert.equal(movement.type, QueueItemType.Movement);
  if (movement.type !== QueueItemType.Movement || !movement.complete) return;
  assert.deepEqual(movementBodyToApi(movement.body), {
    type: 'DELIVERY',
    personId: 7,
    warehouse: '1',
    items: [{ materialId: 1, quantity: 2 }],
    fromEmployee: false, // old queued items have no flag: a disposal from the stock
  });
  const { completedAt, ...complete } = movement.complete;
  assert.equal(completedAt, '2026-11-10T10:05:00Z');
  assert.deepEqual(completeBodyToApi(complete), {
    signature: 'png',
    photo: 'f',
    faceDescriptor: [0.1],
  });
  const completion = queue[1]!;
  if (completion.type !== QueueItemType.Complete) return assert.fail();
  assert.deepEqual(completeBodyToApi(completion.body), {
    signature: 'png',
    warehouse: '2',
    mode: 'password',
    passwordCheckedOffline: true,
  });
});

test('a queue with an item not understood is not converted', () => {
  assert.equal(queueFromLegacy([...legacyQueue, { tipo: 'outro', offlineId: 'x' }]), null);
  assert.equal(queueFromLegacy('x'), null);
  assert.deepEqual(queueFromLegacy([]), []);
});

test('failures and bundle of 3.1.0', () => {
  assert.deepEqual(failuresFromLegacy([{ msg: 'Recusado', quando: 't' }]), [
    { message: 'Recusado', at: 't' },
  ]);
  const bundle = bundleFromLegacy({
    materiais: [{ id: 1, descricao: 'BOTINA', estoque_almox: { '1': 3 } }],
    pessoas: [{ pk: 7, nome: 'Ana', cargo_id: 2 }],
    posse: [{ pessoa: 7, material_id: 1, saldo: 1 }],
    estoque: [{ almox: '1', material_id: 1, quantidade: 3 }],
    apoio: { almox: [{ codigo: '1', descricao: 'Central' }], motivos: [] },
  });
  assert.equal(bundle?.materials[0]?.description, 'BOTINA');
  assert.equal(bundle?.people[0]?.roleId, 2);
  assert.deepEqual(bundle?.holdings, [
    {
      personId: 7,
      materialId: 1,
      description: undefined,
      ca: undefined,
      balance: 1,
      lastDeliveryAt: undefined,
      nextExchangeAt: undefined,
    },
  ]);
  assert.deepEqual(bundle?.stock, [{ warehouse: '1', materialId: 1, quantity: 3 }]);
  assert.deepEqual(bundle?.support.warehouses, [
    { code: '1', description: 'Central', active: undefined },
  ]);
  const withPending = bundleFromLegacy({
    pendentes: [
      { id: 1, tipo: 'ENTREGA', status: 'PENDENTE' },
      { id: 2, tipo: 'TRANSPORTE', status: 'EM_TRANSITO' },
    ],
  });
  assert.deepEqual(
    withPending?.pending.map((movement) => [movement.type, movement.status]),
    [
      [MovementType.Delivery, MovementStatus.Pending],
      [ListedMovementType.Transport, MovementStatus.InTransit],
    ],
  );
});

test('bundle saved with the Portuguese status text is converted; a current one is left alone', () => {
  const empty = { materials: [], people: [], profiles: [], holdings: [], stock: [] };
  const support = { warehouses: [], reasons: [] };
  const old: Bundle = {
    ...empty,
    support,
    pending: [
      { id: 1, type: MovementType.Delivery, status: 'PENDENTE' },
      { id: 2, type: 'TRANSPORTE', status: 'EM_TRANSITO' },
      { id: 3, type: MovementType.Return, status: 'CANCELADO' },
      { id: 4, type: MovementType.Delivery, status: 'CONCLUIDO' },
      { id: 5, type: 'OTHER', status: 'UNKNOWN' },
    ],
  };
  assert.deepEqual(
    bundleWithCurrentCodes(old)?.pending.map((movement) => [movement.type, movement.status]),
    [
      [MovementType.Delivery, MovementStatus.Pending],
      [ListedMovementType.Transport, MovementStatus.InTransit],
      [MovementType.Return, MovementStatus.Cancelled],
      [MovementType.Delivery, MovementStatus.Completed],
      ['OTHER', 'UNKNOWN'],
    ],
  );
  const current: Bundle = {
    ...empty,
    support,
    pending: [{ id: 1, type: MovementType.Delivery, status: MovementStatus.Pending }],
  };
  assert.equal(bundleWithCurrentCodes(current), null);
});

test('queue migration: new key written before the old one is deleted', async () => {
  const { data, store } = memoryStore({ [LegacyWarehouseKey.queue]: legacyQueue });
  const queue = await readWithLegacyKeepingUnknown(
    store,
    'ppe:queue',
    LegacyWarehouseKey.queue,
    queueFromLegacy,
  );
  assert.equal(queue?.length, 3);
  assert.deepEqual(data.get('ppe:queue'), queue);
  assert.equal(data.has(LegacyWarehouseKey.queue), false);
  // second read uses the new key only
  assert.deepEqual(
    await readWithLegacyKeepingUnknown(
      store,
      'ppe:queue',
      LegacyWarehouseKey.queue,
      queueFromLegacy,
    ),
    queue,
  );
});

test('queue migration keeps the old key when it cannot be converted or saving fails', async () => {
  const unknown = [{ tipo: 'outro', offlineId: 'x' }];
  const first = memoryStore({ [LegacyWarehouseKey.queue]: unknown });
  assert.equal(
    await readWithLegacyKeepingUnknown(
      first.store,
      'ppe:queue',
      LegacyWarehouseKey.queue,
      queueFromLegacy,
    ),
    null,
  );
  assert.deepEqual(first.data.get(LegacyWarehouseKey.queue), unknown);

  const second = memoryStore({ [LegacyWarehouseKey.queue]: legacyQueue });
  second.store.save = async () => {
    throw new Error('disk full');
  };
  await assert.rejects(
    readWithLegacyKeepingUnknown(
      second.store,
      'ppe:queue',
      LegacyWarehouseKey.queue,
      queueFromLegacy,
    ),
  );
  assert.deepEqual(second.data.get(LegacyWarehouseKey.queue), legacyQueue);
});
