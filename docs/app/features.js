"use strict";
// Settings, assisted mode, movement bookmarks, audio choice and sharing for social networks.
// app.js calls into `features`; everything else here is private to this file.

const features = (() => {
  Object.assign(STR.it, {
    assisted: "Modalità assistita", yes: "Sì", no: "No", on: "sì", off: "no",
    areaTitle: "Altezza dell'area controllata", areaChip: "Area", areas: ["Bassa", "Media", "Alta", "Personalizzata…"],
    tolTitle: "Tolleranza al movimento", tolChip: "Tolleranza", tols: ["Alta", "Media", "Bassa", "Personalizzata…"], tolCustom: "Personalizzata",
    trailsOpt: "Tracce dei bey",
    audioTitle: "Audio dei video assistiti", audios: ["Solo conto alla rovescia", "Solo ambiente", "Conto + ambiente"],
    fpsTitle: "Fotogrammi al secondo", fpsAuto: "Il massimo disponibile", durTitle: "Durata massima",
    hint: "Punta il rettangolo sull'arena e tieni le mani fuori",
    editHint: "Trascina il bordo in alto e quello in basso, poi conferma", confirm: "Conferma", cancel: "Annulla",
    sensTitle: "Sensibilità al movimento",
    sens: ["Poco sensibile: conta solo un movimento netto. Meno falsi allarmi, ma un lancio può sfuggire.",
      "Equilibrata: ignora ombre leggere e piccoli movimenti. Consigliata.",
      "Molto sensibile: basta il minimo movimento, anche un'ombra o una mano. Più falsi allarmi."],
    words: ["3", "2", "1", "Pronti", "Lancio!"], early: "Partenza anticipata!", late: "Partenza in ritardo!",
    arenaFind: "Rileva la rail", arenaRemove: "Rail rilevata ✕ (tocca per rimuovere)", arenaSearching: "Cerco la rail…",
    arenaNone: "Rail non trovata. Inquadra tutta l'arena, oppure usa il rettangolo.",
    framing: {
      good: "✓ Posizione ottima: arena intera e al centro. Ogni blader ha una metà dello schermo",
      cutOff: "L'arena esce dall'inquadratura: allontanati finché si vede tutta la rail",
      tooSmall: "L'arena è troppo piccola: avvicinati finché occupa quasi tutta la larghezza",
      offCentre: "L'arena non è al centro: sposta il telefono per centrarla, le metà sono quelle dello schermo",
      tilted: "L'arena è storta: tieni il telefono dritto e metti i blader a sinistra e a destra dello schermo",
      tooFlat: "Troppo basso: alza il telefono per vedere l'arena più dall'alto",
    }, sides: { left: "Sinistra", right: "Destra" }, sideLetters: { left: "S", right: "D" },
    bookmark: "Vai al movimento", preparing: "Preparo il video da condividere…", keepOpen: "Tieni aperta questa pagina.",
    shareReady: "Video pronto", shareOriginal: "Non riesco a convertire il video: condivido l'originale.",
  });
  Object.assign(STR.en, {
    assisted: "Assisted mode", yes: "On", no: "Off", on: "on", off: "off",
    areaTitle: "Height of the watched area", areaChip: "Area", areas: ["Low", "Medium", "High", "Custom…"],
    tolTitle: "Motion tolerance", tolChip: "Tolerance", tols: ["High", "Medium", "Low", "Custom…"], tolCustom: "Custom",
    trailsOpt: "Bey trails",
    audioTitle: "Audio of assisted videos", audios: ["Countdown only", "Ambient only", "Countdown + ambient"],
    fpsTitle: "Frames per second", fpsAuto: "The most available", durTitle: "Maximum length",
    hint: "Point the rectangle at the stadium and keep hands outside it",
    editHint: "Drag the top and bottom edges, then confirm", confirm: "Confirm", cancel: "Cancel",
    sensTitle: "Motion sensitivity",
    sens: ["Not very sensitive: only a clear movement counts. Fewest false alarms, but a launch can be missed.",
      "Balanced: ignores soft shadows and small movements. Recommended.",
      "Very sensitive: the slightest movement counts, even a shadow or a hand. More false alarms."],
    words: ["3", "2", "1", "Ready", "Launch!"], early: "Too early!", late: "Too late!",
    arenaFind: "Detect the rail", arenaRemove: "Rail detected ✕ (tap to remove)", arenaSearching: "Looking for the rail…",
    arenaNone: "Rail not found. Frame the whole stadium, or use the rectangle.",
    framing: {
      good: "✓ Great position: whole arena, in the middle. Each blader has one half of the screen",
      cutOff: "The arena is cut off by the edge: step back until the whole rail is in view",
      tooSmall: "The arena is too small: get closer until it fills most of the width",
      offCentre: "The arena is off centre: move the phone to put it in the middle, the halves are those of the screen",
      tilted: "The arena is crooked: hold the phone upright and put the bladers left and right of the screen",
      tooFlat: "Too low: raise the phone to see the arena more from above",
    }, sides: { left: "Left", right: "Right" }, sideLetters: { left: "L", right: "R" },
    bookmark: "Go to the movement", preparing: "Preparing the video to share…", keepOpen: "Keep this page open.",
    shareReady: "Video ready", shareOriginal: "The video could not be converted: sharing the original.",
  });

  const DURATIONS = [10, 15, 30, 60, 120, 180];
  const FPS_CHOICES = [30, 60, 120, 240];
  const AUDIO = ["countdown", "ambient", "both"];
  const defaults = { assisted: false, area: 2, customArea: AREA.centered(0.48), tol: 1, sensitivity: 50, audio: "countdown", fps: 0, seconds: 60, trails: true };
  let cfg = { ...defaults };
  try { cfg = { ...defaults, ...JSON.parse(localStorage.getItem("bvaSettings") || "{}") }; } catch { /* private mode */ }
  if (![0, 1, 2, 3].includes(cfg.area)) cfg.area = defaults.area;
  if (![0, 1, 2, 3].includes(cfg.tol)) cfg.tol = defaults.tol;
  if (!AUDIO.includes(cfg.audio)) cfg.audio = defaults.audio;
  if (!DURATIONS.includes(cfg.seconds)) cfg.seconds = defaults.seconds;
  if (![0, ...FPS_CHOICES].includes(cfg.fps)) cfg.fps = 0;
  cfg.customArea = AREA.restore(cfg.customArea);
  cfg.sensitivity = clamp(Math.round(cfg.sensitivity) || 50, 1, 100);
  function set(patch) {
    Object.assign(cfg, patch);
    try { localStorage.setItem("bvaSettings", JSON.stringify(cfg)); } catch { /* private mode */ }
    refresh();
  }

  const area = () => (cfg.area === 3 ? cfg.customArea : AREA_PRESETS[cfg.area]);
  // The rail found in the frame. While it is set, the inside of the rail is watched instead of the rectangle.
  let arena = null, arenaSearch = 0; // 0 = nothing to say, 1 = looking, 2 = nothing found
  const watched = () => arena || area();
  // The same as a function of a point, for the paths.
  const watchedTest = () => {
    const w = watched();
    return Arena.is(w) ? (x, y) => Arena.contains(w, x, y) : (x, y) => x >= (1 - AREA.WIDTH) / 2 && x <= (1 + AREA.WIDTH) / 2 && y >= w.top && y <= w.bottom;
  };
  const sensitivity = () => (cfg.tol === 3 ? cfg.sensitivity : TOLERANCE_PRESETS[cfg.tol]);
  const tolValue = () => (cfg.tol === 3 ? `${T.tolCustom} (${cfg.sensitivity})` : T.tols[cfg.tol]);
  const durLabel = s => (s < 120 ? `${s} s` : `${s / 60} min`);
  const el = (tag, props = {}, children = []) => {
    const e = Object.assign(document.createElement(tag), props);
    e.append(...children);
    return e;
  };

  /* ------------- the settings, used by the chips on screen and by the ⋮ menu */

  function fpsOptions() {
    const max = camStream?.getVideoTracks()[0]?.getCapabilities?.().frameRate?.max;
    return [0, ...FPS_CHOICES.filter(f => !max || f <= Math.round(max))];
  }
  const settings = {
    assisted: () => pick(T.assisted, [T.no, T.yes], cfg.assisted ? 1 : 0, i => set({ assisted: i === 1 })),
    area: () => pick(T.areaTitle, T.areas, cfg.area, i => (i === 3 ? editArea() : set({ area: i }))),
    tol: () => pick(T.tolTitle, T.tols, cfg.tol, i => (i === 3 ? sensitivityDialog() : set({ tol: i }))),
    audio: () => pick(T.audioTitle, T.audios, AUDIO.indexOf(cfg.audio), i => { set({ audio: AUDIO[i] }); applyAudio(); }),
    fps: () => {
      const opts = fpsOptions();
      pick(T.fpsTitle, opts.map(f => (f ? `${f} fps` : T.fpsAuto)), opts.indexOf(cfg.fps), i => {
        set({ fps: opts[i] });
        const track = camStream?.getVideoTracks()[0];
        if (track) applyFps(track).then(camLabel);
      });
    },
    trails: () => pick(T.trailsOpt, [T.no, T.yes], cfg.trails ? 1 : 0, i => set({ trails: i === 1 })),
    arena: () => { if (arena) { arena = null; refresh(); } else findArena(); },
    seconds: () => pick(T.durTitle, DURATIONS.map(durLabel), DURATIONS.indexOf(cfg.seconds), i => set({ seconds: DURATIONS[i] })),
  };
  const rows = [
    ["assisted", () => T.assisted, () => (cfg.assisted ? T.yes : T.no)],
    ["area", () => T.areaTitle, () => T.areas[cfg.area]],
    ["tol", () => T.tolTitle, tolValue],
    ["audio", () => T.audioTitle, () => T.audios[AUDIO.indexOf(cfg.audio)]],
    ["trails", () => T.trailsOpt, () => (cfg.trails ? T.yes : T.no)],
    ["fps", () => T.fpsTitle, () => (cfg.fps ? `${cfg.fps} fps` : T.fpsAuto)],
    ["seconds", () => T.durTitle, () => durLabel(cfg.seconds)],
  ];

  function refresh() {
    $("#menuSettings").replaceChildren(...rows.map(([key, title, value]) => {
      const b = el("button", { className: "menu-item setting" }, [el("span", { textContent: title() }), el("small", { textContent: value() })]);
      b.dataset.setting = key;
      b.onclick = settings[key];
      return b;
    }));
    const chip = (key, text, cls = "") => {
      const b = el("button", { className: "opt " + cls, textContent: text });
      b.dataset.setting = key;
      b.onclick = settings[key];
      return b;
    };
    const chips = [chip("assisted", `${T.assisted}: ${cfg.assisted ? T.on : T.off}`, cfg.assisted ? "green" : "")];
    if (cfg.assisted) {
      chips.push(chip("arena", arena ? T.arenaRemove : T.arenaFind, arena ? "green" : ""),
        chip("area", `${T.areaChip}: ${T.areas[cfg.area]} ▾`), chip("tol", `${T.tolChip}: ${tolValue()} ▾`));
    }
    chips.push(chip("fps", `${cfg.fps ? cfg.fps + " fps" : "fps max"} ▾`), chip("seconds", `${durLabel(cfg.seconds)} ▾`));
    $("#camOptions").replaceChildren(...(cfg.assisted ? [el("p", { className: "cam-hint", textContent: arenaSearch === 1 ? T.arenaSearching : arenaSearch === 2 ? T.arenaNone : arena ? T.framing[Arena.framing(arena, preview.videoWidth / preview.videoHeight)] : T.hint })] : []), ...chips);
    $("#audioChip").textContent = `${T.audios[AUDIO.indexOf(cfg.audio)]} ▾`;
    layoutOverlay();
  }

  function pick(title, options, selected, onPick) {
    const box = $("#picker");
    $("#pickerTitle").textContent = title;
    $("#pickerList").replaceChildren(...options.map((text, i) => {
      const b = el("button", { className: "pick" + (i === selected ? " selected" : ""), textContent: text });
      b.onclick = () => { box.hidden = true; onPick(i); };
      return b;
    }));
    box.hidden = false;
  }
  $("#picker").addEventListener("click", e => { if (e.target === $("#picker")) $("#picker").hidden = true; });

  function sensitivityDialog() {
    const input = $("#sensRange");
    input.value = cfg.sensitivity;
    $("#sensValue").textContent = cfg.sensitivity;
    input.oninput = () => { $("#sensValue").textContent = input.value; };
    $("#sensMarks").replaceChildren(...[1, 50, 100].flatMap((n, i) => [el("b", { textContent: n }), el("span", { textContent: T.sens[i] })]));
    $("#sensTitle").textContent = T.sensTitle;
    $("#sensOk").textContent = T.confirm;
    $("#sensCancel").textContent = T.cancel;
    $("#sensOk").onclick = () => { $("#sens").hidden = true; set({ tol: 3, sensitivity: +input.value }); };
    $("#sensCancel").onclick = () => { $("#sens").hidden = true; };
    $("#sens").hidden = false;
  }

  /* ------------- camera: frame rate, watched area */

  async function applyFps(track) {
    try {
      const max = track.getCapabilities?.().frameRate?.max;
      const want = cfg.fps || (max ? Math.min(240, max) : 60);
      await track.applyConstraints({ frameRate: { ideal: want } });
    } catch { /* keep the current mode */ }
  }

  const ARENA_SNAP = 128;
  let arenaWorker = null, searchToken = 0;
  // The search takes a second or more: it runs in a worker, and on the page itself only if there is none.
  function searchArena(luma, green) {
    return new Promise(resolve => {
      const inPage = () => setTimeout(() => resolve(ArenaDetector.find(luma, ARENA_SNAP, green)), 0);
      try {
        arenaWorker ||= new Worker("arena-worker.js");
        arenaWorker.onmessage = e => resolve(e.data);
        arenaWorker.onerror = e => { e.preventDefault(); arenaWorker = null; inPage(); };
        arenaWorker.postMessage({ luma, green, size: ARENA_SNAP });
      } catch { arenaWorker = null; inPage(); }
    });
  }
  async function findArena() {
    if (arenaSearch === 1 || !preview.videoWidth) return;
    const token = ++searchToken;
    arenaSearch = 1;
    refresh();
    const canvas = el("canvas", { width: ARENA_SNAP, height: ARENA_SNAP });
    const ctx = canvas.getContext("2d", { willReadFrequently: true });
    ctx.drawImage(preview, 0, 0, ARENA_SNAP, ARENA_SNAP);
    const px = ctx.getImageData(0, 0, ARENA_SNAP, ARENA_SNAP).data;
    const luma = new Uint8Array(ARENA_SNAP * ARENA_SNAP);
    for (let i = 0, j = 0; i < luma.length; i++, j += 4) luma[i] = (px[j] * 3 + px[j + 1] * 6 + px[j + 2]) / 10;
    const found = await searchArena(luma, ArenaDetector.greenMask(px));
    if (token !== searchToken) return; // the camera was closed meanwhile
    arena = found;
    arenaSearch = arena ? 0 : 2;
    refresh();
  }

  let editing = null; // the area being set by hand, until it is confirmed
  async function editArea() {
    if (screen !== "camera") {
      await openCamera();
      if (screen !== "camera") return;
    }
    if (recorder) return;
    editing = { ...cfg.customArea };
    layoutOverlay();
  }
  function endEdit(save) {
    const edited = editing;
    editing = null;
    if (save && edited) set({ area: 3, customArea: edited });
    else layoutOverlay();
  }
  $("#areaOk").onclick = () => endEdit(true);
  $("#areaCancel").onclick = () => endEdit(false);

  // The overlay covers exactly the picture of the preview (object-fit: contain), so what is drawn is what is analysed.
  function layoutOverlay() {
    const box = $("#camOverlay");
    const vw = preview.videoWidth, vh = preview.videoHeight;
    box.hidden = !(screen === "camera" && vw && (cfg.assisted || editing));
    $("#areaEdit").hidden = !editing;
    $("#camBottom").hidden = !!editing;
    if (box.hidden) return;
    const W = preview.clientWidth, H = preview.clientHeight, s = Math.min(W / vw, H / vh);
    Object.assign(box.style, { left: `${(W - vw * s) / 2}px`, top: `${(H - vh * s) / 2}px`, width: `${vw * s}px`, height: `${vh * s}px` });
    const a = editing || area(), r = $("#areaRect");
    r.style.top = `${a.top * 100}%`;
    r.style.height = `${(a.bottom - a.top) * 100}%`;
    r.classList.toggle("editing", !!editing);
    r.hidden = !!arena && !editing;
    const shape = $("#arenaShape");
    shape.toggleAttribute("hidden", !arena || !!editing); // an SVG element has no .hidden
    if (arena && !editing) {
      // In the box's own fractions: the box is stretched to the picture, so a turn here is the turn on the screen.
      const e = shape.firstElementChild, line = shape.lastElementChild;
      for (const [k, v] of Object.entries({ cx: arena.cx, cy: arena.cy, rx: arena.rx, ry: arena.ry })) e.setAttribute(k, v * 100);
      e.setAttribute("transform", `rotate(${arena.angle * 180 / Math.PI} ${arena.cx * 100} ${arena.cy * 100})`);
      const ys = Array.from({ length: 72 }, (_, i) => Arena.point(arena, 2 * Math.PI * i / 72)[1]);
      line.setAttribute("x1", Arena.SPLIT * 100); line.setAttribute("x2", Arena.SPLIT * 100);
      line.setAttribute("y1", Math.min(...ys) * 100); line.setAttribute("y2", Math.max(...ys) * 100);
    }
    box.classList.toggle("editing", !!editing);
  }
  preview.addEventListener("loadedmetadata", layoutOverlay);
  preview.addEventListener("resize", layoutOverlay);
  window.addEventListener("resize", layoutOverlay);

  let drag = null;
  $("#camOverlay").addEventListener("pointerdown", e => {
    if (!editing) return;
    e.currentTarget.setPointerCapture(e.pointerId);
    const b = e.currentTarget.getBoundingClientRect(), at = (e.clientY - b.top) / b.height;
    const top = Math.abs(at - editing.top) < Math.abs(at - editing.bottom);
    drag = { top, y: top ? editing.top : editing.bottom, last: e.clientY, height: b.height };
  });
  $("#camOverlay").addEventListener("pointermove", e => {
    if (!drag || !editing) return;
    drag.y += (e.clientY - drag.last) / drag.height;
    drag.last = e.clientY;
    editing = drag.top ? AREA.withTop(editing, drag.y) : AREA.withBottom(editing, drag.y);
    layoutOverlay();
  });
  for (const ev of ["pointerup", "pointercancel"]) $("#camOverlay").addEventListener(ev, () => { drag = null; });

  /* ------------- paths of the tops */

  const TRAIL_SNAP = 128, TRAIL_EVERY_MS = 60, TRAIL_SETTLE_MS = 800, TRAIL_WIDTH = 540;
  let follow = null;       // the paths being followed while recording
  let pendingTrails = null; // the picture of the paths of the video just recorded, until the player opens
  let shownTrails = null;   // the picture on offer in the player

  function beginTrails() {
    endTrailLoop();
    pendingTrails = null;
    const t0 = performance.now();
    const f = follow = { tracker: new TrailTracker(TRAIL_SNAP, cfg.assisted ? watchedTest() : EVERYWHERE), background: null, arena };
    const canvas = el("canvas", { width: TRAIL_SNAP, height: TRAIL_SNAP });
    const ctx = canvas.getContext("2d", { willReadFrequently: true });
    const luma = new Uint8Array(TRAIL_SNAP * TRAIL_SNAP);
    f.loop = setInterval(() => {
      const now = performance.now() - t0;
      if (now < TRAIL_SETTLE_MS || !preview.videoWidth) return;
      if (!f.background) {
        const b = el("canvas", { width: TRAIL_WIDTH, height: Math.round(TRAIL_WIDTH * preview.videoHeight / preview.videoWidth) });
        b.getContext("2d").drawImage(preview, 0, 0, b.width, b.height);
        f.background = b;
      }
      ctx.drawImage(preview, 0, 0, TRAIL_SNAP, TRAIL_SNAP);
      const px = ctx.getImageData(0, 0, TRAIL_SNAP, TRAIL_SNAP).data;
      for (let i = 0, j = 0; i < luma.length; i++, j += 4) luma[i] = (px[j] * 3 + px[j + 1] * 6 + px[j + 2]) / 10;
      f.tracker.add(luma, now);
    }, TRAIL_EVERY_MS);
  }

  function endTrailLoop() { if (follow) clearInterval(follow.loop); }

  // The recording is over: draw the paths. They wait for the user's answer until the next recording.
  function endTrails() {
    const f = follow;
    follow = null;
    if (!f) return;
    clearInterval(f.loop);
    const trails = f.tracker.trails();
    if (!f.background || !trails.length) return;
    pendingTrails = { canvas: renderTrails(f.background, trails, f.arena), name: newFileName("jpg").replace("BeyVideo_", "BeyTrails_") };
  }

  // The player offers the picture in a small box at the bottom right: save it to the gallery or not.
  function offerTrails() {
    shownTrails = pendingTrails;
    pendingTrails = null;
    const card = $("#trailsCard");
    if (!shownTrails) { card.hidden = true; return; }
    const view = $("#trailsView");
    const c = shownTrails.canvas.cloneNode();
    c.getContext("2d").drawImage(shownTrails.canvas, 0, 0);
    view.replaceChildren(c);
    card.hidden = false;
  }
  function closeTrails() { shownTrails = null; $("#trailsCard").hidden = true; }
  $("#trailsSave").onclick = () => {
    const p = shownTrails;
    closeTrails();
    p?.canvas.toBlob(blob => { if (blob) saveToGallery(new File([blob], p.name, { type: "image/jpeg" }), "photo"); }, "image/jpeg", 0.95);
  };
  $("#trailsDiscard").onclick = closeTrails;

  /* ------------- assisted recording */

  const SNAP = 96, PREVIEW_LATENCY_MS = 60, FLIGHT_MS = 120;
  // Movement is looked for from this long after the button is pressed; the countdown starts a little later.
  const DETECT_AFTER_MS = 800, COUNTDOWN_AFTER_MS = 1500;
  let run = null;     // the assisted recording going on
  let audioCtx = null;

  function beginAssisted(rec) {
    const press = performance.now(), t0 = press + COUNTDOWN_AFTER_MS; // t0: the countdown starts
    const r = run = {
      t0, press, recStart: press, window: { start: 4000, end: 4600 }, bookmarks: [], verdict: null, timers: [], beeps: null,
      detector: new LaunchDetector(SNAP, watched(), sensitivity()),
    };
    rec.addEventListener("start", () => { r.recStart = performance.now(); }, { once: true });

    // Spoken by the browser's voice; beeps if it does not start talking.
    const synth = window.speechSynthesis;
    let spoke = false;
    const say = i => {
      const u = new SpeechSynthesisUtterance(T.words[i]);
      u.lang = LANG === "it" ? "it-IT" : "en-US";
      u.rate = 1.1;
      u.onstart = () => {
        spoke = true;
        if (i === 4) { r.window.start = performance.now() - t0; r.window.end = r.window.start + 600; }
      };
      if (i === 4) u.onend = () => { r.window.end = Math.max(r.window.start + 250, performance.now() - t0); };
      synth.speak(u);
    };
    const beep = () => {
      if (run !== r || !audioCtx || r.beeps) return;
      synth?.cancel();
      r.timers.forEach(clearTimeout);
      r.window = { start: 4000, end: 4600 };
      const wav = new DataView(countdownWav(5, 0)), n = (wav.byteLength - 44) / 2;
      const buf = audioCtx.createBuffer(1, n, 22050), data = buf.getChannelData(0);
      for (let i = 0; i < n; i++) data[i] = wav.getInt16(44 + i * 2, true) / 32768;
      r.beeps = audioCtx.createBufferSource();
      r.beeps.buffer = buf;
      r.beeps.connect(audioCtx.destination);
      r.beeps.start(0, clamp((performance.now() - t0) / 1000, 0, 4));
    };
    try { audioCtx ||= new (window.AudioContext || window.webkitAudioContext)(); audioCtx.resume(); } catch { audioCtx = null; }
    if (synth) {
      synth.cancel();
      // A silent word inside the tap, as iOS requires; the real ones follow when the countdown starts.
      const unlock = new SpeechSynthesisUtterance(" ");
      unlock.volume = 0;
      synth.speak(unlock);
      for (let i = 0; i < 5; i++) r.timers.push(setTimeout(() => say(i), COUNTDOWN_AFTER_MS + i * 1000));
      r.timers.push(setTimeout(() => { if (!spoke) beep(); }, COUNTDOWN_AFTER_MS + 900));
    } else r.timers.push(setTimeout(beep, COUNTDOWN_AFTER_MS));

    const canvas = el("canvas", { width: SNAP, height: SNAP });
    const ctx = canvas.getContext("2d", { willReadFrequently: true });
    const luma = new Uint8Array(SNAP * SNAP);
    r.loop = setInterval(() => {
      const now = performance.now(), elapsed = now - t0, sincePress = now - press;
      const step = Math.floor(elapsed / 1000);
      const word = elapsed < 0 ? "" : step < 4 ? T.words[step] : elapsed < Math.max(r.window.end, 4600) + 900 ? T.words[4] : "";
      const big = $("#countWord");
      big.textContent = word;
      big.classList.toggle("long", word.length > 2);
      if (sincePress < DETECT_AFTER_MS || !preview.videoWidth) return;
      ctx.drawImage(preview, 0, 0, SNAP, SNAP);
      const px = ctx.getImageData(0, 0, SNAP, SNAP).data;
      for (let i = 0, j = 0; i < luma.length; i++, j += 4) luma[i] = (px[j] * 3 + px[j + 1] * 6 + px[j + 2]) / 10;
      r.detector.add(luma, sincePress - PREVIEW_LATENCY_MS - FLIGHT_MS); // from the press
      while (r.bookmarks.length < r.detector.moves.length) {
        const move = r.detector.moves[r.bookmarks.length];
        let kind = "motion";
        if (move.first) {
          kind = judgeLaunch(move.time - COUNTDOWN_AFTER_MS, r.window);
          // Of two early starts, only the half of the screen that moved first is shown.
          if (kind === "early" && r.earlyShown) { /* the other half moved first */ }
          else if (kind !== "onTime") { if (kind === "early") r.earlyShown = true; showFoul(move.side, T[kind]); }
        }
        r.bookmarks.push({ at: press + move.time + FLIGHT_MS, kind, side: move.side });
      }
    }, 33);
  }

  // A red frame and a message: all around the screen, or over the half where the blader is.
  function showFoul(side, text) {
    const box = el("div", { className: "foul " + side }, [el("span", { textContent: side === "any" ? text : `${T.sides[side]}\n${text}` })]);
    $("#foul").append(box);
    $("#foul").hidden = false;
  }

  function endAssisted() {
    const r = run;
    run = null;
    $("#countWord").textContent = "";
    $("#foul").hidden = true;
    $("#foul").replaceChildren();
    if (!r) return null;
    clearInterval(r.loop);
    r.timers.forEach(clearTimeout);
    window.speechSynthesis?.cancel();
    try { r.beeps?.stop(); } catch { /* already over */ }
    return {
      countdownStartMs: r.t0 - r.recStart,
      launch: { from: (r.t0 + r.window.start - r.recStart) / 1000, to: (r.t0 + r.window.end - r.recStart) / 1000 },
      bookmarks: r.bookmarks.map(b => ({ time: Math.max(0, b.at - r.recStart) / 1000, kind: b.kind, side: b.side })),
    };
  }

  /* ------------- player: bookmarks and soundtrack */

  let session = null, beepTrack = null;

  // "LAUNCH" above the slider, over the stretch of video where the word is said.
  function showLaunch(s) {
    const bar = $("#launchBar");
    bar.hidden = $("#launchTicks").hidden = !s?.launch || s.launch.from >= (dur() || 0);
    if (bar.hidden) return;
    for (const [i, t] of [s.launch.from, s.launch.to].entries())
      $("#launchTicks").children[i].style.setProperty("--at", clamp(t / dur(), 0, 1));
    bar.style.setProperty("--from", clamp(s.launch.from / dur(), 0, 1));
    bar.style.setProperty("--to", clamp(s.launch.to / dur(), 0, 1));
    $("#launchLabel").textContent = LANG === "it" ? "LANCIO" : "LAUNCH";
    const tick = () => {
      if (session !== s) return;
      bar.classList.toggle("on", video.currentTime >= s.launch.from && video.currentTime <= s.launch.to);
      requestAnimationFrame(tick);
    };
    tick();
  }

  function playerReady(s) {
    playerClosed();
    offerTrails();
    session = s;
    showLaunch(s);
    $("#audioChip").hidden = !session;
    $("#bookmarks").hidden = !session?.bookmarks.length;
    if (!session) return;
    $("#bookmarks").replaceChildren(...session.bookmarks.map(b => {
      const side = T.sides[b.side];
      const pin = el("button", { className: "pin " + b.kind, title: T.bookmark }, side ? [el("small", { textContent: T.sideLetters[b.side] })] : []);
      pin.setAttribute("aria-label", `${T.bookmark} ${formatTime(b.time)}${side ? ` (${side})` : ""}`);
      pin.style.setProperty("--at", clamp(b.time / (dur() || 1), 0, 1));
      pin.onclick = () => { pause(); goFrame(frameOf(b.time)); };
      return pin;
    }));
    beepTrack = new Audio(URL.createObjectURL(new Blob([countdownWav(dur(), session.countdownStartMs)], { type: "audio/wav" })));
    applyAudio();
  }
  function playerClosed() {
    closeTrails();
    if (beepTrack) { beepTrack.pause(); URL.revokeObjectURL(beepTrack.src); }
    beepTrack = null;
    session = null;
    $("#launchBar").hidden = $("#launchTicks").hidden = true;
    $("#audioChip").hidden = true;
    $("#bookmarks").hidden = true;
  }
  function applyAudio() {
    video.muted = !!session && cfg.audio === "countdown";
    syncBeeps();
  }
  function syncBeeps() {
    const a = beepTrack;
    if (!a) return;
    if (video.paused || cfg.audio === "ambient" || screen !== "player") { a.pause(); return; }
    for (const k of ["preservesPitch", "webkitPreservesPitch", "mozPreservesPitch"]) { try { a[k] = false; } catch {} }
    if (a.playbackRate !== video.playbackRate) { try { a.playbackRate = video.playbackRate; } catch {} }
    if (Math.abs(a.currentTime - video.currentTime) > 0.12 * Math.max(1, video.playbackRate)) a.currentTime = video.currentTime;
    if (a.paused) a.play().catch(() => {});
  }
  for (const ev of ["play", "pause", "seeked", "ratechange"]) video.addEventListener(ev, syncBeeps);
  setInterval(syncBeeps, 200);
  $("#audioChip").onclick = () => { pause(); settings.audio(); };

  /* ------------- share: 1080x1920, 30 fps, with the ambient audio */

  let sharing = null;

  async function renderSocial(blob, s, choice, ctx, signal) {
    if (!window.MediaRecorder || !HTMLCanvasElement.prototype.captureStream) throw new Error("unsupported");
    const src = el("video", { muted: true, playsInline: true, preload: "auto" });
    const url = URL.createObjectURL(blob);
    let rec = null, timer = 0;
    const sources = [];
    try {
      src.src = url;
      await waitEvent(src, "loadeddata", 20000);
      const portrait = src.videoHeight >= src.videoWidth;
      const canvas = el("canvas", { width: portrait ? 1080 : 1920, height: portrait ? 1920 : 1080 });
      const g = canvas.getContext("2d");
      const k = Math.min(canvas.width / src.videoWidth, canvas.height / src.videoHeight);
      const w = src.videoWidth * k, h = src.videoHeight * k;
      const draw = () => {
        g.fillStyle = "#000";
        g.fillRect(0, 0, canvas.width, canvas.height);
        g.drawImage(src, (canvas.width - w) / 2, (canvas.height - h) / 2, w, h);
      };
      draw();

      const buffers = [];
      if (!s || choice !== "countdown") {
        try { buffers.push(await ctx.decodeAudioData(await blob.arrayBuffer())); }
        catch (e) { if (s) throw e; throw new Error("audio"); }
      }
      if (s && choice !== "ambient") buffers.push(await ctx.decodeAudioData(countdownWav(dur(), s.countdownStartMs)));
      const dest = ctx.createMediaStreamDestination();
      for (const b of buffers) {
        const node = ctx.createBufferSource();
        node.buffer = b;
        node.connect(dest);
        sources.push(node);
      }
      const stream = new MediaStream([...canvas.captureStream(30).getVideoTracks(), ...dest.stream.getAudioTracks()]);
      const mime = pickMime();
      rec = new MediaRecorder(stream, { ...(mime && { mimeType: mime }), videoBitsPerSecond: 10_000_000, audioBitsPerSecond: 128_000 });
      const parts = [];
      rec.ondataavailable = e => { if (e.data?.size) parts.push(e.data); };
      const stopped = new Promise(r => { rec.onstop = r; });
      const ended = new Promise((resolve, reject) => {
        src.onended = resolve;
        src.onerror = () => reject(new Error("playback"));
        signal.addEventListener("abort", () => reject(new DOMException("cancelled", "AbortError")), { once: true });
      });
      ended.catch(() => {});
      signal.throwIfAborted?.();
      await ctx.resume();
      rec.start(1000);
      await src.play();
      sources.forEach(n => n.start());
      const total = dur() || 1;
      timer = setInterval(() => {
        draw();
        $("#shareBar").value = Math.min(1, src.currentTime / total);
      }, 1000 / 30);
      await ended;
      clearInterval(timer);
      rec.stop();
      await stopped;
      const type = (rec.mimeType || mime || "video/webm").split(";")[0];
      const base = current.name.replace(/\.[^.]+$/, "");
      return new File(parts, `${base}_social.${type.includes("mp4") ? "mp4" : "webm"}`, { type });
    } finally {
      clearInterval(timer);
      if (rec && rec.state !== "inactive") rec.stop();
      sources.forEach(n => { try { n.stop(); } catch {} });
      src.pause();
      src.removeAttribute("src");
      URL.revokeObjectURL(url);
    }
  }

  async function handOver(file) {
    try { await navigator.share({ files: [file] }); }
    catch (e) {
      // Converting took longer than the tap is valid for: ask for a second tap.
      if (e && e.name === "NotAllowedError") {
        offerSave(file, "video");
        $("#saveText").textContent = T.shareReady;
        $("#saveGo").textContent = T.share;
      }
    }
  }

  async function share() {
    if (!current.blob || sharing) return;
    pause();
    // Social copies always keep the ambient audio, whatever is chosen for playback.
    const s = session, choice = "ambient", blob = current.blob;
    const ctx = new (window.AudioContext || window.webkitAudioContext)();
    ctx.resume();
    sharing = new AbortController();
    $("#shareBar").value = 0;
    $("#shareBox").hidden = false;
    let file = null;
    try {
      file = await renderSocial(blob, s, choice, ctx, sharing.signal);
    } catch (e) {
      if (e.name !== "AbortError") {
        console.warn("social export failed", e);
        file = new File([blob], current.name, { type: blob.type || "video/mp4" });
        if (e.message !== "audio") toast(T.shareOriginal);
      }
    } finally {
      ctx.close();
      sharing = null;
      $("#shareBox").hidden = true;
    }
    if (file && current.blob === blob) await handOver(file);
  }
  $("#shareCancel").onclick = () => sharing?.abort();

  for (const [sel, key] of [["#areaEditHint", "editHint"], ["#areaOk", "confirm"], ["#areaCancel", "cancel"], ["#shareCancel", "cancel"],
    ["#shareBox [data-i18n=preparing]", "preparing"], ["#shareBox [data-i18n=keepOpen]", "keepOpen"]]) $(sel).textContent = T[key];
  refresh();

  return {
    applyFps,
    maxMs: () => cfg.seconds * 1000,
    canRecord: () => !editing,
    recordingStarted(rec) {
      $("#camOptions").hidden = true;
      if (cfg.trails) beginTrails();
      if (cfg.assisted) beginAssisted(rec);
    },
    recordingStopped() { endTrails(); return endAssisted(); },
    cameraClosed() {
      endTrailLoop();
      follow = null;
      endAssisted();
      editing = null;
      arena = null;
      arenaSearch = 0;
      searchToken++;
      refresh();
      $("#camOptions").hidden = false;
      $("#camBottom").hidden = false;
      $("#camOverlay").hidden = true;
      $("#areaEdit").hidden = true;
    },
    screenChanged() { layoutOverlay(); syncBeeps(); },
    playerReady, playerClosed, applyAudio, share,
    cancelShare: () => sharing?.abort(),
  };
})();
