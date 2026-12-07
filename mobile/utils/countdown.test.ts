import { test } from 'node:test';
import assert from 'node:assert/strict';
import { countdownStep } from './countdown.ts';

test('countdown ticks down to zero and ends once there', () => {
  assert.deepEqual(countdownStep(4, 4), { remaining: 3, fraction: 0.75, done: false });
  assert.deepEqual(countdownStep(1, 4), { remaining: 0, fraction: 0, done: true });
  assert.deepEqual(countdownStep(0, 4), { remaining: 0, fraction: 0, done: true });
  assert.deepEqual(countdownStep(1, 0), { remaining: 0, fraction: 0, done: true });
});
