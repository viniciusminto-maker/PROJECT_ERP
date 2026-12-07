/*
 * Renamed SecureStore keys (app 3.1.0 used Portuguese names). The new key wins; when it is empty the old key is read,
 * copied to the new one, read back and compared, and only then deleted. If anything fails the old key stays and its
 * value is still returned, so the encrypted database key can never be lost (a lost key would make the app create a
 * new database and drop the pending punches).
 */
import { Mode } from '../types/device.ts';

/** the subset of expo-secure-store used here (injectable for tests) */
export interface SecretStore {
  getItem(key: string): Promise<string | null>;
  setItem(key: string, value: string): Promise<void>;
  deleteItem(key: string): Promise<void>;
}

export const SecretKey = {
  base: 'projecterp.base',
  token: 'projecterp.token',
  mode: 'projecterp.mode',
  databaseKey: 'projecterp.databaseKey',
} as const;

/** keys written by app 3.1.0 */
export const LegacySecretKey = {
  mode: 'projecterp.modo',
  databaseKey: 'projecterp.chave_banco',
} as const;

/** value of the mode as written by app 3.1.0 ("pessoal"/"quiosque") or by this version */
export const modeFromStored = (value: string | null): Mode =>
  value === Mode.Kiosk || value === 'quiosque' ? Mode.Kiosk : Mode.Personal;

export async function readMigratedSecret(
  store: SecretStore,
  key: string,
  legacyKey: string,
  convert: (legacyValue: string) => string = (value) => value,
): Promise<string | null> {
  const current = await store.getItem(key);
  if (current) return current;
  const legacy = await store.getItem(legacyKey);
  if (!legacy) return null;
  const value = convert(legacy);
  try {
    await store.setItem(key, value);
    if ((await store.getItem(key)) === value) await store.deleteItem(legacyKey);
    else await store.deleteItem(key).catch(() => {}); // a bad copy must not shadow the old key on the next start
  } catch {
    // copy not confirmed: keep the old key, try again on the next start
  }
  return value;
}

/** database key: the stored one (migrated from the old name if needed), or a new one only when none exists */
export async function readOrCreateDatabaseKey(
  store: SecretStore,
  generate: () => Promise<string>,
): Promise<string> {
  const stored = await readMigratedSecret(
    store,
    SecretKey.databaseKey,
    LegacySecretKey.databaseKey,
  );
  if (stored) return stored;
  const created = await generate();
  await store.setItem(SecretKey.databaseKey, created);
  return created;
}
