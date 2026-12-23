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

// The stadium as it is in the frame: the ellipse of its rail, turned by `angle` radians. Values are fractions
// of the frame's width and height, so it is the ellipse that is drawn when they are multiplied by its size.
const Arena = {
  INSIDE: 0.96, MAX_TILT: 8, ROUND: 0.9, MIN_FLATNESS: 0.4, MIN_WIDTH: 0.6, MAX_OFF_CENTRE: 0.06,
  SPLIT: 0.5, // the two halves are those of the screen: the arena has to be in the middle of it
  is: w => w && w.rx !== undefined,
  // Only the inside is watched, a little short of the rail so that the rail itself never counts.
  contains(a, x, y) {
    const dx = x - a.cx, dy = y - a.cy, c = Math.cos(a.angle), s = Math.sin(a.angle);
    const u = (dx * c + dy * s) / (a.rx * this.INSIDE), v = (-dx * s + dy * c) / (a.ry * this.INSIDE);
    return u * u + v * v <= 1;
  },
  point(a, t) {
    const lx = a.rx * Math.cos(t), ly = a.ry * Math.sin(t), c = Math.cos(a.angle), s = Math.sin(a.angle);
    return [a.cx + lx * c - ly * s, a.cy + lx * s + ly * c];
  },
  // Is the phone where it should be? `aspect` is the frame's width over its height (the phone is always held
  // upright). The arena should be whole, big, in the middle, with its long side across the screen, seen from a little above.
  framing(a, aspect) {
    const pts = Array.from({ length: 72 }, (_, i) => this.point(a, 2 * Math.PI * i / 72));
    const xs0 = pts.map(p => p[0]), ys0 = pts.map(p => p[1]);
    if (Math.min(...xs0) < 0.015 || Math.max(...xs0) > 0.985 || Math.min(...ys0) < 0.015 || Math.max(...ys0) > 0.985) return "cutOff";
    if (Math.max(...xs0) - Math.min(...xs0) < this.MIN_WIDTH) return "tooSmall";
    if (Math.abs(a.cx - this.SPLIT) > this.MAX_OFF_CENTRE) return "offCentre";
    // Principal axes of the outline, as they are on the screen's pixels.
    const xs = xs0.map(x => x * aspect), mx = xs.reduce((p, q) => p + q) / xs.length, my = ys0.reduce((p, q) => p + q) / ys0.length;
    let sxx = 0, syy = 0, sxy = 0;
    for (let i = 0; i < xs.length; i++) {
      sxx += (xs[i] - mx) ** 2; syy += (ys0[i] - my) ** 2; sxy += (xs[i] - mx) * (ys0[i] - my);
    }
    const common = Math.sqrt((sxx - syy) ** 2 / 4 + sxy * sxy), major = (sxx + syy) / 2 + common, minor = (sxx + syy) / 2 - common;
    const ratio = Math.sqrt(Math.max(minor, 0) / major);
    // Seen from straight above it is round: no direction to speak of.
    if (ratio < this.ROUND && Math.abs(0.5 * Math.atan2(2 * sxy, sxx - syy) * 180 / Math.PI) > this.MAX_TILT) return "tilted";
    if (ratio < this.MIN_FLATNESS) return "tooFlat";
    return "good";
  },
};

