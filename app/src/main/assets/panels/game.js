// The panel API, version 1 (draft). A panel includes this file and only knows `game`.
// The host (an emulator, the simulator) only answers raw requests; the named values are computed here.
(() => {
  const TYPES = { u8: 1, s8: 1, u16: 2, s16: 2, u32: 4, s32: 4 };
  const BIG_ENDIAN = { megadrive: true, nintendo64: true, gamecube: true };
  let port = null, manifest = null, info = null, next = 1;
  const waiting = new Map(), watches = new Map(), listeners = {};
  let begin;
  const started = new Promise((resolve) => { begin = resolve; });

  const bytes = (text) => Uint8Array.from(atob(text), (c) => c.charCodeAt(0));
  const post = (message) => port.postMessage(JSON.stringify(message));
  async function ask(message) {
    await started;
    const id = next++;
    return new Promise((resolve, reject) => { waiting.set(id, { resolve, reject }); post({ ...message, id }); });
  }

  function split(data, ranges) {
    let at = 0;
    return ranges.map(([, size]) => data.subarray(at, (at += size)));
  }

  function decode(data, value) {
    const big = value.endian ? value.endian === "big" : !!BIG_ENDIAN[info.console];
    const view = new DataView(data.buffer, data.byteOffset, data.byteLength);
    const read = { u8: "getUint8", s8: "getInt8", u16: "getUint16", s16: "getInt16", u32: "getUint32", s32: "getInt32" }[value.type];
    let result = view[read](0, !big);
    if (value.shift) result = result / 2 ** value.shift;
    return result;
  }

  function encode(number, value) {
    const size = TYPES[value.type], signed = value.type[0] === "s";
    const whole = Math.round(number * 2 ** (value.shift || 0));
    const least = signed ? -(2 ** (8 * size - 1)) : 0;
    if (!(whole >= least && whole < least + 2 ** (8 * size))) throw new Error(`${number} does not fit in ${value.type}`);
    const big = value.endian ? value.endian === "big" : !!BIG_ENDIAN[info.console];
    const view = new DataView(new ArrayBuffer(4));
    view.setUint32(0, whole >>> 0, !big);
    const start = big ? 4 - size : 0;
    return btoa(String.fromCharCode(...new Uint8Array(view.buffer, start, size)));
  }

  function described(name) {
    const value = manifest.values && manifest.values[name];
    if (!value) throw new Error(`"${name}" is not in the values of panel.json`);
    if (!TYPES[value.type]) throw new Error(`"${name}" has an unknown type: ${value.type}`);
    return value;
  }

  function receive(message) {
    if (message.answer) {
      const asked = waiting.get(message.answer);
      waiting.delete(message.answer);
      if (message.error) asked.reject(new Error(message.error));
      else asked.resolve(bytes(message.data));
    } else if (message.watch) {
      const watch = watches.get(message.watch);
      if (watch) watch(bytes(message.data), message.frame);
    } else if (message.event) {
      for (const listener of listeners[message.event] || []) listener(message.detail);
    }
  }

  addEventListener("message", (event) => {
    if (port || !event.ports[0]) return;
    const hello = JSON.parse(event.data);
    if (hello.api !== 1) return;
    port = event.ports[0];
    port.onmessage = (e) => receive(JSON.parse(e.data));
    manifest = hello.manifest;
    info = Object.freeze({ api: 1, console: hello.console, crc: hello.crc, areas: hello.areas, host: hello.host });
    begin();
  });

  async function watchMemory(ranges, callback, options = {}) {
    await started;
    const id = next++;
    watches.set(id, (data, frame) => callback(split(data, ranges), frame));
    await ask({ call: "watch", watch: id, ranges, rate: options.rate || 10 });
    return () => { watches.delete(id); post({ call: "unwatch", watch: id }); };
  }

  window.game = Object.freeze({
    /** What runs: { api, console, crc, areas, host }. */
    info: async () => { await started; return info; },
    /** Calls back with every named value at first, then each time one of them changed. Returns a function that stops. */
    watch: async (names, callback, options) => {
      await started;
      const values = names.map(described);
      const ranges = values.map((value) => [value.at, TYPES[value.type]]);
      return watchMemory(ranges, (parts, frame) => {
        const result = {};
        names.forEach((name, i) => { result[name] = decode(parts[i], values[i]); });
        callback(result, frame);
      }, options);
    },
    /** Raw bytes of [address, size] ranges, all of the same frame, each time one of them changed. */
    watchMemory,
    /** Raw bytes of [address, size] ranges, once. */
    read: async (ranges) => split(await ask({ call: "read", ranges }), ranges),
    /** Does the change `name` of panel.json: { value: number }, all between two frames. Fails when the player or the app refuses. */
    change: async (name, numbers) => {
      await started;
      const writes = Object.entries(numbers).map(([key, number]) => {
        const value = described(key);
        return [value.at, encode(number, value)];
      });
      await ask({ call: "change", name, writes });
    },
    /** Bytes of the file of the game. */
    rom: (start, size) => ask({ call: "rom", start, size }),
    /** "pause", "resume". */
    on: (event, listener) => { (listeners[event] = listeners[event] || []).push(listener); },
  });
})();
