import { test } from 'node:test';
import assert from 'node:assert/strict';
import { loadPdf, DEVICE_DISCONNECTED } from './pdfLoader.ts';
import { RequestError } from '../api/request.ts';

const session = { base: 'https://x', token: 't' };
const file = { base64: 'AA', name: 'a.pdf' };

test('without a paired device the loader says the device is disconnected', async () => {
  await assert.rejects(
    loadPdf(null, async () => file),
    { message: DEVICE_DISCONNECTED },
  );
});

test('online answer is returned as is', async () => {
  assert.deepEqual(await loadPdf(session, async () => file), file);
});

test('offline uses the copy, or the offline message when there is none', async () => {
  const offline = async () => {
    throw RequestError.network();
  };
  const copy = { base64: 'BB', name: 'b.pdf' };
  assert.deepEqual(await loadPdf(session, offline, { cached: async () => copy }), copy);
  await assert.rejects(
    loadPdf(session, offline, { cached: async () => null, offlineMessage: 'sem internet' }),
    { message: 'sem internet' },
  );
  await assert.rejects(
    loadPdf(
      session,
      async () => {
        throw new Error('outro');
      },
      { offlineMessage: 'sem internet' },
    ),
    { message: 'outro' },
  );
});