// Looks for the rail in a size x size luminance snapshot of the whole frame: the strongest ellipse, of any turn,
// made of edges that run along it. Same method and numbers as the Android app: first on a half-size picture, on a
// coarse grid, then the best ellipse is slid into place on the full-size one. Returns null if nothing looks like one.
const ArenaDetector = {
  SAMPLES: 40, REFINE_SAMPLES: 96, MIN_COVERAGE: 0.60, MIN_INSIDE: 0.65, MIN_EDGE: 14, ALIGNED: 0.9,
  MIN_CONTRAST: 0.3, NEIGHBOUR: 0.18, RATIOS: [0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0], TURNS: 12, // of 15 degrees

  // `green` (from greenMask) says which pixels are green: stadium rails usually are, and that is much easier to
  // find than an edge. With a green rail in the picture it is the rail or nothing; otherwise the edges are used.
  find(luma, size, green) {
    if (green && green.reduce((n, v) => n + v, 0) >= this.MIN_GREEN * size * size) return this.findGreen(green, size);
    return this.findEdges(luma, size);
  },

  // 1 for the pixels (RGBA bytes) that are a clear, bright green.
  greenMask(rgba) {
    const out = new Uint8Array(rgba.length / 4);
    for (let i = 0, j = 0; i < out.length; i++, j += 4) {
      const r = rgba[j], g = rgba[j + 1], b = rgba[j + 2];
      if (g < 77 || r >= g || b >= g) continue;
      const d = g - Math.min(r, b);
      if (d * 100 < 30 * g) continue;
      const t = (b - r) / d; // hue 70..165 degrees
      if (t > -0.833 && t < 0.75) out[i] = 1;
    }
    return out;
  },

  MIN_GREEN: 0.004, MIN_GREEN_COVERAGE: 0.55, MIN_GREEN_CONTRAST: 0.4, MIN_INSIDE_GREEN: 0.8,
  PARTS: 8, PARTS_NEEDED: 0.75, MIN_GREEN_RADIUS: 0.2, MIN_FINAL_RADIUS: 0.24,

  greens(on, size) {
    const soft = new Float32Array(size * size);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
      let t = 0, c = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        const xx = x + dx, yy = y + dy;
        if (xx >= 0 && xx < size && yy >= 0 && yy < size) { t += on[yy * size + xx]; c++; }
      }
      soft[y * size + x] = t / c;
    }
    return { size, on, soft };
  },

  findGreen(mask, size) {
    const fine = this.greens(mask, size), half = size / 2;
    // A pixel of the half-size map is green if any of its four is: a thin rail must not vanish.
    const small = new Uint8Array(half * half);
    for (let i = 0; i < small.length; i++) {
      const x = (i % half) * 2, y = Math.floor(i / half) * 2;
      small[i] = mask[y * size + x] | mask[y * size + x + 1] | mask[(y + 1) * size + x] | mask[(y + 1) * size + x + 1];
    }
    const coarse = this.greens(small, half);
    const cs = Float32Array.from({ length: this.SAMPLES }, (_, i) => Math.cos(2 * Math.PI * i / this.SAMPLES));
    const sn = Float32Array.from({ length: this.SAMPLES }, (_, i) => Math.sin(2 * Math.PI * i / this.SAMPLES));
    const s = half;
    let best = null, bestScore = 0, bestStrength = 0;
    for (let cx = 0.28 * s; cx <= 0.72 * s; cx += 2) {
      for (let cy = 0.28 * s; cy <= 0.72 * s; cy += 2) {
        for (let rx = this.MIN_GREEN_RADIUS * s; rx <= 0.49 * s; rx += 0.025 * s) {
          for (const ratio of this.RATIOS) {
            const ry = rx * ratio;
            if (ry < 0.08 * s) continue;
            for (let turn = 0; turn < (ratio >= 0.95 ? 1 : this.TURNS); turn++) {
              const p = [cx, cy, rx, ry, turn * Math.PI / this.TURNS];
              const score = this.greenScore(coarse, p, cs, sn);
              if (score > bestScore - 1e-6 && score > 0) {
                const strong = this.greenStrength(coarse, p, cs, sn);
                if (score > bestScore + 1e-6 || strong > bestStrength) { bestScore = Math.max(score, bestScore); bestStrength = strong; best = p; }
              }
            }
          }
        }
      }
    }
    if (!best || bestScore < this.MIN_GREEN_COVERAGE) return null;
    // Green all around the ring, not only on it: a green table or wall is not a rail.
    const around = [1 - this.NEIGHBOUR, 1 + this.NEIGHBOUR].map(k =>
      this.greenScore(coarse, [best[0], best[1], best[2] * k, best[3] * k, best[4]], cs, sn));
    if (bestScore - (around[0] + around[1]) / 2 < this.MIN_GREEN_CONTRAST) return null;
    const N = this.REFINE_SAMPLES;
    const rcs = Float32Array.from({ length: N }, (_, i) => Math.cos(2 * Math.PI * i / N));
    const rsn = Float32Array.from({ length: N }, (_, i) => Math.sin(2 * Math.PI * i / N));
    let p = [best[0] * 2, best[1] * 2, best[2] * 2, best[3] * 2, best[4]];
    let strong = this.greenStrength(fine, p, rcs, rsn);
    for (const [step, turn] of [[4, 0.14], [3, 0.10], [2, 0.07], [1, 0.035]]) {
      for (let round = 0; round < 12; round++) {
        let improved = false;
        for (let k = 0; k < 5; k++) for (const sign of [-1, 1]) {
          const q = p.slice();
          q[k] += sign * (k === 4 ? turn : step);
          if (q[2] < 4 || q[3] < 4) continue;
          const v = this.greenStrength(fine, q, rcs, rsn);
          if (v > strong + 1e-4) { strong = v; p = q; improved = true; }
        }
        if (!improved) break;
      }
    }
    if (p[2] < this.MIN_FINAL_RADIUS * size) return null; // the climb ended on a piece of the ring, not on the ring
    return { cx: p[0] / size, cy: p[1] / size, rx: p[2] / size, ry: p[3] / size, angle: p[4] };
  },

  // Share of the ellipse (the part inside the frame) that lies on green, give or take a pixel. It counts only
  // if the green goes all the way round: a short green arc, or a green patch, is not a rail.
  greenScore(g, p, cs, sn) {
    const size = g.size, ca = Math.cos(p[4]), sa = Math.sin(p[4]);
    const perPart = Math.floor(cs.length / this.PARTS);
    const inParts = new Array(this.PARTS).fill(0), hitParts = new Array(this.PARTS).fill(0);
    let inside = 0, hits = 0;
    for (let k = 0; k < cs.length; k++) {
      const lx = p[2] * cs[k], ly = p[3] * sn[k];
      const px = p[0] + lx * ca - ly * sa, py = p[1] + lx * sa + ly * ca;
      if (px < 1.5 || py < 1.5 || px > size - 2.5 || py > size - 2.5) continue;
      inside++;
      const part = Math.floor(k / perPart);
      inParts[part]++;
      const ux = cs[k] / p[2], uy = sn[k] / p[3];
      let nx = ux * ca - uy * sa, ny = ux * sa + uy * ca;
      const n = Math.hypot(nx, ny);
      nx /= n; ny /= n;
      for (let o = -1; o <= 1; o++) {
        const x = Math.min(size - 1, Math.max(0, Math.round(px + nx * o)));
        const y = Math.min(size - 1, Math.max(0, Math.round(py + ny * o)));
        if (g.on[y * size + x] > 0) { hits++; hitParts[part]++; break; }
      }
    }
    if (inside < this.MIN_INSIDE_GREEN * cs.length) return 0;
    let seen = 0, covered = 0;
    for (let i = 0; i < this.PARTS; i++) {
      if (inParts[i] > 0) { seen++; if (hitParts[i] >= 0.45 * inParts[i]) covered++; }
    }
    if (covered < this.PARTS_NEEDED * seen) return 0;
    return hits / inside;
  },

  greenStrength(g, p, cs, sn) {
    const size = g.size, ca = Math.cos(p[4]), sa = Math.sin(p[4]);
    let total = 0, n = 0;
    for (let k = 0; k < cs.length; k++) {
      const lx = p[2] * cs[k], ly = p[3] * sn[k];
      const px = p[0] + lx * ca - ly * sa, py = p[1] + lx * sa + ly * ca;
      if (px < 1.5 || py < 1.5 || px > size - 2.5 || py > size - 2.5) continue;
      n++;
      total += g.soft[Math.round(py) * size + Math.round(px)];
    }
    return n ? total / n : 0;
  },

  findEdges(luma, size) {
    const fine = this.edges(luma, size), half = size / 2;
    const small = new Float32Array(half * half);
    for (let i = 0; i < small.length; i++) {
      const x = (i % half) * 2, y = Math.floor(i / half) * 2;
      small[i] = Math.floor((luma[y * size + x] + luma[y * size + x + 1] + luma[(y + 1) * size + x] + luma[(y + 1) * size + x + 1]) / 4);
    }
    const coarse = this.edges(small, half);
    const cs = Float32Array.from({ length: this.SAMPLES }, (_, i) => Math.cos(2 * Math.PI * i / this.SAMPLES));
    const sn = Float32Array.from({ length: this.SAMPLES }, (_, i) => Math.sin(2 * Math.PI * i / this.SAMPLES));
    const s = half, maxR = 0.49 * s;
    let best = null, bestScore = 0, bestStrength = 0;
    for (let cx = 0.28 * s; cx <= 0.72 * s; cx += 2) {
      for (let cy = 0.28 * s; cy <= 0.72 * s; cy += 2) {
        for (let rx = 0.14 * s; rx <= maxR; rx += 0.025 * s) {
          for (const ratio of this.RATIOS) {
            const ry = rx * ratio;
            if (ry < 0.08 * s) continue;
            for (let turn = 0; turn < (ratio >= 0.95 ? 1 : this.TURNS); turn++) {
              const p = [cx, cy, rx, ry, turn * Math.PI / this.TURNS];
              const score = this.score(coarse, p, cs, sn);
              // Equal scores are common (the check allows a pixel either way): the one whose edges are strongest wins.
              if (score > bestScore - 1e-6 && score > 0) {
                const strong = this.strength(coarse, p, cs, sn);
                if (score > bestScore + 1e-6 || strong > bestStrength) { bestScore = Math.max(score, bestScore); bestStrength = strong; best = p; }
              }
            }
          }
        }
      }
    }
    if (!best || bestScore < this.MIN_COVERAGE) return null;
    const around = [1 - this.NEIGHBOUR, 1 + this.NEIGHBOUR].map(k =>
      this.score(coarse, [best[0], best[1], best[2] * k, best[3] * k, best[4]], cs, sn));
    if (bestScore - (around[0] + around[1]) / 2 < this.MIN_CONTRAST) return null;
    const p = this.refine(fine, [best[0] * 2, best[1] * 2, best[2] * 2, best[3] * 2, best[4]]);
    return { cx: p[0] / size, cy: p[1] / size, rx: p[2] / size, ry: p[3] / size, angle: p[4] };
  },

  edges(luma, size) {
    const smooth = new Float32Array(size * size);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
      let total = 0, count = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        const xx = x + dx, yy = y + dy;
        if (xx >= 0 && xx < size && yy >= 0 && yy < size) { total += luma[yy * size + xx]; count++; }
      }
      smooth[y * size + x] = total / count;
    }
    const gx = new Float32Array(size * size), gy = new Float32Array(size * size);
    let sum = 0;
    for (let y = 1; y < size - 1; y++) for (let x = 1; x < size - 1; x++) {
      const i = y * size + x;
      const a = smooth[i - size - 1], b = smooth[i - size], c = smooth[i - size + 1];
      const d = smooth[i - 1], f = smooth[i + 1];
      const g = smooth[i + size - 1], h = smooth[i + size], k = smooth[i + size + 1];
      gx[i] = (c + 2 * f + k) - (a + 2 * d + g);
      gy[i] = (g + 2 * h + k) - (a + 2 * b + c);
      sum += Math.hypot(gx[i], gy[i]);
    }
    const mean = sum / ((size - 2) * (size - 2)) / 4; // gradients are 4 times a luminance step
    return { size, gx, gy, threshold: Math.max(this.MIN_EDGE, 2.2 * mean) * 4 };
  },

  // Share of the ellipse (the part inside the frame) where an edge runs along it.
  score(e, p, cs, sn) {
    const size = e.size, ca = Math.cos(p[4]), sa = Math.sin(p[4]);
    let inside = 0, hits = 0;
    for (let k = 0; k < cs.length; k++) {
      const lx = p[2] * cs[k], ly = p[3] * sn[k];
      const px = p[0] + lx * ca - ly * sa, py = p[1] + lx * sa + ly * ca;
      if (px < 1.5 || py < 1.5 || px > size - 2.5 || py > size - 2.5) continue;
      inside++;
      const ux = cs[k] / p[2], uy = sn[k] / p[3];
      let nx = ux * ca - uy * sa, ny = ux * sa + uy * ca;
      const n = Math.hypot(nx, ny);
      nx /= n; ny /= n;
      for (let o = -1; o <= 1; o++) {
        const x = Math.min(size - 2, Math.max(1, Math.round(px + nx * o)));
        const y = Math.min(size - 2, Math.max(1, Math.round(py + ny * o)));
        const i = y * size + x;
        const along = Math.abs(e.gx[i] * nx + e.gy[i] * ny);
        // A strong edge that runs along the ellipse: its gradient points across it.
        if (along >= e.threshold && along >= this.ALIGNED * Math.hypot(e.gx[i], e.gy[i])) { hits++; break; }
      }
    }
    return inside < this.MIN_INSIDE * cs.length ? 0 : hits / inside;
  },

  // Mean strength of the edges along the ellipse; the root keeps one very bright spot from winning.
  strength(e, p, cs, sn) {
    const size = e.size, ca = Math.cos(p[4]), sa = Math.sin(p[4]);
    let total = 0, n = 0;
    for (let k = 0; k < cs.length; k++) {
      const lx = p[2] * cs[k], ly = p[3] * sn[k];
      const px = p[0] + lx * ca - ly * sa, py = p[1] + lx * sa + ly * ca;
      if (px < 1.5 || py < 1.5 || px > size - 2.5 || py > size - 2.5) continue;
      n++;
      const ux = cs[k] / p[2], uy = sn[k] / p[3];
      let nx = ux * ca - uy * sa, ny = ux * sa + uy * ca;
      const len = Math.hypot(nx, ny);
      nx /= len; ny /= len;
      const i = Math.round(py) * size + Math.round(px);
      total += Math.sqrt(Math.abs(e.gx[i] * nx + e.gy[i] * ny) / e.threshold);
    }
    return n ? total / n : 0;
  },

  // Slide the ellipse to where the edges are strongest. A wide rail has an edge on each side and either
  // fits, so the result may sit anywhere within the rail's width.
  refine(e, start) {
    const N = this.REFINE_SAMPLES;
    const cs = Float32Array.from({ length: N }, (_, i) => Math.cos(2 * Math.PI * i / N));
    const sn = Float32Array.from({ length: N }, (_, i) => Math.sin(2 * Math.PI * i / N));
    let p = start.slice(), best = this.strength(e, p, cs, sn);
    for (const [step, turn] of [[4, 0.14], [3, 0.10], [2, 0.07], [1, 0.035]]) {
      for (let round = 0; round < 12; round++) {
        let improved = false;
        for (let k = 0; k < 5; k++) for (const sign of [-1, 1]) {
          const q = p.slice();
          q[k] += sign * (k === 4 ? turn : step);
          if (q[2] < 4 || q[3] < 4) continue;
          const v = this.strength(e, q, cs, sn);
          if (v > best + 1e-4) { best = v; p = q; improved = true; }
        }
        if (!improved) break;
      }
    }
    return p;
  },
};

