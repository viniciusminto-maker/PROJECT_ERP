import { test } from 'node:test';
import assert from 'node:assert/strict';
import { initials } from './text.ts';

test('initials: default avatar style (upper case, 2 letters)', () => {
  assert.equal(initials('maria da silva'), 'MD');
  assert.equal(initials('  joão  '), 'JO');
  assert.equal(initials(''), '?');
});

test('initials: HR thumbnail style keeps the original case and one letter for a single word', () => {
  const thumbnail = { singleWordLetters: 1, upperCase: false };
  assert.equal(initials('Maria da Silva', thumbnail), 'Md');
  assert.equal(initials('Ana', thumbnail), 'A');
  assert.equal(initials('MARIA DA SILVA', thumbnail), 'MD');
});
