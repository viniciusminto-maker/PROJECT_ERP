/*
 * Device secrets in the Keychain (iOS) / Keystore (Android), never in a plain file: server address, device token,
 * mode (personal/kiosk) and the local database key (SQLCipher). "_THIS_DEVICE_ONLY": no backup, no other device.
 */
import * as SecureStore from 'expo-secure-store';
import * as Crypto from 'expo-crypto';
import { Mode, type Device } from '@/types/device';
import {
  LegacySecretKey,
  SecretKey,
  modeFromStored,
  readMigratedSecret,
  readOrCreateDatabaseKey,
  type SecretStore,
} from './secretMigration';

export { Mode, type Device } from '@/types/device';

const DATABASE_KEY_BYTES = 32;

const OPTIONS: SecureStore.SecureStoreOptions = {
  keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
};

const store: SecretStore = {
  getItem: (key) => SecureStore.getItemAsync(key, OPTIONS),
  setItem: (key, value) => SecureStore.setItemAsync(key, value, OPTIONS),
  deleteItem: (key) => SecureStore.deleteItemAsync(key, OPTIONS),
};

export async function readDevice(): Promise<Device | null> {
  const [base, token, mode] = await Promise.all([
    store.getItem(SecretKey.base),
    store.getItem(SecretKey.token),
    readMigratedSecret(store, SecretKey.mode, LegacySecretKey.mode, modeFromStored),
  ]);
  if (!base || !token) return null;
  return { base, token, mode: modeFromStored(mode) };
}

export async function saveDevice(device: Device): Promise<void> {
  await store.setItem(SecretKey.base, device.base);
  await store.setItem(SecretKey.token, device.token);
  await store.setItem(SecretKey.mode, device.mode);
}

export async function saveMode(mode: Mode): Promise<void> {
  await store.setItem(SecretKey.mode, mode);
}

export async function deleteDevice(): Promise<void> {
  await Promise.all([
    store.deleteItem(SecretKey.base),
    store.deleteItem(SecretKey.token),
    store.deleteItem(SecretKey.mode),
    store.deleteItem(LegacySecretKey.mode),
  ]);
}

/** local database key: 32 random bytes created on first use, kept only in the Keychain/Keystore */
export function databaseKey(): Promise<string> {
  return readOrCreateDatabaseKey(store, async () => {
    const bytes = await Crypto.getRandomBytesAsync(DATABASE_KEY_BYTES);
    return Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
  });
}
