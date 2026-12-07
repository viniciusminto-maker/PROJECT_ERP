import { test, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { sendQueueItem } from './queueSend.ts';
import { queueFromLegacy } from '../../storage/legacyWarehouse.ts';
import {
  MovementType,
  QueueItemType,
  WarehouseAccessType,
  type QueueItem,
  type WarehouseContext,
} from '../../types/warehouse.ts';

const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

interface Sent {
  url: string;
  method: string;
  headers: Record<string, string>;
  body: unknown;
}

/** stubs fetch: records every call and answers with the next body of `answers` */
function stubFetch(answers: { status: number; body: unknown }[]): Sent[] {
  const sent: Sent[] = [];
  globalThis.fetch = (async (url: string, init: RequestInit) => {
    sent.push({
      url,
      method: String(init.method),
      headers: init.headers as Record<string, string>,
      body: init.body === undefined ? undefined : JSON.parse(String(init.body)),
    });
    const answer = answers.shift() ?? { status: 200, body: {} };
    return new Response(JSON.stringify(answer.body), {
      status: answer.status,
      headers: { 'Content-Type': 'application/json' },
    });
  }) as typeof fetch;
  return sent;
}

const contextOf = (item: QueueItem): WarehouseContext => ({
  base: 'https://srv',
  deviceToken: 'dvc_1',
  access:
    item.auth.type === WarehouseAccessType.Manager
      ? { type: WarehouseAccessType.Manager, pk: item.auth.pk, name: '' }
      : {
          type: WarehouseAccessType.Portal,
          login: item.auth.login,
          token: null,
          credential: item.auth.credential,
        },
});

/** queue exactly as app 3.1.0 wrote it under "epi:fila" (old API JSON inside) */
const legacyQueue = [
  {
    tipo: 'mov',
    localId: 'La',
    corpo: {
      tipo: 'ENTREGA',
      pessoa: 7,
      almox: '1',
      itens: [{ materialId: 1, quantidade: 2, motivoId: 5 }],
    },
    offlineId: 'o1',
    auth: { tipo: 'g', pk: '3' },
    quando: '2026-11-10T10:00:00Z',
    nome: 'Ana',
    concluir: { assinatura: 'png', foto: 'f', descritor: [0.1], quando: '2026-11-10T10:05:00Z' },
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
    corpo: { almox: '1', itens: [{ materialId: 4, contado: 3 }], obs: 'Inventário pelo app' },
    offlineId: 'o3',
    auth: { tipo: 'g', pk: '3' },
    quando: 'q3',
  },
];

test('3.1.0 queued movement + completion leave by the new manager routes with the new body', async () => {
  const [movement] = queueFromLegacy(legacyQueue)!;
  assert.ok(movement);
  const sent = stubFetch([
    { status: 201, body: { id: 123, duplicate: false, message: 'ok' } },
    { status: 200, body: { faceSimilarity: 91.2, faceChecked: true, duplicate: false } },
  ]);
  let saved = 0;
  await sendQueueItem(contextOf(movement), movement, async () => {
    saved++;
  });
  assert.equal(saved, 1);
  assert.equal(movement.type === QueueItemType.Movement && movement.serverId, 123);
  assert.deepEqual(
    sent.map((call) => [call.method, call.url]),
    [
      ['POST', 'https://srv/api/app/ppe/manager/movements?managerId=3'],
      ['POST', 'https://srv/api/app/ppe/manager/movements/123/complete?managerId=3'],
    ],
  );
  assert.equal(sent[0]!.headers.Authorization, 'Device dvc_1');
  assert.deepEqual(sent[0]!.body, {
    type: 'DELIVERY',
    personId: 7,
    warehouse: '1',
    items: [{ materialId: 1, quantity: 2, reasonId: 5 }],
    fromEmployee: false, // queued before the field existed: a disposal from the stock
    offlineId: 'o1',
    happenedAt: '2026-11-10T10:00:00Z',
  });
  assert.deepEqual(sent[1]!.body, {
    signature: 'png',
    photo: 'f',
    faceDescriptor: [0.1],
    offlineId: 'o1',
    happenedAt: '2026-11-10T10:05:00Z',
  });
});

test('3.1.0 queued completion (portal offline) goes with X-Almox and the password mode in English', async () => {
  const completion = queueFromLegacy(legacyQueue)![1]!;
  const sent = stubFetch([{ status: 200, body: { duplicate: true, message: 'Já recebido.' } }]);
  await sendQueueItem(contextOf(completion), completion, async () => {});
  assert.equal(sent.length, 1);
  assert.equal(sent[0]!.url, 'https://srv/api/ppe/movements/50/complete');
  assert.equal(sent[0]!.headers['X-Almox'], 'cred-1');
  assert.equal(sent[0]!.headers.Authorization, 'Device dvc_1');
  assert.deepEqual(sent[0]!.body, {
    signature: 'png',
    warehouse: '2',
    mode: 'password',
    passwordCheckedOffline: true,
    offlineId: 'o2',
    happenedAt: 'q2',
  });
});

test('3.1.0 queued inventory count goes to the manager inventory route with the new body', async () => {
  const inventory = queueFromLegacy(legacyQueue)![2]!;
  const sent = stubFetch([{ status: 201, body: { id: 1, code: 'INV-1', message: 'ok' } }]);
  await sendQueueItem(contextOf(inventory), inventory, async () => {});
  assert.equal(sent[0]!.url, 'https://srv/api/app/ppe/manager/inventory?managerId=3');
  assert.deepEqual(sent[0]!.body, {
    warehouse: '1',
    items: [{ materialId: 4, counted: 3 }],
    notes: 'Inventário pelo app',
    offlineId: 'o3',
    happenedAt: 'q3',
  });
});

test('an item queued by this version (app types) is also converted when sent', async () => {
  const item: QueueItem = {
    type: QueueItemType.Movement,
    localId: 'Lb',
    body: {
      type: MovementType.Disposal,
      personId: 3,
      warehouse: '1',
      items: [{ materialId: 2, quantity: 1, reasonId: 9 }],
    },
    name: 'Gestor',
    complete: null,
    offlineId: 'o4',
    auth: { type: WarehouseAccessType.Portal, credential: 'cred-2', login: 'joao' },
    queuedAt: 'q4',
  };
  // reenvio: 200 with duplicate true and the same id
  const sent = stubFetch([{ status: 200, body: { id: 77, duplicate: true, message: 'repetido' } }]);
  await sendQueueItem(contextOf(item), item, async () => {});
  assert.equal(sent[0]!.url, 'https://srv/api/ppe/movements');
  assert.deepEqual(sent[0]!.body, {
    type: 'DISPOSAL',
    personId: 3,
    warehouse: '1',
    items: [{ materialId: 2, quantity: 1, reasonId: 9 }],
    fromEmployee: false, // queued before the field existed: a disposal from the stock
    offlineId: 'o4',
    happenedAt: 'q4',
  });
  assert.equal(item.type === QueueItemType.Movement && item.serverId, 77);
});
