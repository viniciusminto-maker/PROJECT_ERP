import { test } from 'node:test';
import assert from 'node:assert/strict';
import { adjustments, localPending, holdingsOf, balance, searchPeople } from './warehouse.ts';
import { managerRoute } from '../../api/warehouse/index.ts';
import {
  MovementType,
  QueueItemType,
  WarehouseAccessType,
  type Bundle,
  type QueueItem,
} from '../../types/warehouse.ts';

const bundle: Bundle = {
  materials: [
    { id: 1, description: 'BOTINA', stockByWarehouse: { '1': 10 } },
    { id: 2, description: 'LUVA' },
  ],
  people: [
    { pk: 7, name: 'Ana' },
    { pk: 8, name: 'José Souza', badge: 44 },
  ],
  profiles: [],
  holdings: [{ personId: 7, materialId: 2, balance: 1 }],
  pending: [{ id: 50, name: 'Ana', personId: 7 }],
  stock: [{ warehouse: '1', materialId: 2, quantity: 5 }],
  support: {
    warehouses: [{ code: '1', description: 'Central' }],
    reasons: [{ id: 9, description: 'Dano', type: 1, returnsToStock: false }],
  },
};
const auth = { type: WarehouseAccessType.Manager, pk: '3' };
const delivery: QueueItem = {
  type: QueueItemType.Movement,
  localId: 'La',
  body: {
    type: MovementType.Delivery,
    personId: 7,
    warehouse: '1',
    items: [{ materialId: 1, quantity: 2 }],
  },
  offlineId: 'o1',
  auth,
  queuedAt: '2026-11-10T10:00:00Z',
  name: 'Ana',
  complete: { signature: 'x', completedAt: 'q' },
};
const returned: QueueItem = {
  type: QueueItemType.Movement,
  localId: 'Lb',
  body: {
    type: MovementType.Return,
    personId: 7,
    warehouse: '1',
    items: [{ materialId: 2, quantity: 1, reasonId: 9 }],
  },
  offlineId: 'o2',
  auth,
  queuedAt: 'q',
  name: 'Ana',
  complete: { signature: 'x', completedAt: 'q' },
};

test('manager routes: /api/app/ppe/manager/* with managerId on every method', () => {
  assert.equal(
    managerRoute('/api/ppe/movements?status=PENDING', '3', 'GET'),
    '/api/app/ppe/manager/pending?status=PENDING&managerId=3',
  );
  assert.equal(
    managerRoute('/api/ppe/movements', '3', 'POST'),
    '/api/app/ppe/manager/movements?managerId=3',
  );
  assert.equal(
    managerRoute('/api/ppe/movements?from=2026-11-01&to=2026-11-30&type=DELIVERY', '3', 'GET'),
    '/api/app/ppe/manager/movements?from=2026-11-01&to=2026-11-30&type=DELIVERY&managerId=3',
  );
  assert.equal(
    managerRoute('/api/ppe/movements/12/complete', '3', 'POST'),
    '/api/app/ppe/manager/movements/12/complete?managerId=3',
  );
  assert.equal(
    managerRoute('/api/ppe/offline', '3', 'GET'),
    '/api/app/ppe/manager/offline?managerId=3',
  );
  assert.equal(
    managerRoute('/api/ppe/inventory?warehouse=1', '3', 'GET'),
    '/api/app/ppe/manager/inventory?warehouse=1&managerId=3',
  );
  assert.equal(managerRoute('/api/ppe/materials/4/photo', '3', 'GET'), '/api/app/ppe/photo/4');
});

test('offline delivery lowers stock and adds holdings; return not back to stock only removes holdings', () => {
  const queue = [delivery, returned];
  assert.equal(balance(bundle, queue, '1', 1), 8);
  assert.equal(balance(bundle, queue, '1', 2), 5); // reason "Dano" does not go back to stock
  const holdings = holdingsOf(bundle, queue, 7);
  assert.deepEqual(
    holdings.map((holding) => [holding.materialId, holding.balance]),
    [[1, 2]],
  );
  assert.equal(adjustments(queue, bundle.support.reasons).stock.get('1:1'), -2);
});

test('local pending removes the ones completed in the queue and shows the ones created on the device', () => {
  const completion: QueueItem = {
    type: QueueItemType.Complete,
    id: 50,
    body: { signature: 'x' },
    offlineId: 'o3',
    auth,
    queuedAt: 'q',
  };
  const saved: QueueItem = { ...delivery, localId: 'Lc', complete: null } as QueueItem;
  const pending = localPending(bundle, [completion, saved]);
  assert.deepEqual(
    pending.map((movement) => movement.id),
    ['Lc'],
  );
  assert.match(pending[0]?.items ?? '', /2x BOTINA/);
});

test('people search ignores accents and matches the exact badge', () => {
  assert.deepEqual(
    searchPeople(bundle, 'jose').map((person) => person.pk),
    [8],
  );
  assert.deepEqual(
    searchPeople(bundle, '44').map((person) => person.pk),
    [8],
  );
  assert.deepEqual(searchPeople(bundle, 'j'), []);
});
