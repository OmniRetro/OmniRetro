const $ = (id) => document.getElementById(id);
const FR = /^fr/i.test(navigator.language);
const TEXT = FR
  ? { fill: "Remplir", none: "Vos objets s'afficheront ici.", wait: "Fermez d'abord le menu ou le dialogue.", off: "Triches désactivées.", failed: "Changement refusé : ", full: "Vos cœurs sont déjà pleins." }
  : { fill: "Refill", none: "Your items will show here.", wait: "Close the menu or the dialogue first.", off: "Cheats are off.", failed: "Change refused: ", full: "Your hearts are already full." };
const DUNGEON = 7, OVERWORLD = 9, BOMBS = 3, BOTTLE = 15, FULL_REFILL = 160;
const SHOVEL = 1;
let now = null, bag = null, shape = "";

/** Link walks around: no menu, dialogue or door, when the game would redraw or lose what is written. */
const free = () => now && (now.module === DUNGEON || now.module === OVERWORLD) && now.step === 0;

/** What the player owns: one entry an item, one for each bottle. `bag` is the save from the bow (0) to the bottles (28 on). */
function owned() {
  if (!bag) return [];
  const list = [];
  ITEMS.forEach((item, at) => {
    if (at === BOTTLE) {
      for (let n = 1; n <= 4; n++) if (bag[27 + n]) list.push({ item, at, bottle: n, look: bag[27 + n] });
    } else if (bag[at]) list.push({ item, at, bottle: 0, look: at === BOMBS ? 1 : bag[at] });
  });
  return list;
}

const isHeld = (o) => now && now.cursor === o.at + 1 && (!o.bottle || now.bottle === o.bottle);

function label(o) {
  if (o.bottle) return `${FR ? o.item.fr : o.item.en} ${o.bottle}`;
  if (o.item.id === "flute" && o.look === SHOVEL) return FR ? "Pelle" : "Shovel";
  return FR ? o.item.fr : o.item.en;
}

function say(text) {
  $("say").textContent = text;
  clearTimeout(say.timer);
  say.timer = setTimeout(() => { $("say").textContent = ""; }, 3000);
}

async function change(name, numbers) {
  if (!free()) return say(TEXT.wait);
  try { await game.change(name, numbers); } catch (error) {
    say(error.message === "cheats are off" ? TEXT.off : TEXT.failed + error.message);
  }
}

/** The same as the menu of the game does: the place, the item in hand, and the picture of the item box. */
function take(o) {
  const tiles = o.item.tiles[o.look];
  if (!tiles) return say(TEXT.failed + o.look);
  const numbers = { cursor: o.at + 1, held: o.item.held, box1: tiles[0], box2: tiles[1], box3: tiles[2], box4: tiles[3], drawHud: 1 };
  if (o.bottle) numbers.bottle = o.bottle;
  change("item", numbers);
}

function showItems() {
  const list = owned(), box = $("items");
  const key = list.map((o) => `${o.at}.${o.bottle}.${o.look}`).join() + `|${innerWidth}x${innerHeight}`;
  if (key !== shape) {
    shape = key;
    box.textContent = "";
    if (!list.length) box.textContent = TEXT.none;
    // The number of columns that gives the squarest buttons.
    let columns = 1, best = Infinity;
    for (let c = 1; c <= list.length; c++) {
      const ratio = (box.clientWidth / c) / (box.clientHeight / Math.ceil(list.length / c));
      const far = Math.abs(Math.log(ratio / 1.3));
      if (far < best) { best = far; columns = c; }
    }
    box.style.gridTemplateColumns = `repeat(${columns}, 1fr)`;
    box.style.gridAutoRows = "1fr";
    for (const o of list) {
      const button = document.createElement("button"), icon = document.createElement("b"), name = document.createElement("span");
      icon.textContent = o.item.id === "flute" && o.look === SHOVEL ? "⛏️" : o.item.icon; name.textContent = label(o);
      button.append(icon, name); button.owned = o;
      button.addEventListener("click", () => take(o));
      box.append(button);
    }
  }
  for (const button of box.children) button.classList.toggle("held", isHeld(button.owned));
}

$("fill").textContent = TEXT.fill;
$("fill").addEventListener("click", () => {
  if (free() && now.health >= now.capacity) return say(TEXT.full);
  // What a fairy does: the game fills the hearts itself, one after the other.
  change("hearts", { heartsToFill: FULL_REFILL });
});

game.watch(["module", "step", "cursor", "bottle", "capacity", "health", "magic", "rupees", "bombs", "arrows"], (v) => {
  now = v;
  $("life").textContent = `❤ ${v.health / 8} / ${v.capacity / 8}`;
  $("magic").textContent = `✨ ${Math.round((v.magic * 100) / 128)} %`;
  $("rupees").textContent = `💎 ${v.rupees}`;
  $("ammo").textContent = `💣 ${v.bombs}  🏹 ${v.arrows}`;
  $("top").classList.toggle("low", v.health <= v.capacity / 4);
  showItems();
}, { rate: 30 });
game.watchMemory([["0x7EF340", 32]], ([bytes]) => { bag = bytes; showItems(); }, { rate: 10 });
addEventListener("resize", showItems);
game.on("pause", () => document.body.classList.add("asleep"));
game.on("resume", () => document.body.classList.remove("asleep"));
