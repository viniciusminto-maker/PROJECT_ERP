/*
 * Face recognition on the device (offline): the SAME rules and thresholds as app 2.x (ponto-mobile/www/index.html),
 * in plain TypeScript (no React, no camera) so it is tested with `npm test`.
 *
 * Protection against false positives (thresholds in constants/recognition.ts): recognizes only with 75%+ similarity,
 * with a clear margin to the second most similar, a sharp and big enough face, and 2 consecutive readings of the
 * same person.
 */

import type { Descriptor, FaceLocal, Person } from '../types/face.ts';

import {
  CONFIRM_FRAMES,
  CONFIRM_WINDOW_MS,
  CPF_THRESHOLD,
  DIMENSION,
  FACE_MIN_PX,
  MAX_CPF_CANDIDATES,
  MIN_DIVISOR,
  MIN_MARGIN,
  MIN_QUALITY,
  RECOGNIZE_THRESHOLD,
  SIMILAR_MAX_DISTANCE,
  TIE_ABSOLUTE_GAP,
  TIE_RATIO,
} from '../constants/recognition.ts';

import { euclid, normalize } from '../utils/descriptor.ts';

export type { Descriptor, Employment, FaceLocal, Person } from '../types/face.ts';
export { euclid, normalize, pct, readDescriptors } from '../utils/descriptor.ts';

export interface Candidate {
  person: Person;
  distance: number;
}

export interface Result {
  matched: boolean;
  best?: Candidate;
  second?: Candidate;
  similar: Candidate[];
  all: Candidate[];
}

export {
  CONFIRM_FRAMES,
  CPF_THRESHOLD,
  DIMENSION,
  FACE_MIN_PX,
  MIN_MARGIN,
  MIN_QUALITY,
  RECOGNIZE_THRESHOLD,
} from '../constants/recognition.ts';

/** mean of several descriptors, normalized (removes the "noise" of a bad frame) */
export function mean(list: readonly Descriptor[]): Descriptor {
  const add = new Array<number>(DIMENSION).fill(0);
  for (const d of list) {
    const n = normalize(d);
    for (let i = 0; i < DIMENSION; i++) add[i] = (add[i] ?? 0) + (n[i] ?? 0);
  }
  return normalize(add);
}

/**
 * Person score: with 3+ samples it is the MEAN of the 2 closest (the face must match at least 2 samples), so more
 * vectors make the reading easier for the right person without opening a gap for another one.
 */
export function personScore(descriptor: Descriptor, list: readonly Descriptor[]): number {
  let d1 = Infinity;
  let d2 = Infinity;
  for (const d of list) {
    const x = euclid(descriptor, d);
    if (x < d1) {
      d2 = d1;
      d1 = x;
    } else if (x < d2) d2 = x;
  }
  return list.length >= 3 && Number.isFinite(d2) ? (d1 + d2) / 2 : d1;
}

export function recognizeLocal(descriptor: readonly number[], people: readonly Person[]): Result {
  const normalized = normalize(descriptor);
  let best: Candidate | undefined;
  let second: Candidate | undefined;
  const all: Candidate[] = [];
  for (const person of people) {
    if (!person.descriptors.length) continue;
    const candidate: Candidate = {
      person: person,
      distance: personScore(normalized, person.descriptors),
    };
    all.push(candidate);
    if (!best || candidate.distance < best.distance) {
      second = best;
      best = candidate;
    } else if (!second || candidate.distance < second.distance) second = candidate;
  }
  if (!best) return { matched: false, similar: [], all };
  let ok = true;
  // tie: the 2nd face almost as close as the 1st (the division uses at least MIN_DIVISOR so it never becomes infinite)
  if (second) {
    const abs = second.distance - best.distance;
    const ratio = second.distance / Math.max(best.distance, MIN_DIVISOR);
    if ((abs < TIE_ABSOLUTE_GAP && ratio < TIE_RATIO) || abs < MIN_MARGIN) ok = false;
  }
  // very similar faces (e.g. twins): everyone tied with the best -> the app asks for the CPF to decide
  const top = best;
  const similar =
    ok || top.distance > SIMILAR_MAX_DISTANCE
      ? []
      : all
          .filter(
            (c) =>
              c.distance <= SIMILAR_MAX_DISTANCE && c.distance - top.distance < TIE_ABSOLUTE_GAP,
          )
          .sort((x, y) => x.distance - y.distance);
  return { matched: top.distance <= RECOGNIZE_THRESHOLD && ok, best: top, second, similar, all };
}

