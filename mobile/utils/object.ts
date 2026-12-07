/* Small helpers to read JSON answers and stored values, shared by the api mappers and the storage converters. */

/** a JSON object (fields still unknown) */
export type Json = Record<string, unknown>;

/** a plain object (not null, not an array) */
export const isObject = (value: unknown): value is Json =>
  !!value && typeof value === 'object' && !Array.isArray(value);

/** JSON.parse that never throws (undefined for text that is not JSON) */
export const parseJson = (text: string): unknown => {
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
};

/** copies only the fields that are present (an absent field stays absent) */
export function defined<T extends object>(value: T): T {
  return Object.fromEntries(Object.entries(value).filter(([, field]) => field !== undefined)) as T;
}

/** null from the API = absent field */
export const optional = <T>(value: T | null | undefined): T | undefined => value ?? undefined;

/** the list the API answered ([] when it answered anything else) */
export const listOf = <T>(answer: readonly T[] | null | undefined): T[] =>
  Array.isArray(answer) ? [...answer] : [];
