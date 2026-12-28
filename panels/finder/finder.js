// Finds where the game keeps its rank: each time the player says what the game shows, only the addresses that
// agree with every answer so far are kept.
const FROM = 0x7E0000, SIZE = 0x2000;
const WAYS = {
  "rank": (n) => n,
  "rank - 1": (n) => n - 1,
  "rank x 2": (n) => 2 * n,
  "(rank - 1) x 2": (n) => 2 * (n - 1),
  "decimal digits": (n) => (Math.floor(n / 10) << 4) | (n % 10),
};

function narrow(kept, memory, shown) {
  if (!kept) {
    kept = [];
    for (let at = 0; at < memory.length; at++) for (const way of Object.keys(WAYS)) kept.push({ at, way });
  }
  return kept.filter(({ at, way }) => memory[at] === WAYS[way](shown));
}
