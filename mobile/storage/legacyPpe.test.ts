import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  myPpeCacheFromLegacy,
  ppeTermFromLegacy,
  readWithLegacy,
  type MetaStore,
} from './legacyPpe.ts';

const memoryStore = (initial: Record<string, unknown>) => {
  const data = new Map(Object.entries(initial));
  const store: MetaStore = {
    read: async <T>(key: string) => (data.has(key) ? (data.get(key) as T) : null),
    save: async (key, value) => void data.set(key, value),
    remove: async (key) => void data.delete(key),
  };
  return { store, data };
};

test('my PPE cache of 3.1.0 is mapped to the app type', () => {
  assert.deepEqual(
    myPpeCacheFromLegacy({
      v: {
        colaborador: { pk: 7, nome: 'Ana' },
        gestor: true,
        posse: [{ material_id: 2, descricao: 'LUVA', saldo: 1, proxima_troca: '2026-12-01' }],
        requisicoes: [{ id: 5, codigo: '0005', tipo: 'ENTREGA', status: 'CONCLUIDO' }],
      },
      em: 99,
    }),
    {
      value: {
        employee: { pk: 7, name: 'Ana', role: undefined },
        isManager: true,
        holdings: [
          {
            materialId: 2,
            description: 'LUVA',
            ca: undefined,
            balance: 1,
            lastDeliveryAt: undefined,
            nextReplacementAt: '2026-12-01',
          },
        ],
        movements: [
          {
            id: 5,
            code: '0005',
            type: 'delivery',
            status: 'completed',
            createdAt: undefined,
            completedAt: undefined,
            items: undefined,
          },
        ],
      },
      savedAt: 99,
    },
  );
  assert.equal(myPpeCacheFromLegacy('x'), null);
  assert.deepEqual(ppeTermFromLegacy({ nome: 't.pdf', pdfBase64: 'AA', codigo: '1' }), {
    name: 't.pdf',
    pdfBase64: 'AA',
    code: '1',
  });
  assert.equal(ppeTermFromLegacy({ nome: 't.pdf' }), null);
});

test('readWithLegacy copies the old key to the new one before deleting it', async () => {
  const { store, data } = memoryStore({ old: { nome: 'a', pdfBase64: 'B' } });
  assert.deepEqual(await readWithLegacy(store, 'new', 'old', ppeTermFromLegacy), {
    name: 'a',
    pdfBase64: 'B',
  });
  assert.deepEqual([...data.keys()], ['new']);
  // the new key wins and the legacy one is not read again
  assert.deepEqual(await readWithLegacy(store, 'new', 'old', () => null), {
    name: 'a',
    pdfBase64: 'B',
  });
  assert.equal(await readWithLegacy(store, 'none', 'nothing', ppeTermFromLegacy), null);
});

test('readWithLegacy keeps the old key when saving the new one fails', async () => {
  const { store, data } = memoryStore({ old: { nome: 'a', pdfBase64: 'B' } });
  store.save = async () => {
    throw new Error('disk full');
  };
  await assert.rejects(readWithLegacy(store, 'new', 'old', ppeTermFromLegacy));
  assert.ok(data.has('old'));
});
