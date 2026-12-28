const COURSES = ["Mute City I","Big Blue","Sand Ocean","Death Wind I","Silence","Mute City II","Port Town I","Red Canyon I","White Land I","White Land II","Mute City III","Death Wind II","Port Town II","Red Canyon II","Fire Field"];
const FULL_POWER = 2048, ROAD = 170, MACHINES = 8, TOO_FAR = 900;
const NAMES = ["state","stage","course","points","power","speed","heading","boosts","lap","rank","race","league","point","otherLap","otherRank","safeRank","end"];
const $ = (id) => document.getElementById(id);
const canvas = $("map"), pen = canvas.getContext("2d");
let now = null, course = null, machines = [], view = 0;

const racing = () => now && now.state === 2;

function draw() {
  if (view === 2) return check();
  if (view === 3) return;
  const ratio = devicePixelRatio || 1, w = canvas.clientWidth, h = canvas.clientHeight;
  if (!w || !h) return;
  if (canvas.width !== Math.round(w * ratio) || canvas.height !== Math.round(h * ratio)) {
    canvas.width = Math.round(w * ratio); canvas.height = Math.round(h * ratio);
  }
  pen.setTransform(ratio, 0, 0, ratio, 0, 0);
  pen.clearRect(0, 0, w, h);
  if (!course || !racing() || !machines.length) {
    pen.fillStyle = "#8d7cc4"; pen.font = "600 15px sans-serif"; pen.textAlign = "center";
    pen.fillText("The course shows when the race starts", w / 2, h / 2);
    return;
  }
  const { box, points } = course, me = place(course, machines[0].x, machines[0].y);
  const angle = (now.heading * 2 * Math.PI) / 192;
  let scale = Math.min(w / (box.right - box.left + 2 * ROAD), h / (box.bottom - box.top + 2 * ROAD));
  if (view === 0) {
    pen.translate(w / 2 - ((box.left + box.right) / 2) * scale, h / 2 - ((box.top + box.bottom) / 2) * scale);
    pen.scale(scale, scale);
  } else {
    // Close view: the machine points up, the road ahead comes down.
    scale = Math.max(w, h) / 2200;
    pen.translate(w / 2, h * 0.7); pen.scale(scale, scale); pen.rotate(-angle); pen.translate(-me.x, -me.y);
  }
  const line = new Path2D();
  points.forEach((p, i) => (i ? line.lineTo(p.x, p.y) : line.moveTo(p.x, p.y)));
  line.closePath();
  pen.lineJoin = pen.lineCap = "round";
  const road = Math.max(ROAD, 7 / scale);
  pen.strokeStyle = "#5fd0ff"; pen.lineWidth = road + 4 / scale; pen.stroke(line);
  pen.strokeStyle = "#39335f"; pen.lineWidth = road; pen.stroke(line);
  const a = points[0], b = points[1], along = Math.atan2(b.y - a.y, b.x - a.x);
  pen.save(); pen.translate(a.x, a.y); pen.rotate(along); pen.fillStyle = "#ffffff";
  pen.fillRect(-1.5 / scale, -road / 2, 3 / scale, road); pen.restore();
  machines.slice(1).forEach((m) => {
    if (!m.x && !m.y) return;
    const at = place(course, m.x, m.y);
    if (at.far > TOO_FAR) return;
    pen.beginPath(); pen.arc(at.x, at.y, 4 / scale, 0, 7); pen.fillStyle = "#ff7ab8"; pen.fill();
  });
  pen.save(); pen.translate(me.x, me.y); pen.rotate(angle); pen.scale(1 / scale, 1 / scale);
  pen.beginPath(); pen.moveTo(0, -10); pen.lineTo(7, 8); pen.lineTo(0, 4); pen.lineTo(-7, 8); pen.closePath();
  pen.fillStyle = "#ffd23e"; pen.strokeStyle = "#1a1030"; pen.lineWidth = 2.5; pen.stroke(); pen.fill(); pen.restore();
}

/** The numbers as read, to compare with the screen of the game. */
function check() {
  const list = NAMES.map((name) => `${name} ${now ? now[name] : "?"}`).join("   ");
  const cars = machines.map((m, i) => `${i}: ${m.x}, ${m.y}`).join("   ");
  const line = course ? `course read: ${course.points.length} points, start ${course.points[0].x}, ${course.points[0].y}` : "course not read";
  $("check").textContent = `${list}\n\nmachines  ${cars}\n\n${line}`;
}

let asked = false;
function redraw() {
  if (asked) return;
  asked = true;
  requestAnimationFrame(() => { asked = false; draw(); });
}

game.watch(NAMES, (v) => {
  now = v;
  const race = racing();
  $("course").textContent = (race && COURSES[v.course]) || "F-Zero";
  $("lap").textContent = race ? `${Math.min(5, v.lap + 1)}/5` : "–";
  $("speed").textContent = race ? Math.round(v.speed / 10) : 0;
  const part = race ? Math.max(0, Math.min(1, v.power / FULL_POWER)) : 0;
  $("power").firstElementChild.style.transform = `scaleX(${part})`;
  $("power").classList.toggle("low", part < 0.25);
  [...$("boosts").children].forEach((mark, i) => mark.classList.toggle("on", race && i < v.boosts));
  redraw();
}, { rate: 30 });

game.watchMemory([["0x7E0B70", MACHINES * 2], ["0x7E0B90", MACHINES * 2]], ([xs, ys]) => {
  machines = Array.from({ length: MACHINES }, (_, i) => ({ x: u16(xs, i * 2), y: u16(ys, i * 2) }));
  redraw();
}, { rate: 60 });

game.watchMemory([["0x7E1200", 512], ["0x7E1400", 512], ["0x7E00AD", 1]], ([xs, ys, last]) => {
  course = readCourse(xs, ys, last[0]);
  redraw();
}, { rate: 4 });

let shown = 15, kept = null, answers = [];
function showFinder(problem) {
  $("shown").textContent = shown;
  if (problem) { $("found").textContent = problem; return; }
  if (!kept) { $("found").textContent = ""; return; }
  const list = kept.slice(0, 24).map(({ at, way }) => `${(FROM + at).toString(16).toUpperCase()} ${way}`).join("\n");
  $("found").textContent = `ranks given: ${answers.join(", ")}\n${kept.length} left\n${list}`;
}
const press = (id, act) => $(id).addEventListener("click", (event) => { event.stopPropagation(); act(); });
press("less", () => { shown = Math.max(1, shown - 1); showFinder(); });
press("more", () => { shown = Math.min(20, shown + 1); showFinder(); });
press("again", () => { kept = null; answers = []; showFinder(); });
press("confirm", async () => {
  const given = shown;
  try {
    const [memory] = await game.read([[FROM, SIZE]]);
    kept = narrow(kept, memory, given);
    answers.push(given);
    showFinder();
  } catch (error) {
    showFinder(`could not read the memory: ${error.message}`);
  }
});

// Whole course, close view, the numbers, then the search of the rank.
document.body.addEventListener("click", () => {
  view = (view + 1) % 4;
  document.body.classList.toggle("check", view === 2);
  document.body.classList.toggle("find", view === 3);
  redraw();
});
addEventListener("resize", redraw);
game.on("pause", () => document.body.classList.add("asleep"));
game.on("resume", () => document.body.classList.remove("asleep"));
