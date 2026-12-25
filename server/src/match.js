// Who plays with whom. No network and no clock in here, so the rules can be tested alone.
//
// An entry is one connection that waits: { id, version, kind: "solo" | "duo", rank, names, code, since }.
// `names` has one name, or two for friends who look for another duo together. `code` is the room this entry opens (or,
// for two friends, already has) if it becomes the host.

export const SOME = 20_000; // after this long a table that isn't full is good enough
export const ALONE = 30_000; // after this long computer players take all the other seats

/** How many ranks apart two players may be, when the one who waits longer has waited `ms`: anyone after 30 s. */
export function reach(ms) {
  return 3 + Math.floor(ms / 2000);
}

const key = (name) => name.trim().toLowerCase();

function fits(group, now) {
  const names = group.flatMap((e) => e.names.map(key));
  if (new Set(names).size !== names.length) return false; // two Noas at one table: nobody could tell them apart
  const ranks = group.map((e) => e.rank);
  const longest = Math.max(...group.map((e) => now - e.since));
  return Math.max(...ranks) - Math.min(...ranks) <= reach(longest);
}

/** The group around `first` with exactly `people` players whose ranks are closest together, or null. */
function group(first, others, people, now) {
  let best = null;
  let bestSpread = Infinity;
  const near = [...others].sort((a, b) => Math.abs(a.rank - first.rank) - Math.abs(b.rank - first.rank)).slice(0, 10);
  const add = (chosen, size, from) => {
    if (size === people) {
      const ranks = chosen.map((e) => e.rank);
      const spread = Math.max(...ranks) - Math.min(...ranks);
      if (spread < bestSpread && fits(chosen, now)) {
        best = chosen;
        bestSpread = spread;
      }
      return;
    }
    for (let i = from; i < near.length; i++) {
      if (size + near[i].names.length <= people) add([...chosen, near[i]], size + near[i].names.length, i + 1);
    }
  };
  add([first], first.names.length, 0);
  return best;
}

/** The four seats, null for a computer player. In a duo, seats 0 and 2 are partners, and 1 and 3. */
export function seats(kind, entries) {
  if (kind === "solo") {
    const names = entries.flatMap((e) => e.names);
    return [0, 1, 2, 3].map((i) => names[i] ?? null);
  }
  const friends = entries.filter((e) => e.names.length === 2).map((e) => e.names);
  const single = entries.filter((e) => e.names.length === 1).sort((a, b) => b.rank - a.rank).map((e) => e.names[0]);
  const pairs = friends;
  // the strongest with the weakest, so the two sides are even
  while (single.length > 0) pairs.push([single.shift(), single.pop() ?? null]);
  const [a, b = [null, null]] = pairs;
  return [a[0], b[0], a[1], b[1]];
}

/** Takes everyone who can play now out of the queue: a list of { host, guests, seats }. */
export function pair(queue, now) {
  const out = [];
  const waiting = [...queue].sort((a, b) => a.since - b.since);
  for (let i = 0; i < waiting.length; i++) {
    const first = waiting[i];
    if (!first) continue;
    const others = waiting.filter((e, j) => e && j !== i && e.kind === first.kind && e.version === first.version);
    const waited = now - first.since;
    let found = group(first, others, 4, now);
    if (!found && waited >= SOME) {
      if (first.kind === "solo") found = group(first, others, 3, now) ?? group(first, others, 2, now);
      else if (first.names.length === 1) found = group(first, others.filter((e) => e.names.length === 1), 2, now);
    }
    if (!found && waited >= ALONE) found = [first];
    if (!found) continue;
    for (const e of found) waiting[waiting.indexOf(e)] = null;
    // friends have their room already, so the others come to them
    const host = found.find((e) => e.names.length === 2) ?? first;
    out.push({ host, guests: found.filter((e) => e !== host), seats: seats(first.kind, found) });
  }
  return out;
}

// How many people look for the same as this entry, itself too. The version also names the mode: "4" is Ranked, and
// "4C", "4T", "4K" and "4Q" are Classic, 2v2, Knockout and Quick.
export function looking(queue, entry) {
  return queue.filter((e) => e.kind === entry.kind && e.version === entry.version)
    .reduce((sum, e) => sum + e.names.length, 0);
}