// Movement is looked for inside `watched`: the rectangle `area`, or the inside of the rail (an arena), on
// size x size luminance snapshots of the whole frame. With an arena the two halves are followed separately,
// one blader on each. `moves` has every movement in the order it was seen; `first` marks the launch of a side.
class LaunchDetector {
  static SHIFT = 4;
  constructor(size, watched, sensitivity = 50) {
    this.size = size;
    const arena = Arena.is(watched);
    const inside = (x, y) => arena
      ? Arena.contains(watched, x, y)
      : x >= (1 - AREA.WIDTH) / 2 && x <= (1 + AREA.WIDTH) / 2 && y >= watched.top && y <= watched.bottom;
    this.tracks = (arena ? ["left", "right"] : ["any"]).map(side => {
      const mask = new Uint8Array(size * size);
      let count = 0;
      for (let i = 0; i < size * size; i++) {
        const x = (i % size + 0.5) / size, y = (Math.floor(i / size) + 0.5) / size;
        if (inside(x, y) && (side === "any" || (side === "left") === (x < Arena.SPLIT))) { mask[i] = 1; count++; }
      }
      return { side, mask, watched: count, candidate: -1, candidateSide: side, launchSide: side, lastMotion: null, events: [], onset: null };
    });
    this.minChanged = Math.floor(Sensitivity.minFrameFraction(sensitivity) * size * size);
    this.pixelDelta = Sensitivity.pixelDelta(sensitivity);
    this.previous = null;
    this.moves = [];
  }
  get events() { return this.moves.map(m => m.time); }
  // True when most of the picture moved as one: all of the frame changed, or a good part of it and a small
  // shift of the old picture explains it. A top, a hand or a launcher change a small part only.
  cameraMoved(before, now) {
    const n = this.size, S = LaunchDetector.SHIFT, total = Math.floor(n / 2) ** 2;
    const changed = (dx, dy) => {
      let c = 0;
      for (let y = S; y < n - S; y += 2) for (let x = S; x < n - S; x += 2) {
        if (Math.abs(now[y * n + x] - before[(y + dy) * n + x + dx]) > this.pixelDelta) c++;
      }
      return c;
    };
    const still = changed(0, 0);
    if (still > total * 0.4) return true;
    if (still < total * 0.12) return false;
    let best = still;
    for (let dy = -S; dy <= S; dy++) for (let dx = -S; dx <= S; dx++) if (dx || dy) best = Math.min(best, changed(dx, dy));
    return best < still * 0.55;
  }
  add(luma, timeMs) {
    const before = this.previous;
    this.previous = Uint8Array.from(luma);
    if (!before) return;
    // The whole scene moved (the camera was moved or bumped): nothing in it moved on its own.
    if (this.cameraMoved(before, luma)) { for (const t of this.tracks) t.candidate = -1; return; }
    for (const t of this.tracks) {
      let changed = 0, sumX = 0;
      for (let i = 0; i < luma.length; i++) {
        if (t.mask[i] && Math.abs(luma[i] - before[i]) > this.pixelDelta) { changed++; sumX += i % this.size; }
      }
      if (changed >= this.minChanged && changed <= t.watched * 0.65) {
        if (t.candidate < 0) {
          t.candidate = timeMs;
          // The half of the screen where it moved: the track's own, or where most of the change was.
          t.candidateSide = t.side !== "any" ? t.side : (sumX / changed + 0.5) / this.size < Arena.SPLIT ? "left" : "right";
        } else {
          if (t.lastMotion === null || t.candidate - t.lastMotion >= 800) {
            this.moves.push({ time: t.candidate, side: t.candidateSide, first: !t.events.length });
            t.events.push(t.candidate);
          }
          if (t.onset === null) { t.onset = t.candidate; t.launchSide = t.candidateSide; }
          t.lastMotion = timeMs;
        }
      } else t.candidate = -1;
    }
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

/* ------------- Paths of the tops */

const EVERYWHERE = () => true;

// Follows what moves in the arena and keeps the path of each top (same as TrailTracker on Android).
class TrailTracker {
  static DELTA = 24; static STEP = 12; static MIN_ACTIVE = 3; static FAST = 0.05; static SLOW = 0.004; static LIGHT_CHANGE = 0.35;
  static MIN_AREA = 0.0004; static MAX_AREA = 0.06; static JOIN = 0.07; static MAX_BLOBS = 4;
  static GATE = 0.15; static LOST_GATE = 0.25; static LIVE_MS = 500; static LOST_MS = 1500;
  static MAX_LIVE = 2; static MAX_TRAILS = 8; static MIN_POINTS = 6; static MIN_LENGTH = 0.15; static MAX_SHOWN = 2; // two bladers: never more than two paths

  // `inside(x, y)` says which points of the frame (fractions) are watched.
  constructor(size, inside) {
    this.size = size;
    this.mask = new Uint8Array(size * size);
    for (let i = 0; i < this.mask.length; i++) this.mask[i] = inside(((i % size) + 0.5) / size, (Math.floor(i / size) + 0.5) / size) ? 1 : 0;
    this.watchedCount = this.mask.reduce((n, v) => n + v, 0);
    this.background = null; this.previous = null;
    this.all = [];
  }

  add(luma, timeMs) {
    const T = TrailTracker, n = luma.length;
    const before = this.previous;
    this.previous = Uint8Array.from(luma);
    if (!this.background || !before) { this.background = Float32Array.from(luma); return; }
    // What differs from the background is a candidate; it counts only if part of it also changed since the last
    // snapshot. What a top left behind (it was in the first picture, say) does not change: it fades away.
    const bg = this.background, moving = new Uint8Array(n), changing = new Uint8Array(n);
    let count = 0;
    for (let i = 0; i < n; i++) {
      if (!this.mask[i]) continue;
      changing[i] = Math.abs(luma[i] - before[i]) > T.STEP ? 1 : 0;
      if (Math.abs(luma[i] - bg[i]) > T.DELTA) { moving[i] = 1; count++; }
    }
    if (!this.watchedCount || count > T.LIGHT_CHANGE * this.watchedCount) { for (let i = 0; i < n; i++) bg[i] = luma[i]; return; }
    for (let i = 0; i < n; i++) bg[i] += (luma[i] - bg[i]) * (moving[i] ? T.SLOW : T.FAST);
    this.follow(this.blobs(moving, changing), timeMs);
  }

  blobs(moving, changing) {
    const T = TrailTracker, size = this.size, seen = new Uint8Array(moving.length), stack = new Int32Array(moving.length), found = [];
    for (let start = 0; start < moving.length; start++) {
      if (!moving[start] || seen[start]) continue;
      let top = 0, area = 0, active = 0, sx = 0, sy = 0;
      stack[top++] = start; seen[start] = 1;
      while (top > 0) {
        const i = stack[--top], x = i % size, y = Math.floor(i / size);
        area++; sx += x; sy += y;
        if (changing[i]) active++;
        if (x > 0 && moving[i - 1] && !seen[i - 1]) { seen[i - 1] = 1; stack[top++] = i - 1; }
        if (x < size - 1 && moving[i + 1] && !seen[i + 1]) { seen[i + 1] = 1; stack[top++] = i + 1; }
        if (y > 0 && moving[i - size] && !seen[i - size]) { seen[i - size] = 1; stack[top++] = i - size; }
        if (y < size - 1 && moving[i + size] && !seen[i + size]) { seen[i + size] = 1; stack[top++] = i + size; }
      }
      if (active >= T.MIN_ACTIVE) found.push({ x: (sx / area + 0.5) / size, y: (sy / area + 0.5) / size, area });
    }
    const merged = [];
    for (const b of found.sort((a, c) => c.area - a.area)) {
      const near = merged.find(m => Math.hypot(m.x - b.x, m.y - b.y) < T.JOIN);
      if (!near) merged.push(b);
      else {
        const total = near.area + b.area;
        near.x = (near.x * near.area + b.x * b.area) / total;
        near.y = (near.y * near.area + b.y * b.area) / total;
        near.area = total;
      }
    }
    const min = T.MIN_AREA * size * size, max = T.MAX_AREA * size * size;
    return merged.filter(b => b.area >= min && b.area <= max).slice(0, T.MAX_BLOBS);
  }

  follow(blobs, time) {
    const T = TrailTracker, pairs = [];
    for (const b of blobs) for (const t of this.all) {
      const last = t.points[t.points.length - 1], gap = time - last.time;
      const limit = gap <= T.LIVE_MS ? T.GATE : gap <= T.LOST_MS ? T.LOST_GATE : -1;
      if (limit < 0) continue;
      const d = Math.hypot(b.x - last.x, b.y - last.y);
      if (d <= limit) pairs.push({ b, t, d });
    }
    const usedB = new Set(), usedT = new Set();
    for (const p of pairs.sort((a, c) => a.d - c.d)) {
      if (usedB.has(p.b) || usedT.has(p.t)) continue;
      usedB.add(p.b); usedT.add(p.t);
      p.t.points.push({ time, x: p.b.x, y: p.b.y });
    }
    for (const b of blobs) {
      if (usedB.has(b)) continue;
      const live = this.all.filter(t => time - t.points[t.points.length - 1].time <= T.LIVE_MS).length;
      if (live >= T.MAX_LIVE || this.all.length >= T.MAX_TRAILS) continue;
      this.all.push({ points: [{ time, x: b.x, y: b.y }] });
    }
  }

  static length(trail) {
    let sum = 0;
    for (let i = 1; i < trail.points.length; i++) sum += Math.hypot(trail.points[i].x - trail.points[i - 1].x, trail.points[i].y - trail.points[i - 1].y);
    return sum;
  }

  // The paths worth showing: long enough to be a top and not a flicker, the longest few, in order of appearance.
  trails() {
    const T = TrailTracker;
    return this.all.filter(t => t.points.length >= T.MIN_POINTS && T.length(t) >= T.MIN_LENGTH)
      .sort((a, b) => T.length(b) - T.length(a)).slice(0, T.MAX_SHOWN)
      .sort((a, b) => a.points[0].time - b.points[0].time);
  }
}

// Easy to tell apart from each other and from the arena.
const TRAIL_COLORS = ["#FF5252", "#40C4FF", "#FFEB3B", "#E040FB"];

// Draws the paths over a picture of the arena; returns a canvas.
function renderTrails(background, trails, arena) {
  const w = background.width, h = background.height, out = document.createElement("canvas");
  out.width = w; out.height = h;
  const c = out.getContext("2d");
  c.drawImage(background, 0, 0);
  const line = w * 0.012;
  c.lineCap = c.lineJoin = "round";
  if (arena) {
    c.beginPath();
    for (let i = 0; i <= 72; i++) {
      const p = Arena.point(arena, 2 * Math.PI * i / 72);
      if (i === 0) c.moveTo(p[0] * w, p[1] * h); else c.lineTo(p[0] * w, p[1] * h);
    }
    c.closePath();
    c.strokeStyle = "rgba(255,255,255,.7)"; c.lineWidth = line * 0.4; c.stroke();
  }
  trails.forEach((trail, n) => {
    const color = TRAIL_COLORS[n % TRAIL_COLORS.length], pts = trail.points;
    const sm = pts.length < 3 ? pts : pts.map((_, i) => {
      const a = pts[Math.max(0, i - 1)], b = pts[i], d = pts[Math.min(pts.length - 1, i + 1)];
      return { x: (a.x + b.x + d.x) / 3, y: (a.y + b.y + d.y) / 3 };
    });
    c.beginPath();
    sm.forEach((p, i) => { if (i === 0) c.moveTo(p.x * w, p.y * h); else c.lineTo(p.x * w, p.y * h); });
    c.strokeStyle = "rgba(0,0,0,.63)"; c.lineWidth = line * 1.8; c.stroke();
    c.strokeStyle = color; c.lineWidth = line; c.stroke();
    const first = sm[0], last = sm[sm.length - 1];
    c.fillStyle = "#000"; c.beginPath(); c.arc(last.x * w, last.y * h, line * 2.4, 0, 7); c.fill();
    c.fillStyle = color; c.beginPath(); c.arc(last.x * w, last.y * h, line * 1.8, 0, 7); c.fill();
    c.beginPath(); c.arc(first.x * w, first.y * h, line * 2.4, 0, 7);
    c.strokeStyle = "#000"; c.lineWidth = line * 0.8; c.stroke();
    c.strokeStyle = color; c.lineWidth = line * 0.5; c.stroke();
  });
  return out;
}

if (typeof module !== "undefined") module.exports = { TrailTracker, EVERYWHERE, AREA, AREA_PRESETS, Sensitivity, Arena, ArenaDetector, LaunchDetector, judgeLaunch, countdownWav };
