import { test } from 'node:test';
import assert from 'node:assert/strict';
import { defined, isObject, listOf, optional, parseJson } from './object.ts';

test('isObject: plain objects only', () => {
  assert.equal(isObject({ a: 1 }), true);
  assert.equal(isObject([]), false);
  assert.equal(isObject(null), false);
  assert.equal(isObject('x'), false);
});

test('parseJson never throws', () => {
  assert.deepEqual(parseJson('{"a":1}'), { a: 1 });
  assert.equal(parseJson('not json'), undefined);
  assert.equal(parseJson('null'), null);
});

test('defined drops absent fields, optional turns null into absent, listOf keeps only lists', () => {
  assert.deepEqual(defined({ a: 1, b: undefined, c: null }), { a: 1, c: null });
  assert.equal(optional(null), undefined);
  assert.equal(optional(0), 0);
  assert.deepEqual(listOf([1, 2]), [1, 2]);
  assert.deepEqual(listOf(null), []);
  assert.deepEqual(listOf(undefined), []);
});
