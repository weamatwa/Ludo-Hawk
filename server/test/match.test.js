import test from "node:test";
import assert from "node:assert/strict";
import { ALONE, SOME, looking, pair, reach, seats } from "../src/match.js";

let n = 0;
const e = (names, rank, since = 0, kind = "solo", version = "4") =>
  ({ id: ++n, version, kind, rank, names: [names].flat(), code: "C" + n, since });

test("four of about the same rank play at once", () => {
  const q = ["a", "b", "c", "d"].map((x, i) => e(x, 5 + i));
  const [m] = pair(q, 100);
  assert.equal(m.host, q[0]);
  assert.deepEqual(m.guests, q.slice(1));
  assert.deepEqual(m.seats, ["a", "b", "c", "d"]);
});

test("far ranks meet only after a while, and then everyone does", () => {
  const q = [e("a", 0), e("b", 0), e("c", 0), e("d", 18)];
  assert.equal(pair(q, 1000).length, 0);
  assert.equal(pair(q, SOME)[0].seats.filter(Boolean).length, 3, "the three near ones, not the far one");
  assert.ok(reach(ALONE) >= 18);
});

test("the closest ones are chosen when more than four wait", () => {
  const q = [e("a", 7), e("b", 10), e("c", 7), e("d", 8), e("f", 7)];
  assert.deepEqual(pair(q, 100)[0].seats, ["a", "c", "f", "d"]);
});

test("a table that isn't full starts after 20 seconds, alone after 30", () => {
  const two = [e("a", 3), e("b", 4)];
  assert.equal(pair(two, SOME - 1).length, 0);
  assert.deepEqual(pair(two, SOME)[0].seats, ["a", "b", null, null]);
  const one = [e("a", 3)];
  assert.equal(pair(one, ALONE - 1).length, 0);
  assert.deepEqual(pair(one, ALONE)[0].seats, ["a", null, null, null]);
});

test("solo and duo, other versions and equal names never share a table", () => {
  const same = [e("Noa", 3), e("noa ", 3), e("c", 3), e("d", 3)];
  assert.equal(pair(same, 0).length, 0);
  assert.equal(pair([e("a", 3), e("b", 3), e("c", 3), e("d", 3, 0, "duo")], 0).length, 0);
  assert.equal(pair([e("a", 3), e("b", 3), e("c", 3), e("d", 3, 0, "solo", "5")], 0).length, 0);
});

test("four strangers in a duo: the strongest with the weakest", () => {
  const q = [e("a", 5, 0, "duo"), e("b", 6, 0, "duo"), e("c", 7, 0, "duo"), e("d", 8, 0, "duo")];
  const s = pair(q, 0)[0].seats;
  assert.deepEqual([s[0], s[2]], ["d", "a"]);
  assert.deepEqual([s[1], s[3]], ["c", "b"]);
});

test("two friends stay partners and are the host, also when they came last", () => {
  const friends = e(["x", "y"], 6, 5, "duo");
  const [m] = pair([e("a", 5, 0, "duo"), e("b", 6, 0, "duo"), friends], 10);
  assert.equal(m.host, friends);
  assert.deepEqual([m.seats[0], m.seats[2]], ["x", "y"]);
  const [two] = pair([e(["p", "q"], 6, 0, "duo"), friends], 10);
  assert.deepEqual(two.seats, ["p", "x", "q", "y"]);
  assert.equal(two.guests[0], friends);
});

test("in a duo one friend is never left out, and three wait as two and one", () => {
  const q = [e(["p", "q"], 6, 0, "duo"), e("a", 6, 0, "duo")];
  assert.equal(pair(q, SOME).length, 0);
  const alone = pair(q, ALONE);
  assert.deepEqual(alone.map((m) => m.seats), [["p", null, "q", null], ["a", null, null, null]]);
  assert.deepEqual(pair([e("a", 1, 0, "duo"), e("b", 2, 0, "duo")], SOME)[0].seats, ["b", null, "a", null]);
});

test("in 2,000 random queues nobody plays twice, no table is too big and nobody waits past 30 seconds", () => {
  let seed = 7;
  const r = (k) => (seed = (seed * 48271) % 2147483647) % k;
  for (let round = 0; round < 2000; round++) {
    const q = Array.from({ length: r(12) }, (_, i) => {
      const duo = r(2) === 1;
      return e(duo && r(3) === 0 ? ["n" + i, "m" + i] : "n" + i, r(19), r(40_000), duo ? "duo" : "solo");
    });
    const now = 40_000;
    const used = new Set();
    for (const m of pair(q, now)) {
      const all = [m.host, ...m.guests];
      const names = all.flatMap((x) => x.names);
      assert.ok(names.length <= 4);
      assert.deepEqual(m.seats.filter(Boolean).sort(), [...names].sort());
      all.forEach((x) => {
        assert.ok(!used.has(x));
        used.add(x);
        assert.equal(x.kind, m.host.kind);
        if (x.names.length === 2) assert.equal(Math.abs(m.seats.indexOf(x.names[0]) - m.seats.indexOf(x.names[1])), 2);
      });
    }
    q.forEach((x) => assert.ok(used.has(x) || now - x.since < ALONE));
  }
});

test("every mode has a queue of its own, and only its people are counted", () => {
  const q = [e("a", 0, 0, "solo", "4Q"), e("b", 0, 0, "solo", "4K"), e("c", 0, 0, "solo", "4Q"), e("d", 0), e(["f", "g"], 0, 0, "duo", "4T")];
  assert.deepEqual(q.map((x) => looking(q, x)), [2, 1, 2, 1, 2]);
  assert.deepEqual(pair(q.slice(0, 4), SOME).map((m) => m.seats.filter(Boolean)), [["a", "c"]]);
});
