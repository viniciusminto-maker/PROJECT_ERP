import { test } from 'node:test';
import assert from 'node:assert/strict';
import { RequestError } from '../api/request.ts';
import {
  needsNetwork,
  movementItems,
  visibleRows,
  initialQuantities,
  countedEntries,
  hasInvalidCount,
  nextMaterialCode,
  filterMaterials,
  movementStatusLabel,
} from './warehouse.ts';
import { MovementStatus } from '../types/warehouse.ts';

test('needsNetwork: no connection becomes the internet notice', () => {
  assert.equal(needsNetwork(RequestError.network()), 'Esta parte precisa de internet.');
  assert.equal(needsNetwork(new Error('outro')), 'outro');
  assert.equal(needsNetwork('texto'), 'texto');
  assert.equal(needsNetwork(42), '42');
});

test('movementItems: only quantity > 0, reason when the type asks for one', () => {
  assert.deepEqual(movementItems({ 1: 2, 2: 0, 3: 1 }, null, null), [
    { materialId: 1, quantity: 2 },
    { materialId: 3, quantity: 1 },
  ]);
  assert.deepEqual(movementItems({ 5: 1 }, 9, 1), [{ materialId: 5, quantity: 1, reasonId: 9 }]);
  assert.deepEqual(movementItems({ 5: 1 }, 9, null), [{ materialId: 5, quantity: 1 }]);
  assert.deepEqual(movementItems({}, 9, 1), []);
});

test('visibleRows: search by description, keeps rows with quantity', () => {
  const rows = [
    { id: 1, description: 'Luva', max: 5 },
    { id: 2, description: 'Bota', max: 5 },
    { id: 3, description: 'Capacete', max: 5 },
  ];
  assert.deepEqual(visibleRows(rows, '', {}), rows);
  assert.deepEqual(
    visibleRows(rows, 'lu', { 3: 1 }).map((row) => row.id),
    [1, 3],
  );
  assert.deepEqual(visibleRows(rows, 'x', { 2: 0 }), []);
});

test('initialQuantities: profile not held or with exchange due', () => {
  const profiles = [
    { materialId: 1, quantity: 2 },
    { materialId: 2, quantity: 0 },
    { materialId: 3, quantity: 1 },
    { materialId: 4, quantity: 1 },
  ];
  const holdings = [
    { materialId: 3, nextExchangeAt: '2026-01-05' },
    { materialId: 4, nextExchangeAt: '2026-02-01' },
  ];
  assert.deepEqual(initialQuantities(profiles, holdings, '2026-01-07'), { 1: 2, 2: 1, 3: 1 });
  assert.deepEqual(initialQuantities([], holdings, '2026-01-07'), {});
});

test('countedEntries / hasInvalidCount', () => {
  const counts = countedEntries({ 1: '3,5', 2: '  ', 3: '0', 4: 'abc' });
  assert.deepEqual(counts.slice(0, 2), [
    { materialId: 1, counted: 3.5 },
    { materialId: 3, counted: 0 },
  ]);
  assert.equal(counts.length, 3);
  assert.ok(Number.isNaN(counts[2]?.counted));
  assert.equal(hasInvalidCount(counts), true);
  assert.equal(hasInvalidCount(counts.slice(0, 2)), false);
  assert.equal(hasInvalidCount([{ materialId: 1, counted: -1 }]), true);
});

test('nextMaterialCode: highest code + 1, 4 digits', () => {
  assert.equal(nextMaterialCode([]), '0001');
  assert.equal(nextMaterialCode([{ code: '0007' }, { code: 'x' }, { code: null }]), '0008');
  assert.equal(nextMaterialCode([{ code: '12345' }]), '12346');
});

test('filterMaterials: description or exact CA', () => {
  const list = [
    { description: 'Luva nitrílica', ca: '123' },
    { description: 'Bota', ca: null },
  ];
  assert.deepEqual(filterMaterials(list, ''), list);
  assert.deepEqual(filterMaterials(list, 'LUVA'), [list[0]]);
  assert.deepEqual(filterMaterials(list, '123'), [list[0]]);
  assert.deepEqual(filterMaterials(list, '12'), []);
});

test('movementStatusLabel: the screen text of each status, unknown codes as they came', () => {
  assert.equal(movementStatusLabel(MovementStatus.Pending), 'PENDENTE');
  assert.equal(movementStatusLabel(MovementStatus.InTransit), 'EM_TRANSITO');
  assert.equal(movementStatusLabel(MovementStatus.Completed), 'CONCLUIDO');
  assert.equal(movementStatusLabel(MovementStatus.Cancelled), 'CANCELADO');
  assert.equal(movementStatusLabel('ON_HOLD'), 'ON_HOLD');
  assert.equal(movementStatusLabel(undefined), '');
});
