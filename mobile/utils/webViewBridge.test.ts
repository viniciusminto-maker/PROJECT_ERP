import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bridgeCall, parseBridgeMessage } from './webViewBridge.ts';

test('bridgeCall calls the page function only when it exists', () => {
  assert.equal(
    bridgeCall('__signature', { action: 'clear' }),
    'window.__signature && window.__signature({"action":"clear"}); true;',
  );
});

test('parseBridgeMessage never throws', () => {
  assert.deepEqual(parseBridgeMessage('{"ok":true}'), { ok: true });
  assert.equal(parseBridgeMessage('not json'), null);
  assert.equal(parseBridgeMessage('[1]'), null);
  assert.equal(parseBridgeMessage('null'), null);
  assert.equal(parseBridgeMessage('"text"'), null);
});
