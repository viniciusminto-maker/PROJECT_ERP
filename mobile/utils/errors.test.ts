import { test } from 'node:test';
import assert from 'node:assert/strict';
import { errorMessage } from './errors.ts';

test('errorMessage: message of an Error, text of anything else', () => {
  assert.equal(errorMessage(new Error('falhou')), 'falhou');
  assert.equal(errorMessage('texto'), 'texto');
  assert.equal(errorMessage(42), '42');
});
