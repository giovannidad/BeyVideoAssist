"use strict";
// Logic shared by assisted mode, with no DOM: same rules and numbers as the Android app.

const AREA = {
  WIDTH: 0.98, MAX_HEIGHT: 0.68, MIN_HEIGHT: 0.10, MIN_TOP: 0.06, MAX_BOTTOM: 0.86,
  centered(h) { return { top: 0.5 - h / 2, bottom: 0.5 + h / 2 }; },
  withTop(a, y) {
    return { top: Math.min(a.bottom - this.MIN_HEIGHT, Math.max(y, this.MIN_TOP, a.bottom - this.MAX_HEIGHT)), bottom: a.bottom };
  },
  withBottom(a, y) {
    return { top: a.top, bottom: Math.max(a.top + this.MIN_HEIGHT, Math.min(y, this.MAX_BOTTOM, a.top + this.MAX_HEIGHT)) };
  },
  restore(a) {
    if (!a || !isFinite(a.top) || !isFinite(a.bottom)) return this.centered(0.48);
    const top = Math.min(Math.max(a.top, this.MIN_TOP), this.MAX_BOTTOM - this.MIN_HEIGHT);
    return { top, bottom: Math.min(Math.max(a.bottom, top + this.MIN_HEIGHT), this.MAX_BOTTOM, top + this.MAX_HEIGHT) };
  },
};
const AREA_PRESETS = [AREA.centered(0.30), AREA.centered(0.48), AREA.centered(AREA.MAX_HEIGHT)];
const TOLERANCE_PRESETS = [25, 50, 75]; // high, medium, low tolerance, as sensitivities

const Sensitivity = {
  pixelDelta: s => Math.round(52 - 0.32 * s),
  minFrameFraction: s => 0.006 + (50 - s) * 0.000064,
};

// Movement is looked for inside `area`, on size x size luminance snapshots of the whole frame.
class LaunchDetector {
  constructor(size, area, sensitivity = 50) {
    this.size = size;
    this.mask = new Uint8Array(size * size);
    this.watched = 0;
    for (let i = 0; i < size * size; i++) {
      const x = (i % size + 0.5) / size, y = (Math.floor(i / size) + 0.5) / size;
      if (x >= (1 - AREA.WIDTH) / 2 && x <= (1 + AREA.WIDTH) / 2 && y >= area.top && y <= area.bottom) {
        this.mask[i] = 1; this.watched++;
      }
    }
    this.minChanged = Math.floor(Sensitivity.minFrameFraction(sensitivity) * size * size);
    this.pixelDelta = Sensitivity.pixelDelta(sensitivity);
    this.previous = null;
    this.candidate = -1;
    this.lastMotion = null;
    this.events = []; // start time of every movement, the launch first
  }
  add(luma, timeMs) {
    const before = this.previous;
    this.previous = Uint8Array.from(luma);
    if (!before) return;
    let changed = 0;
    for (let i = 0; i < luma.length; i++) {
      if (this.mask[i] && Math.abs(luma[i] - before[i]) > this.pixelDelta) changed++;
    }
    if (changed >= this.minChanged && changed <= this.watched * 0.65) {
      if (this.candidate < 0) this.candidate = timeMs;
      else {
        if (this.lastMotion === null || this.candidate - this.lastMotion >= 800) this.events.push(this.candidate);
        this.lastMotion = timeMs;
      }
    } else this.candidate = -1;
  }
}

function judgeLaunch(onsetMs, window_, toleranceMs = 80) {
  if (onsetMs < window_.start - toleranceMs) return "early";
  if (onsetMs > window_.end + toleranceMs) return "late";
  return "onTime";
}

// The countdown as a soundtrack: four short beeps and a long, higher one on "Launch".
function countdownWav(durationSec, startMs, rate = 22050) {
  const n = Math.max(1, Math.round(durationSec * rate));
  const buf = new ArrayBuffer(44 + n * 2), v = new DataView(buf);
  const text = (o, s) => { for (let i = 0; i < s.length; i++) v.setUint8(o + i, s.charCodeAt(i)); };
  text(0, "RIFF"); v.setUint32(4, 36 + n * 2, true); text(8, "WAVEfmt ");
  v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true);
  v.setUint32(24, rate, true); v.setUint32(28, rate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true);
  text(36, "data"); v.setUint32(40, n * 2, true);
  for (let k = 0; k < 5; k++) {
    const last = k === 4, hz = last ? 1320 : 880;
    const from = Math.round((startMs + k * 1000) * rate / 1000), len = Math.round((last ? 0.6 : 0.15) * rate);
    for (let i = Math.max(0, -from); i < len && from + i < n; i++) {
      const fade = Math.min(1, i / 100, (len - i) / 100);
      v.setInt16(44 + (from + i) * 2, Math.sin(2 * Math.PI * hz * i / rate) * 20000 * fade, true);
    }
  }
  return buf;
}

if (typeof module !== "undefined") module.exports = { AREA, AREA_PRESETS, Sensitivity, LaunchDetector, judgeLaunch, countdownWav };
