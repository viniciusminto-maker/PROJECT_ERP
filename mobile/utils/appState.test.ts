import { test } from 'node:test';
import assert from 'node:assert/strict';
import { credentialCovers, needsFaces, nextEmployee } from './appState.ts';
import type { Person } from '../types/face.ts';

const person = (key: string, pks: string[]): Person =>
  ({
    key,
    name: key,
    employments: pks.map((pk) => ({ pk })),
    descriptors: [],
    base: [],
  }) as unknown as Person;
const now = () => 1000;

test('quem fica reconhecido', () => {
  const a = person('a', ['1', '2']);
  const b = person('b', ['3']);
  const ea = { person: a, employment: a.employments[1]!, recognizedAt: 1 };
  assert.deepEqual(nextEmployee(null, a, 'personal', now), {
    person: a,
    employment: a.employments[0],
    recognizedAt: 1000,
  });
  assert.equal(nextEmployee(ea, b, 'personal', now), ea); // personal: another face does not switch
  assert.equal(nextEmployee(ea, b, 'kiosk', now)?.person, b);
  assert.equal(nextEmployee(ea, a, 'kiosk', now)?.employment, a.employments[1]); // keeps the employment
  assert.equal(nextEmployee(ea, person('c', []), 'kiosk', now), ea); // no employment: stays as is
});

test('credential covers the employment for more than 1 min', () => {
  const c = { token: 'x', expiresAt: 100_000, pks: ['1'] };
  assert.equal(credentialCovers(null, '1', 0), false);
  assert.equal(credentialCovers(c, '2', 0), false);
  assert.equal(credentialCovers(c, '1', 0), true);
  assert.equal(credentialCovers(c, '1', 40_000), false);
});

test('quando baixar os rostos', () => {
  assert.equal(needsFaces(1, false, 5, 1000, now, 50), true);
  assert.equal(needsFaces(0, true, 5, 1000, now, 50), true);
  assert.equal(needsFaces(0, false, 0, 1000, now, 50), true);
  assert.equal(needsFaces(0, false, 5, 900, now, 50), true);
  assert.equal(needsFaces(0, false, 5, 990, now, 50), false);
});
