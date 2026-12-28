// The course as the game keeps it: a closed line of points that the rivals follow. The world is 8192 by 4096 and
// goes round: a point past an edge comes back on the other side.
const WIDTH = 0x2000, HEIGHT = 0x1000;
const u16 = (data, at) => data[at] | (data[at + 1] << 8);

/** The shortest way from a to b in a world that goes round. */
const step = (a, b, size) => ((((b - a) % size) + size * 1.5) % size) - size / 2;

/** The points one after the other without a jump at the edges, null when they do not make a course. */
function readCourse(xs, ys, last) {
  const points = [];
  for (let i = 0; i <= last && i < 256; i++) {
    const x = u16(xs, i * 2), y = u16(ys, i * 2);
    if (x >= WIDTH || y >= HEIGHT) return null;
    const before = points[points.length - 1];
    if (!before) points.push({ x, y });
    else points.push({ x: before.x + step(before.x, x, WIDTH), y: before.y + step(before.y, y, HEIGHT) });
  }
  if (points.length < 4) return null;
  // The sources do not say the same of the last point: it is left out when it is far from the one before.
  const gap = (a, b) => Math.hypot(b.x - a.x, b.y - a.y);
  const gaps = points.slice(1).map((p, i) => gap(points[i], p)).sort((a, b) => a - b);
  const end = points.length - 1;
  if (gap(points[end - 1], points[end]) > 4 * gaps[gaps.length >> 1] + 256) points.pop();
  const box = { left: Infinity, right: -Infinity, top: Infinity, bottom: -Infinity };
  for (const p of points) {
    box.left = Math.min(box.left, p.x); box.right = Math.max(box.right, p.x);
    box.top = Math.min(box.top, p.y); box.bottom = Math.max(box.bottom, p.y);
  }
  return { points, box };
}

/** A machine at (x, y), moved to the side of the world where the course is drawn, and how far it is from the course. */
function place(course, x, y) {
  let best = null;
  for (const p of course.points) {
    const at = { x: p.x + step(p.x, x, WIDTH), y: p.y + step(p.y, y, HEIGHT) };
    at.far = Math.hypot(at.x - p.x, at.y - p.y);
    if (!best || at.far < best.far) best = at;
  }
  return best;
}
