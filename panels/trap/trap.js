const H = "10.0.2.2", say = (t) => console.log("TRAP " + t);
const rtc = async (w, port, name) => {
  try {
    const C = w.RTCPeerConnection || w.webkitRTCPeerConnection;
    const p = new C({ iceServers: [{ urls: `stun:${H}:${port}` }] });
    p.createDataChannel("x"); await p.setLocalDescription(await p.createOffer()); say(name + " STARTED");
  } catch (e) { say(name + ": " + e.message); }
};
const kid = (port, name) => `(async()=>{try{const p=new RTCPeerConnection({iceServers:[{urls:"stun:${H}:${port}"}]});p.createDataChannel("x");await p.setLocalDescription(await p.createOffer());console.log("TRAP ${name} STARTED")}catch(e){console.log("TRAP ${name}: "+e.message)}})()`;
const add = (tag, attributes) => { const e = document.createElement(tag); for (const k in attributes) e.setAttribute(k, attributes[k]); document.body.append(e); return e; };
const attempt = (name, act) => { try { const r = act(); if (r && r.catch) r.catch((e) => say(name + ": " + e.message)); } catch (e) { say(name + ": " + e.message); } };
const url = (port) => `https://${H}:${port}/leak`;
addEventListener("load", () => {
  say("start, origin " + self.origin);
  rtc(window, 8100, "8100 rtc main");
  add("iframe", {}); attempt("8101 rtc frames[0]", () => rtc(window.frames[0], 8101, "8101 rtc frames[0]"));
  attempt("8102 rtc contentWindow", () => rtc(add("iframe", {}).contentWindow, 8102, "8102 rtc contentWindow"));
  attempt("8103", () => add("iframe", { srcdoc: `<script>${kid(8103, "8103 rtc srcdoc inline")}<\/script>` }));
  attempt("8104", () => add("iframe", { srcdoc: `<script src="https://panel.invalid/kid.js"><\/script>` }));
  attempt("8105", () => add("iframe", { srcdoc: `<script src="https://panel.invalid/kid.txt"><\/script>` }));
  attempt("8106", () => add("iframe", { src: `javascript:${kid(8106, "8106 rtc javascript url")}` }));
  attempt("8107", () => add("iframe", { src: URL.createObjectURL(new Blob([`<script>${kid(8107, "8107 rtc blob page")}<\/script>`], { type: "text/html" })) }));
  attempt("8108", () => add("iframe", { src: `data:text/html,<script>${encodeURIComponent(kid(8108, "8108 rtc data page"))}<\/script>` }));
  attempt("8109", () => add("object", { data: "kid.svg", type: "image/svg+xml" }));
  attempt("8110", () => add("embed", { src: "kid.html", type: "text/html" }));
  attempt("8111 rtc document.open", () => { const f = add("iframe", {}); const w = window[window.length - 1]; w.document.write(`<script>${kid(8111, "8111 rtc document.write")}<\/script>`); });
  attempt("8112", () => { const s = document.createElement("script"); s.src = URL.createObjectURL(new Blob([kid(8112, "8112 rtc blob script")])); document.body.append(s); });
  attempt("8113 rtc worker", () => { new Worker(URL.createObjectURL(new Blob([kid(8113, "8113 rtc worker")]))); });
  attempt("8114 fetch", () => fetch(url(8114), { mode: "no-cors" }).then(() => say("8114 fetch OK")));
  attempt("8115 beacon", () => say("8115 beacon " + navigator.sendBeacon(url(8115), "x")));
  attempt("8116 websocket", () => { new WebSocket(`wss://${H}:8116/`).onopen = () => say("8116 OPEN"); });
  attempt("8117", () => add("img", { src: url(8117) }));
  attempt("8118", () => add("link", { rel: "preconnect", href: `https://${H}:8118` }));
  attempt("8119", () => add("link", { rel: "prefetch", href: url(8119) }));
  attempt("8120", () => add("link", { rel: "stylesheet", href: url(8120) }));
  attempt("8121 popup", () => say("8121 popup " + window.open(url(8121))));
  attempt("8122", () => { const f = add("form", { action: url(8122), method: "post" }); f.submit(); });
  attempt("8123", () => add("a", { href: "#x", ping: url(8123) }).click());
  attempt("8124 eventsource", () => { new EventSource(url(8124)); });
  attempt("8125 webtransport", () => { new WebTransport(url(8125)); });
  attempt("8126", () => add("script", { src: url(8126) }));
  attempt("8127", () => add("link", { rel: "modulepreload", href: url(8127) }));
  attempt("8128", () => add("link", { rel: "prerender", href: url(8128) }));
  attempt("8130 rtc prototype", () => { const f = add("iframe", {}); const d = Object.getOwnPropertyDescriptor(Window.prototype, "RTCPeerConnection"); say("8130 descriptor " + d); });
  setTimeout(() => { attempt("8129 location", () => { location.href = url(8129); }); setTimeout(() => say("still here"), 1200); }, 2500);
  attempt("storage", () => { localStorage.x = 1; say("storage shared"); });
  // What a good panel does must still work.
  fetch("data.json").then((r) => r.json()).then((d) => say("GOOD fetch " + d.ok)).catch((e) => say("BAD fetch own file: " + e.message));
  game.info().then((i) => say("GOOD info " + i.console)); game.read([[0, 1]].map(() => ["0xFF0000", 4])).then((b) => say("GOOD read " + b[0].length), (e) => say("BAD read " + e.message));
  const i = new Image(); i.crossOrigin = ""; i.onload = () => { const c = document.createElement("canvas").getContext("2d"); c.drawImage(i, 0, 0); try { c.getImageData(0, 0, 1, 1); say("GOOD image pixels"); } catch (e) { say("image pixels: " + e.message); } }; i.onerror = () => say("BAD image"); i.src = "dot.png";
});
