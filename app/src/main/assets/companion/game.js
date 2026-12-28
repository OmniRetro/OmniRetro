// The Game Companion API, version 1 (draft). A companion includes this file and only knows `game`.
// The emulator answers raw requests, described in docs/emulators.md; the named values are computed here.
(() => {
  const TYPE_SIZES = { u8: 1, s8: 1, u16: 2, s16: 2, u32: 4, s32: 4 };
  const READERS = { u8: "getUint8", s8: "getInt8", u16: "getUint16", s16: "getInt16", u32: "getUint32", s32: "getInt32" };
  const DEFAULT_RATE = 10;
  let port = null, manifest = null, info = null, nextId = 1;
  const waiting = new Map(), watches = new Map(), listeners = new Map();
  let begin;
  const started = new Promise((resolve) => { begin = resolve; });

  const bytesOf = (text) => Uint8Array.from(atob(text), (letter) => letter.charCodeAt(0));
  const post = (message) => port.postMessage(JSON.stringify(message));

  function failure(code, message) {
    const error = new Error(message);
    error.code = code;
    return error;
  }

  async function ask(message) {
    await started;
    const id = nextId++;
    return new Promise((resolve, reject) => {
      waiting.set(id, { resolve, reject });
      post({ ...message, id });
    });
  }

  function split(data, ranges) {
    let at = 0;
    return ranges.map(([, size]) => {
      const part = data.subarray(at, at + size);
      at += size;
      return part;
    });
  }

  const numeric = (ranges) => ranges.map(([address, size]) => [Number(address), size]);

  function described(name) {
    const values = manifest.values || {};
    if (!Object.prototype.hasOwnProperty.call(values, name)) throw failure("invalid", `"${name}" is not in the values of companion.json`);
    return values[name];
  }

  const isBig = (value) => (value.byteOrder || info.byteOrder) === "big";
  const unitsOf = (value) => 2 ** (value.shift || 0);

  function decode(data, value) {
    const view = new DataView(data.buffer, data.byteOffset, data.byteLength);
    return view[READERS[value.type]](0, !isBig(value)) / unitsOf(value);
  }

  function encode(number, value) {
    const size = TYPE_SIZES[value.type], count = 2 ** (8 * size);
    const whole = Math.round(number * unitsOf(value));
    const least = value.type[0] === "s" ? -count / 2 : 0;
    if (!(whole >= least && whole < least + count)) throw failure("invalid", `${number} does not fit in ${value.type}`);
    const view = new DataView(new ArrayBuffer(4));
    view.setUint32(0, whole >>> 0, !isBig(value));
    const start = isBig(value) ? 4 - size : 0;
    return btoa(String.fromCharCode(...new Uint8Array(view.buffer, start, size)));
  }

  function receiveAnswer(message) {
    const asked = waiting.get(message.answer);
    if (!asked) return;
    waiting.delete(message.answer);
    if (message.error) asked.reject(failure(message.error.code, message.error.message));
    else asked.resolve(bytesOf(message.data || ""));
  }

  function receive(message) {
    if (message.answer) {
      receiveAnswer(message);
    } else if (message.watch) {
      const callback = watches.get(message.watch);
      if (callback) callback(bytesOf(message.data), message.frame);
    } else if (message.event) {
      for (const listener of listeners.get(message.event) || []) listener();
    }
  }

  addEventListener("message", (event) => {
    if (port || !event.ports[0]) return;
    const hello = JSON.parse(event.data);
    if (hello.api !== 1) return;
    port = event.ports[0];
    port.onmessage = (answer) => receive(JSON.parse(answer.data));
    manifest = hello.manifest;
    const { api, console, crc, byteOrder, areas, host } = hello;
    info = Object.freeze({ api, console, crc, byteOrder, areas, host });
    begin();
  });

  async function watchMemory(ranges, callback, options = {}) {
    await started;
    const id = nextId++;
    watches.set(id, (data, frame) => callback(split(data, ranges), frame));
    try {
      await ask({ call: "watch", watch: id, ranges: numeric(ranges), rate: options.rate || DEFAULT_RATE });
    } catch (error) {
      watches.delete(id);
      throw error;
    }
    return () => {
      watches.delete(id);
      post({ call: "unwatch", watch: id });
    };
  }

  async function watch(names, callback, options) {
    await started;
    const values = names.map(described);
    const ranges = values.map((value) => [value.at, TYPE_SIZES[value.type]]);
    const named = (parts, frame) => {
      const numbers = {};
      names.forEach((name, index) => { numbers[name] = decode(parts[index], values[index]); });
      callback(numbers, frame);
    };
    return watchMemory(ranges, named, options);
  }

  async function change(name, numbers) {
    await started;
    const writes = Object.entries(numbers).map(([key, number]) => {
      const value = described(key);
      return [Number(value.at), encode(number, value)];
    });
    await ask({ call: "change", name, writes });
  }

  window.game = Object.freeze({
    /** What runs: { api, console, crc, byteOrder, areas, host }. */
    info: async () => {
      await started;
      return info;
    },
    /** Calls back with every named value at first, then each time one changed. Resolves to a function that stops it. */
    watch,
    /** The same with the raw bytes of [address, size] ranges, all of the same frame. */
    watchMemory,
    /** Raw bytes of [address, size] ranges, once. */
    read: async (ranges) => split(await ask({ call: "read", ranges: numeric(ranges) }), ranges),
    /** Bytes of the file of the game. */
    rom: (start, size) => ask({ call: "rom", start, size }),
    /** Does a change of companion.json, { value: number }, every number between the same two frames. */
    change,
    /** Calls back at each "pause" or "resume" of the game. */
    on: (event, listener) => { listeners.set(event, [...(listeners.get(event) || []), listener]); },
  });
})();
