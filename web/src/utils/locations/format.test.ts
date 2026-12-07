import { test } from "node:test";
import assert from "node:assert/strict";
import {
  clocksByDay,
  day,
  hasLocation,
  initialFilter,
  isoD,
  outsideFilter,
  pad,
  time,
  type PersonData,
} from "./format.ts";

test("pad, isoD, day e time", () => {
  assert.equal(pad(3), "03");
  const d = new Date(2026, 1, 7, 9, 5);
  assert.equal(isoD(d), "2026-02-07");
  assert.equal(day(d), "07/02/2026");
  assert.equal(time(d.toISOString()), "09:05");
});

test("initialFilter vai do dia 1 até hoje", () => {
  const f = initialFilter();
  assert.match(f.from, /^\d{4}-\d{2}-01$/);
  assert.equal(f.until, isoD(new Date()));
  assert.equal(f.outside, false);
});

test("hasLocation", () => {
  assert.equal(hasLocation({ lat: 0 }), true);
  assert.equal(hasLocation({ lat: null }), false);
  assert.equal(hasLocation({}), false);
});

const data: PersonData = {
  person: { name: "A", badge: 1 },
  points: [
    { at: "2026-02-07T08:00:00", outside: true },
    { at: "2026-02-07T12:00:00" },
    { at: "2026-02-08T08:00:00" },
  ],
  signatures: [{ at: "2026-02-07T00:00:00", title: "T", outside: false }],
};

test("outsideFilter", () => {
  assert.equal(outsideFilter(null, true), null);
  assert.equal(outsideFilter({ d: data }, false)?.points.length, 3);
  const r = outsideFilter({ d: data }, true);
  assert.equal(r?.points.length, 1);
  assert.equal(r?.signatures.length, 0);
});

test("clocksByDay agrupa por dia com a chave do marcador", () => {
  const m = clocksByDay(data.points);
  assert.deepEqual([...m.keys()], ["2026-02-07", "2026-02-08"]);
  assert.deepEqual(
    m.get("2026-02-07")?.map((x) => x.k),
    ["p0", "p1"],
  );
  assert.equal(clocksByDay(undefined).size, 0);
});
