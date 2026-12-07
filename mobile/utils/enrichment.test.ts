import { test } from 'node:test';
import assert from 'node:assert/strict';
import { baseOf, canEnrich, withLearnedSample, withSample } from './enrichment.ts';
import type { Person } from '../types/face.ts';

const vec = (index: number, value = 1) => {
  const vector = new Array<number>(128).fill(0);
  vector[index] = value;
  return vector;
};
const person = (key: string, descriptors: number[][], base: number[][] = []): Person =>
  ({ key, name: key, employments: [], descriptors, base }) as unknown as Person;

test('reference samples', () => {
  assert.deepEqual(baseOf(person('a', [vec(0)], [vec(1)])), [vec(1)]);
  assert.deepEqual(baseOf(person('a', [vec(0)])), [vec(0)]);
  assert.deepEqual(baseOf(person('a', [])), [[]]);
});

test('learns only a safe reading, close to the registration and far from other people', () => {
  const p = person('a', [vec(0)]);
  const near = vec(0);
  near[1] = 0.1;
  const match = (key: string, descriptor: number[], distance: number) => ({
    key,
    descriptor,
    distance,
  });
  assert.equal(canEnrich(null, p, [p]), false);
  assert.equal(canEnrich(match('b', near, 0.1), p, [p]), false);
  assert.equal(canEnrich(match('a', near, 0.3), p, [p]), false); // below 75%
  assert.equal(canEnrich(match('a', near, 0.1), person('a', []), [p]), false);
  assert.equal(canEnrich(match('a', vec(5), 0.1), p, [p]), false); // far from the registration
  assert.equal(canEnrich(match('a', near, 0.1), p, [p, person('b', [near])]), false);
  assert.equal(canEnrich(match('a', near, 0.1), p, [p, person('b', [vec(9)])]), true);
});

test('keeps the registration + the 20 most recent samples', () => {
  const list = Array.from({ length: 25 }, (_, i) => [i]);
  const result = withSample(list, 2, [99]);
  assert.equal(result.length, 22);
  assert.deepEqual(result.slice(0, 2), [[0], [1]]);
  assert.deepEqual(result[2], [6]);
  assert.deepEqual(result[21], [99]);
  assert.deepEqual(withSample([[0]], 1, [7]), [[0], [7]]);
});

test('withLearnedSample returns a new person and never mutates the original', () => {
  const descriptors = Array.from({ length: 22 }, (_, i) => [i]);
  const original = person('a', descriptors, [[0], [1]]);
  const learned = withLearnedSample(original, [99]);
  assert.notEqual(learned, original);
  assert.equal(original.descriptors.length, 22);
  assert.equal(learned.descriptors.length, 22);
  assert.deepEqual(learned.descriptors.slice(0, 2), [[0], [1]]);
  assert.deepEqual(learned.descriptors[21], [99]);
  assert.deepEqual(withLearnedSample(person('b', [[5]]), [6]).descriptors, [[5], [6]]);
});
