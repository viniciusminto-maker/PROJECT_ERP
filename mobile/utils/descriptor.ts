/* Face descriptors (128 numbers): pure helpers shared by the recognition (services/), the face mapper (api/) and utils/. */
import type { Descriptor } from '../types/face.ts';
import { DIMENSION } from '../constants/recognition.ts';

/** similarity in % from a distance (0 = identical -> 100%) */
export const pct = (dist: number): number => Math.max(0, Math.round((1 - Number(dist)) * 100));

/** euclidean distance between two descriptors */
export function euclid(a: readonly number[], b: readonly number[]): number {
  let s = 0;
  for (let i = 0; i < a.length; i++) {
    const d = (a[i] ?? 0) - (b[i] ?? 0);
    s += d * d;
  }
  return Math.sqrt(s);
}

/** unit-length copy of the descriptor (a zero vector is returned as is) */
export function normalize(d: readonly number[]): Descriptor {
  let s = 0;
  for (const x of d) s += x * x;
  const m = Math.sqrt(s);
  if (!m) return d.slice();
  return d.map((x) => x / m);
}

/** descriptor from the server: one 128 vector or a list of them (JSON text or already an object) */
export function readDescriptors(raw: unknown): Descriptor[] {
  let value: unknown = raw;
  if (typeof value === 'string') {
    try {
      value = JSON.parse(value);
    } catch {
      return [];
    }
  }
  if (!Array.isArray(value) || !value.length) return [];
  const isVector = (x: unknown): x is number[] =>
    Array.isArray(x) && x.length === DIMENSION && x.every((n) => typeof n === 'number');
  if (isVector(value)) return [value];
  return value.filter(isVector);
}
