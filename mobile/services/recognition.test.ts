// Recognition rules (the same as app 2.x). Run: npm test
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  BadReadingReason,
  Confirmer,
  DecisionType,
  RECOGNIZE_THRESHOLD,
  groupPeople,
  cpfCandidates,
  readDescriptors,
  normalize,
  pct,
  recognizeLocal,
  type Descriptor,
  type Person,
} from './recognition.ts';
import { employmentFromApi, toLocalFace } from '../api/faces/mapper.ts';

// SYNTHETIC faces (fixed pseudo-random numbers), nothing real
function face(seed: number): Descriptor {
  let s = seed;
  return Array.from({ length: 128 }, () => {
    s = (s * 16807) % 2147483647;
    return s / 2147483647 - 0.5;
  });
}
const near = (d: Descriptor, k: number, amplitude = 0.004): Descriptor =>
  d.map((x, i) => x + Math.sin(i * 7 + k) * amplitude);
const person = (key: string, base: Descriptor): Person => ({
  key,
  name: key,
  descriptors: [base, near(base, 1), near(base, 2)].map(normalize),
  base: [normalize(base)],
  employments: [{ pk: key }],
});

const ana = person('ana', face(11));
const bia = person('bia', face(97));

test('recognizes the right person with a margin to the second', () => {
  const r = recognizeLocal(near(face(11), 3), [ana, bia]);
  assert.equal(r.matched, true);
  assert.equal(r.best?.person.key, 'ana');
  assert.ok((r.best?.distance ?? 1) <= RECOGNIZE_THRESHOLD);
});

test('unknown face is not recognized', () => {
  const r = recognizeLocal(face(5555), [ana, bia]);
  assert.equal(r.matched, false);
});

test('twins (two almost equal registrations) are not recognized: they become look-alikes to confirm by CPF', () => {
  const twin = person('gemea', near(face(11), 9, 0.002));
  const r = recognizeLocal(near(face(11), 3), [ana, twin]);
  assert.equal(r.matched, false);
  assert.equal(r.similar.length, 2);
  assert.deepEqual(
    cpfCandidates(r)
      .map((p) => p.key)
      .sort(),
    ['ana', 'gemea'],
  );
});

test('pct turns distance into percentage like app 2.x', () => {
  assert.equal(pct(0.25), 75);
  assert.equal(pct(1.5), 0);
});

test('readDescriptors accepts a vector, a list of vectors and JSON text; ignores the rest', () => {
  const v = face(1);
  assert.equal(readDescriptors(v).length, 1);
  assert.equal(readDescriptors([v, v]).length, 2);
  assert.equal(readDescriptors(JSON.stringify([v])).length, 1);
  assert.equal(readDescriptors('lixo').length, 0);
  assert.equal(readDescriptors([1, 2, 3]).length, 0);
});

test('two employments (same group) become one person with two employments', () => {
  const f1 = toLocalFace({ employeeId: 10, name: 'Ana', group: 'x', descriptor: [face(11)] });
  const f2 = toLocalFace({ employeeId: 20, name: 'Ana', group: 'x', descriptor: [face(11)] });
  const f3 = toLocalFace({ employeeId: 30, name: 'Bia', descriptor: [face(97)] });
  const ps = groupPeople([f1, f2, f3]);
  assert.equal(ps.length, 2);
  assert.deepEqual(
    ps.find((p) => p.key === 'g:x')?.employments.map((v) => v.pk),
    ['10', '20'],
  );
});

test('Confirmer: needs 2 consecutive readings of the same person', () => {
  let t = 1000;
  const c = new Confirmer(() => t);
  const reading = (d: Descriptor) => ({ descriptor: d, score: 0.9, width: 120 });
  assert.equal(c.read(reading(near(face(11), 3)), [ana, bia]).type, DecisionType.Confirming);
  t += 300;
  const d = c.read(reading(near(face(11), 4)), [ana, bia]);
  assert.equal(d.type, DecisionType.Recognized);
  assert.equal(d.type === DecisionType.Recognized && d.person.key, 'ana');
});

test('Confirmer: a far or blurred face does not count', () => {
  const c = new Confirmer();
  assert.deepEqual(c.read({ descriptor: face(11), score: 0.9, width: 40 }, [ana]), {
    type: DecisionType.BadReading,
    reason: BadReadingReason.TooFar,
  });
  assert.deepEqual(c.read({ descriptor: face(11), score: 0.3, width: 120 }, [ana]), {
    type: DecisionType.BadReading,
    reason: BadReadingReason.LowLight,
  });
});

test('Confirmer: readings more than 2.5 s apart restart the count', () => {
  let t = 0;
  const c = new Confirmer(() => t);
  c.read({ descriptor: near(face(11), 3), score: 0.9, width: 120 }, [ana, bia]);
  t += 3000;
  assert.equal(
    c.read({ descriptor: near(face(11), 4), score: 0.9, width: 120 }, [ana, bia]).type,
    DecisionType.Confirming,
  );
});

test('face mapper: API employment fields become app fields', () => {
  assert.deepEqual(
    employmentFromApi({
      employeeId: 7,
      payrollCode: '12',
      badge: 3,
      company: 'ACME',
      link: '2',
      nr1: true,
      cnpj: '1',
      jobTitle: 'Op',
    }),
    {
      pk: '7',
      payroll: '12',
      badge: 3,
      company: 'ACME',
      number: '2',
      nr1: true,
      cnpj: '1',
      role: 'Op',
    },
  );
  const local = toLocalFace({
    employeeId: 5,
    name: 'Ana',
    payrollCode: '9',
    descriptor: JSON.stringify([face(3)]),
    baseSamples: 4,
  });
  assert.equal(local.name, 'Ana');
  assert.equal(local.baseCount, 1);
  assert.deepEqual(local.employments, [
    { pk: '5', payroll: '9', badge: null, company: null, nr1: false },
  ]);
});