/** candidates to confirm by CPF: faces with 64%+ (at most 6) */
export function cpfCandidates(result: Result): Person[] {
  return result.all
    .filter((c) => c.distance <= CPF_THRESHOLD)
    .sort((x, y) => x.distance - y.distance)
    .slice(0, MAX_CPF_CANDIDATES)
    .map((c) => c.person);
}

/** groups the stored registrations by person (employments of the same group become ONE person) */
export function groupPeople(faces: readonly FaceLocal[]): Person[] {
  const byKey = new Map<string, Person>();
  for (const face of faces) {
    const key = face.group ? 'g:' + face.group : 'pk:' + face.pk;
    const person = byKey.get(key) ?? {
      key,
      name: face.name,
      descriptors: [],
      base: [],
      employments: [],
    };
    person.descriptors.push(...face.descriptors);
    person.base.push(...face.descriptors.slice(0, face.baseCount || 1));
    for (const employment of face.employments)
      if (!person.employments.some((x) => x.pk === String(employment.pk)))
        person.employments.push({ ...employment, pk: String(employment.pk) });
    byKey.set(key, person);
  }
  for (const person of byKey.values())
    person.employments.sort((a, b) => String(a.number ?? '').localeCompare(String(b.number ?? '')));
  return [...byKey.values()];
}

/** reading of one frame from the face engine */
export interface Reading {
  descriptor: Descriptor;
  score: number;
  width: number;
}

export const DecisionType = {
  BadReading: 'badReading',
  NotRecognized: 'notRecognized',
  Confirming: 'confirming',
  LookAlikes: 'lookAlikes',
  Recognized: 'recognized',
} as const;

export const BadReadingReason = { TooFar: 'tooFar', LowLight: 'lowLight' } as const;
export type BadReadingReason = (typeof BadReadingReason)[keyof typeof BadReadingReason];

export type Decision =
  | { type: typeof DecisionType.BadReading; reason: BadReadingReason }
  | { type: typeof DecisionType.NotRecognized; distance: number | null }
  | { type: typeof DecisionType.Confirming; person: Person }
  | { type: typeof DecisionType.LookAlikes; candidates: Person[] }
  | {
      type: typeof DecisionType.Recognized;
      person: Person;
      distance: number;
      descriptor: Descriptor;
    };

/**
 * Confirmation with 2 consecutive readings of the SAME person (one wrong loose reading is not enough). Keeps the state
 * between frames; each call of `read` returns what the screen must show.
 */
export class Confirmer {
  private key: string | null = null;
  private samples: Descriptor[] = [];
  private at = 0;
  private readonly now: () => number;

  constructor(now: () => number = Date.now) {
    this.now = now;
  }

  reset(): void {
    this.key = null;
    this.samples = [];
  }

  read(reading: Reading, people: readonly Person[]): Decision {
    if (reading.width < FACE_MIN_PX)
      return { type: DecisionType.BadReading, reason: BadReadingReason.TooFar };
    if (reading.score < MIN_QUALITY)
      return { type: DecisionType.BadReading, reason: BadReadingReason.LowLight };
    const result = recognizeLocal(reading.descriptor, people);
    if (!result.best) return { type: DecisionType.NotRecognized, distance: null };
    if (!result.matched) {
      this.reset();
      if (result.similar.length >= 2)
        return { type: DecisionType.LookAlikes, candidates: result.similar.map((c) => c.person) };
      return { type: DecisionType.NotRecognized, distance: result.best.distance };
    }
    const now = this.now();
    if (this.key !== result.best.person.key || now - this.at > CONFIRM_WINDOW_MS) {
      this.key = result.best.person.key;
      this.samples = [];
    }
    this.samples.push(normalize(reading.descriptor));
    this.at = now;
    if (this.samples.length < CONFIRM_FRAMES)
      return { type: DecisionType.Confirming, person: result.best.person };
    const average = mean(this.samples);
    this.reset();
    const averageResult = recognizeLocal(average, people);
    if (
      !averageResult.matched ||
      !averageResult.best ||
      averageResult.best.person.key !== result.best.person.key
    )
      return { type: DecisionType.NotRecognized, distance: averageResult.best?.distance ?? null };
    return {
      type: DecisionType.Recognized,
      person: averageResult.best.person,
      distance: averageResult.best.distance,
      descriptor: average,
    };
  }
}
