import { test } from 'node:test';
import assert from 'node:assert/strict';
import { nr1ToApi, storedNr1, type Nr1Api } from './nr1.ts';
import type { Nr1Reading } from '../../types/nr1.ts';

const reading: Nr1Reading = {
  mouthCurve: 0.1,
  mouthOpening: 0.2,
  eyeOpening: 0.3,
  browHeight: 0.4,
  foreheadHeight: 0.5,
  browGap: null,
  smileLift: 0.02,
  scale: 2,
  confidence: 0.8,
  samples: 5,
  smileSamples: 2,
  stability: 90.5,
  serenity: null,
  summary: { title: 'Feição neutra', detail: 'Leitura registrada no momento do ponto.' },
};

/** the "face" object exactly as the server received it before the app names changed */
const api: Nr1Api = {
  bocaCurvaRel: 0.1,
  bocaAbertRel: 0.2,
  olhoRel: 0.3,
  sobraRel: 0.4,
  sobRel: 0.5,
  rugaRel: null,
  sorriso: 0.02,
  regua: 2,
  confianca: 0.8,
  amostras: 5,
  sorrisoAmostras: 2,
  estabilidade: 90.5,
  serenidade: null,
  quadro: { titulo: 'Feição neutra', detalhe: 'Leitura registrada no momento do ponto.' },
};

test('nr1ToApi: the same keys and values the server always received', () => {
  assert.deepEqual(nr1ToApi(reading), api);
  assert.deepEqual(Object.keys(nr1ToApi(reading)), Object.keys(api));
});

test('storedNr1: reads the new reading and the old object with the server keys', () => {
  assert.deepEqual(storedNr1(reading), reading);
  assert.deepEqual(storedNr1(api), reading);
  assert.deepEqual(nr1ToApi(storedNr1(api)!), api);
  assert.equal(storedNr1(null), null);
  assert.equal(storedNr1(undefined), null);
  assert.equal(storedNr1([1, 2]), null);
  assert.equal(storedNr1({ other: 1 }), null);
});

test('an old stored object without some keys is sent without them, as before', () => {
  const { quadro: _quadro, rugaRel: _rugaRel, ...partial } = api;
  assert.deepEqual(JSON.parse(JSON.stringify(nr1ToApi(storedNr1(partial)!))), partial);
});
