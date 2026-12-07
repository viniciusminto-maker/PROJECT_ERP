import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readQrContent, pairingProblem } from './qr.ts';
import { syncClock, punchTime } from './clock.ts';

const TOKEN = 'dvc_' + 'a1'.repeat(32);

test('panel QR (JSON)', () => {
  assert.deepEqual(
    readQrContent(JSON.stringify({ v: 1, base: 'https://x.ts.net/', deviceToken: TOKEN })),
    { base: 'https://x.ts.net', token: TOKEN },
  );
});

test('bare token and link with token', () => {
  assert.deepEqual(readQrContent(TOKEN), { base: '', token: TOKEN });
  assert.deepEqual(readQrContent('https://x.ts.net/api/qr?t=' + TOKEN), {
    base: 'https://x.ts.net',
    token: TOKEN,
  });
  assert.equal(readQrContent('qualquer coisa'), null);
});

test('pareamento recusa http e token errado', () => {
  assert.match(pairingProblem({ base: 'http://192.168.0.1:3000', token: TOKEN }) ?? '', /http/);
  assert.match(pairingProblem({ base: 'https://x', token: 'abc' }) ?? '', /dvc_/);
  assert.equal(pairingProblem({ base: 'https://x.ts.net', token: TOKEN }), null);
});

test('punch time uses the server offset', () => {
  const r = syncClock(10_000, 1_000, 1_200); // server 10 s ahead, 200 ms round trip
  assert.equal(r.offsetMs, 8_900);
  const h = punchTime(r, 2_000);
  assert.equal(h.iso, new Date(10_900).toISOString());
  assert.equal(h.suspicious, false);
  assert.equal(punchTime({ offsetMs: 600_000, measuredAt: 0 }, 0).suspicious, true);
});
