import { test } from 'node:test';
import assert from 'node:assert/strict';
import { closestOther, filterPeople, PhotoFilter, type HrPerson } from './hr.ts';
import { hrPersonFromApi } from '../api/hr/mapper.ts';
import type { Person } from '../types/face.ts';

const hrPerson = (id: number, name: string, extra: Partial<HrPerson> = {}): HrPerson => ({
  id: String(id),
  name,
  hasFace: false,
  hasDescriptor: false,
  ...extra,
});

test('search by name/badge and photo filter', () => {
  const all = [
    hrPerson(1, 'Ana Souza', { badge: 10, hasFace: true }),
    hrPerson(2, 'Bruno Lima', { badge: '20' }),
    hrPerson(3, 'Carla Ana', { badge: 30 }),
  ];
  const hasPhoto = (person: HrPerson) => person.hasFace || person.id === '3';
  const ids = (list: HrPerson[]) => list.map((person) => person.id);
  assert.deepEqual(ids(filterPeople(all, '', PhotoFilter.All, hasPhoto)), ['1', '2', '3']);
  assert.deepEqual(ids(filterPeople(all, ' ANA ', PhotoFilter.All, hasPhoto)), ['1', '3']);
  assert.deepEqual(ids(filterPeople(all, '20', PhotoFilter.All, hasPhoto)), ['2']);
  assert.deepEqual(ids(filterPeople(all, '', PhotoFilter.WithPhoto, hasPhoto)), ['1', '3']);
  assert.deepEqual(ids(filterPeople(all, '', PhotoFilter.WithoutPhoto, hasPhoto)), ['2']);
  const many = Array.from({ length: 350 }, (_, i) => hrPerson(i, 'X'));
  assert.equal(filterPeople(many, '', PhotoFilter.All, hasPhoto).length, 300);
});

test('people list item: API field names only in the mapper', () => {
  assert.deepEqual(
    hrPersonFromApi({
      id: 12,
      name: 'Ana',
      badge: 7,
      jobTitle: 'Op',
      payrollCode: '5',
      hasFace: true,
      hasDescriptor: false,
    }),
    {
      id: '12',
      name: 'Ana',
      badge: 7,
      role: 'Op',
      payroll: '5',
      hasFace: true,
      hasDescriptor: false,
    },
  );
  assert.deepEqual(hrPersonFromApi({ id: 3, name: 'Bia', badge: null, jobTitle: null }), {
    id: '3',
    name: 'Bia',
    hasFace: false,
    hasDescriptor: false,
  });
});

test('closest person, other than the given one', () => {
  const person = (key: string, pk: string, value: number): Person => ({
    key,
    name: key,
    descriptors: [[value]],
    base: [],
    employments: [{ pk }],
  });
  const people = [person('a', '1', 0.5), person('b', '2', 0.1), person('c', '3', 0.9)];
  const score = (sample: number[], list: number[][]) =>
    Math.min(...list.map((item) => Math.abs((item[0] ?? 0) - (sample[0] ?? 0))));
  const closest = closestOther(people, '2', [[0], [0.45]], score);
  assert.equal(closest?.person.key, 'a');
  assert.ok(Math.abs((closest?.distance ?? 1) - 0.05) < 1e-9);
  assert.equal(closestOther([], '2', [[0]], score), undefined);
});
