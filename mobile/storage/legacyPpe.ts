/*
 * "My PPE" caches written by app 3.1.0 (epi:meu:<pk>, epi:termo:<id>), converted when they are read for the first
 * time: the new copy is written before the old key is deleted, so nothing is lost if the app stops in the middle.
 */
import type { MyPpe, PpeTerm } from '../api/ppe/index.ts';
import { myPpeFromLegacy, type LegacyMyPpe } from './legacyApi.ts';
import type { CachedValue } from './keys.ts';
import { isObject } from '../utils/object.ts';

export const LegacyPpeKey = {
  mine: (pk: string) => 'epi:meu:' + pk,
  term: (id: number) => 'epi:termo:' + id,
} as const;

/** {v: <API answer>, em: ms} -> {value: MyPpe, savedAt} (null = nothing usable) */
export function myPpeCacheFromLegacy(old: unknown): CachedValue<MyPpe> | null {
  if (!isObject(old) || !isObject(old.v)) return null;
  try {
    return {
      value: myPpeFromLegacy(old.v as unknown as LegacyMyPpe),
      ...(typeof old.em === 'number' ? { savedAt: old.em } : {}),
    };
  } catch {
    return null;
  }
}

/** {nome, pdfBase64, codigo} -> PpeTerm (null = nothing usable) */
export function ppeTermFromLegacy(old: unknown): PpeTerm | null {
  if (!isObject(old) || typeof old.pdfBase64 !== 'string') return null;
  return {
    name: String(old.nome ?? ''),
    pdfBase64: old.pdfBase64,
    ...(typeof old.codigo === 'string' ? { code: old.codigo } : {}),
  };
}

export interface MetaStore {
  read<T>(key: string): Promise<T | null>;
  save(key: string, value: unknown): Promise<void>;
  remove(key: string): Promise<void>;
}

/**
 * Reads `key`; when it is empty, converts the value of `legacyKey`, saves it under `key` and only then deletes the
 * legacy key.
 */
export async function readWithLegacy<T>(
  store: MetaStore,
  key: string,
  legacyKey: string,
  convert: (old: unknown) => T | null,
): Promise<T | null> {
  const current = await store.read<T>(key);
  if (current !== null) return current;
  const old = await store.read<unknown>(legacyKey);
  if (old === null) return null;
  const converted = convert(old);
  if (converted !== null) await store.save(key, converted);
  await store.remove(legacyKey);
  return converted;
}
