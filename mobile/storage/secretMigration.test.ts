import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  LegacySecretKey,
  SecretKey,
  modeFromStored,
  readMigratedSecret,
  readOrCreateDatabaseKey,
  type SecretStore,
} from './secretMigration.ts';

interface FakeOptions {
  failSet?: boolean;
  corruptSet?: boolean;
  failDelete?: boolean;
}

function fakeStore(initial: Record<string, string>, options: FakeOptions = {}) {
  const data = new Map(Object.entries(initial));
  const store: SecretStore = {
    getItem: async (key) => data.get(key) ?? null,
    setItem: async (key, value) => {
      if (options.failSet) throw new Error('keystore unavailable');
      data.set(key, options.corruptSet ? value + 'x' : value);
    },
    deleteItem: async (key) => {
      if (options.failDelete) throw new Error('keystore unavailable');
      data.delete(key);
    },
  };
  return { store, data };
}

const neverGenerate = async (): Promise<string> => {
  throw new Error('must not generate a new database key');
};

test('database key: the new key is used as is', async () => {
  const { store, data } = fakeStore({ [SecretKey.databaseKey]: 'new' });
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'new');
  assert.equal(data.size, 1);
});

test('database key: only the old key -> copied, verified, old deleted', async () => {
  const { store, data } = fakeStore({ [LegacySecretKey.databaseKey]: 'abc123' });
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'abc123');
  assert.equal(data.get(SecretKey.databaseKey), 'abc123');
  assert.equal(data.has(LegacySecretKey.databaseKey), false);
});

test('database key: failed write keeps the old key and never generates a new one', async () => {
  const { store, data } = fakeStore({ [LegacySecretKey.databaseKey]: 'abc123' }, { failSet: true });
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'abc123');
  assert.equal(data.get(LegacySecretKey.databaseKey), 'abc123');
  assert.equal(data.has(SecretKey.databaseKey), false);
});

test('database key: copy that does not read back equal is discarded; old key kept', async () => {
  const { store, data } = fakeStore(
    { [LegacySecretKey.databaseKey]: 'abc123' },
    { corruptSet: true },
  );
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'abc123');
  assert.equal(data.get(LegacySecretKey.databaseKey), 'abc123');
  assert.equal(data.has(SecretKey.databaseKey), false);
});

test('database key: failed delete of the old key still returns the same key', async () => {
  const { store, data } = fakeStore(
    { [LegacySecretKey.databaseKey]: 'abc123' },
    { failDelete: true },
  );
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'abc123');
  assert.equal(data.get(SecretKey.databaseKey), 'abc123');
  assert.equal(await readOrCreateDatabaseKey(store, neverGenerate), 'abc123');
});

test('database key: nothing stored -> a new key is generated and saved', async () => {
  const { store, data } = fakeStore({});
  assert.equal(await readOrCreateDatabaseKey(store, async () => 'fresh'), 'fresh');
  assert.equal(data.get(SecretKey.databaseKey), 'fresh');
});

test('mode: old Portuguese values are converted and moved to the new key', async () => {
  const { store, data } = fakeStore({ [LegacySecretKey.mode]: 'quiosque' });
  const mode = await readMigratedSecret(
    store,
    SecretKey.mode,
    LegacySecretKey.mode,
    modeFromStored,
  );
  assert.equal(mode, 'kiosk');
  assert.equal(data.get(SecretKey.mode), 'kiosk');
  assert.equal(data.has(LegacySecretKey.mode), false);
  assert.equal(modeFromStored('pessoal'), 'personal');
  assert.equal(modeFromStored(null), 'personal');
  assert.equal(modeFromStored('kiosk'), 'kiosk');
});
