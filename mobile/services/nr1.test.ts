import { test } from 'node:test';
import assert from 'node:assert/strict';
import { sample, stability, measurements, score, reading } from './nr1.ts';

// 68 landmarks of a SYNTHETIC neutral face (approximate geometry, in pixels), as the engine sends them: x0,y0,x1,y1...
function neutralFace(smile = 0): number[] {
  const p: [number, number][] = Array.from({ length: 68 }, () => [100, 100]);
  const set = (i: number, x: number, y: number) => (p[i] = [x, y]);
  set(19, 80, 70);
  set(24, 120, 70);
  set(21, 95, 72);
  set(22, 105, 72);
  set(36, 70, 90);
  set(37, 76, 86);
  set(38, 82, 86);
  set(39, 88, 90);
  set(40, 82, 93);
  set(41, 76, 93);
  set(42, 112, 90);
  set(43, 118, 86);
  set(44, 124, 86);
  set(45, 130, 90);
  set(46, 124, 93);
  set(47, 118, 93);
  set(48, 82, 140 - smile);
  set(54, 118, 140 - smile);
  set(51, 100, 135);
  set(57, 100, 147);
  set(62, 100, 139);
  return p.flat();
}

test('measures need the 68 landmarks', () => {
  assert.equal(measurements([1, 2, 3]), null);
  assert.ok(measurements(neutralFace()));
});

test('a smile raises the serenity', () => {
  const neutral = score(measurements(neutralFace()))!;
  const happy = score(measurements(neutralFace(4)))!;
  assert.ok(happy.serenity > neutral.serenity);
  assert.ok(neutral.serenity >= 0 && neutral.serenity <= 100);
});

test('stability: equal readings = 100, one reading = null', () => {
  assert.equal(stability([80, 80, 80]), 100);
  assert.equal(stability([80]), null);
  assert.ok((stability([40, 95, 30, 90]) ?? 100) < 60);
});

test('reading carries the means, the stability and the summary; no samples = null', () => {
  assert.equal(reading([]), null);
  const a = [sample(neutralFace(), 0.9)!, sample(neutralFace(), 0.8)!];
  const p = reading(a)!;
  assert.equal(p.samples, 2);
  assert.equal(p.confidence, 0.8);
  assert.equal(p.scale, 2);
  assert.ok(typeof p.eyeOpening === 'number');
  assert.equal(p.stability, 100);
  assert.deepEqual(p.summary, {
    title: 'Feição neutra e estável',
    detail: 'Rosto firme e tranquilo durante a contagem — soma para o índice NR-1.',
  });
});

test('reading of a single sample: "Leitura única", no stability', () => {
  const p = reading([sample(neutralFace(), 0.5)!])!;
  assert.equal(p.samples, 1);
  assert.equal(p.stability, null);
  assert.equal(p.summary?.title, 'Leitura única');
});
