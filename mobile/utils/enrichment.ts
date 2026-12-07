/*
 * Enrichment (2.x): pure rules of when a face reading becomes a new sample in the person's registration and of how
 * the list of samples kept on the device is trimmed (the original ones + the most recent).
 */
import type { Descriptor, Person } from '../types/face.ts';
import { RECOGNIZE_THRESHOLD } from '../constants/recognition.ts';
import { euclid, pct } from './descriptor.ts';

/** most learned samples kept besides the registered ones */
export const MAX_LEARNED_SAMPLES = 20;
/** the reading must be at most this far from the registered samples */
const MAX_DISTANCE_TO_REGISTERED = 0.3;
/** the reading must be at least this far from every other person */
const MIN_DISTANCE_TO_OTHERS = 0.4;

export interface LastMatch {
  key: string;
  descriptor: number[];
  distance: number;
}

/** reference samples of the person: the registered ones or, without them, the first one */
export const baseOf = (person: Person): number[][] =>
  person.base.length ? person.base : [person.descriptors[0] ?? []];

/**
 * can the reading become a sample? Only with a very safe reading (75%+), close to the registered samples and not
 * looking like another person of the base.
 */
export function canEnrich(
  match: LastMatch | null,
  person: Person,
  people: readonly Person[],
): match is LastMatch {
  if (
    !match ||
    match.key !== person.key ||
    pct(match.distance) < pct(RECOGNIZE_THRESHOLD) ||
    !person.descriptors.length
  )
    return false;
  const base = baseOf(person);
  if (
    Math.min(...base.map((sample) => euclid(match.descriptor, sample))) > MAX_DISTANCE_TO_REGISTERED
  )
    return false;
  if (
    people.some(
      (other) =>
        other.key !== person.key &&
        other.descriptors.some(
          (sample) => euclid(match.descriptor, sample) < MIN_DISTANCE_TO_OTHERS,
        ),
    )
  )
    return false;
  return true;
}

/** stored descriptors: the first `baseCount` (registered) + the most recent samples (with the new one), at most 20 */
export const withSample = (
  descriptors: number[][],
  baseCount: number,
  sample: number[],
): number[][] => [
  ...descriptors.slice(0, baseCount),
  ...[...descriptors.slice(baseCount), sample].slice(-MAX_LEARNED_SAMPLES),
];

/** a new Person with the sample learned (the state object is never mutated) */
export function withLearnedSample(person: Person, sample: Descriptor): Person {
  const baseCount = baseOf(person).length;
  const descriptors = [...person.descriptors, sample];
  if (descriptors.length > baseCount + MAX_LEARNED_SAMPLES)
    descriptors.splice(baseCount, descriptors.length - baseCount - MAX_LEARNED_SAMPLES);
  return { ...person, descriptors };
}
