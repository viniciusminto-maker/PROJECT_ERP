import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildPunch, punchLocalId } from './punch.ts';
import { PunchStatus } from '../types/punch.ts';
import type { Employee } from '../types/face.ts';
import type { Nr1Reading } from '../types/nr1.ts';

const employee = (nr1: boolean): Employee => ({
  person: { key: 'pk:7', name: 'Ana', descriptors: [], base: [], employments: [] },
  employment: { pk: '7', nr1 },
  recognizedAt: 0,
});

const face: Nr1Reading = {
  mouthCurve: 0.1,
  mouthOpening: 0.2,
  eyeOpening: 0.3,
  browHeight: 0.4,
  foreheadHeight: 0.5,
  browGap: 0.6,
  smileLift: 0.01,
  scale: 2,
  confidence: 0.9,
  samples: 3,
  smileSamples: 1,
  stability: 80,
  serenity: 75,
  summary: { title: 'Feição neutra', detail: 'Leitura registrada no momento do ponto.' },
};

test('local id keeps the app 2.x format and length', () => {
  assert.equal(punchLocalId(1700000000000, 'abcdef0123'), 'rn_1700000000000_abcdef');
});

test('punch of the recognized employee; NR-1 face only when the employment has NR-1 on', () => {
  const input = {
    punchedAt: '2026-11-18T10:00:00.000Z',
    geo: { lat: 1, lng: 2, accuracy: null },
    face,
    now: 5,
    randomHex: '123456789',
    pendingStatus: PunchStatus.Pending,
  };
  assert.deepEqual(buildPunch({ ...input, employee: employee(true) }), {
    localId: 'rn_5_123456',
    pk: '7',
    name: 'Ana',
    punchedAt: '2026-11-18T10:00:00.000Z',
    status: PunchStatus.Pending,
    nsr: null,
    message: null,
    attempts: 0,
    geo: { lat: 1, lng: 2, accuracy: null },
    face,
  });
  assert.equal(buildPunch({ ...input, employee: employee(false) }).face, null);
});
