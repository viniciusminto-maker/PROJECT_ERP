import { test } from 'node:test';
import assert from 'node:assert/strict';
import { WEEKDAYS, screenBox, whenWas } from './timeClock.ts';
import { brDate, timeWithSeconds } from './dates.ts';

test('date and time with seconds', () => {
  const d = new Date(2026, 10, 6, 7, 5, 9);
  assert.equal(brDate(d), '06/11/2026');
  assert.equal(timeWithSeconds(d), '07:05:09');
  assert.equal(WEEKDAYS[d.getDay()], 'sexta-feira');
});

test('when the last punch was', () => {
  const today = new Date(2026, 10, 16, 15, 0, 0);
  assert.equal(whenWas(new Date(2026, 10, 16, 8, 3).toISOString(), today), 'hoje às 08:03');
  assert.equal(whenWas(new Date(2026, 10, 15, 22, 40).toISOString(), today), 'ontem às 22:40');
  assert.equal(whenWas(new Date(2026, 10, 10, 9, 0).toISOString(), today), '10/11/2026 às 09:00');
});

test('face box on screen (mirrored, halfway between contain and cover)', () => {
  assert.equal(screenBox(null, { w: 100, h: 100 }), null);
  assert.equal(screenBox({ x: 0, y: 0, w: 10, h: 10, vw: 100, vh: 100 }, { w: 0, h: 0 }), null);
  // video the same size as the screen: scale 1, only mirrors on the x axis
  assert.deepEqual(
    screenBox({ x: 10, y: 20, w: 30, h: 40, vw: 100, vh: 100 }, { w: 100, h: 100 }),
    {
      left: 60,
      top: 20,
      width: 30,
      height: 40,
    },
  );
  // screen 200x100, video 100x100: contain 1, cover 2 → scale 1.5
  assert.deepEqual(screenBox({ x: 0, y: 0, w: 10, h: 10, vw: 100, vh: 100 }, { w: 200, h: 100 }), {
    left: 200 - (25 + 15),
    top: -25,
    width: 15,
    height: 15,
  });
});
