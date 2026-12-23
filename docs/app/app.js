"use strict";
// BeyVideoAssist PWA: record or open a video, replay it in slow motion, frame by frame, with a jog wheel.
// Everything stays in memory: nothing is uploaded and nothing is stored unless you tap Save.

const STR = {
  it: {
    tagline: "Registra una battaglia e rivedila al rallentatore, fotogramma per fotogramma.",
    record: "Registra", open: "Apri un video",
    iosHint: "Su iPhone, per i 240 fps: registra in «Slow-mo» con l'app Fotocamera, poi tocca «Apri un video». Per mettere un video o una foto nell'app Foto, tocca ⬇ o 📷 e scegli «Salva video» / «Salva immagine».",
    installHint: "Per averla come un'app: tocca Condividi → «Aggiungi alla schermata Home».",
    version: "Versione", checkingUpdates: "Cerco aggiornamenti…", updating: "Installo l'aggiornamento…",
    privacy: "🔒 Il video resta solo sul telefono, in memoria: niente viene caricato o salvato se non tocchi Salva.",
    back: "Indietro", newVideo: "Nuovo video", save: "Salva", share: "Condividi",
    prevFrame: "Fotogramma precedente", nextFrame: "Fotogramma successivo", playPause: "Play/pausa",
    frame: "fot.", analysing: "Analizzo il video…", starting: "Avvio fotocamera…",
    cameraError: "Fotocamera non disponibile o permesso negato.",
    recNotSupported: "Questo browser non può registrare video. Usa «Apri un video».",
    loadFail: "Questo video non si può aprire nel browser.",
    noAudio: "Microfono non disponibile: registro senza audio.",
    shareFail: "Condivisione non disponibile su questo browser.",
    photo: "Foto del fotogramma", photoFail: "Impossibile creare la foto",
    savedGalleryVideo: "Video salvato in Download: lo trovi nella Galleria", savedGalleryPhoto: "Foto salvata in Download: la trovi nella Galleria",
    savedVideo: "Video salvato nei download", savedPhoto: "Foto salvata nei download",
    trailsTitle: "Salvare le tracce?", trailsSave: "Salva", trailsDiscard: "Non salvare",
    readyVideo: "Video pronto", readyPhoto: "Foto pronta", saveToPhotos: "Salva nelle Foto",
    menu: "Menu", whatsNew: "Novità", guide: "Guida", about: "Informazioni", sourceCode: "Codice sorgente su GitHub", webApp: "App web",
    aboutText: "App gratuita e open source per rivedere le battaglie al rallentatore. Il codice, le versioni Android e le segnalazioni sono sul repository GitHub.",
    openRepo: "Apri il repository", license: "Licenza GNU GPL v3.0",
  },
  en: {
    tagline: "Record a battle and replay it in slow motion, frame by frame.",
    record: "Record", open: "Open a video",
    iosHint: "On iPhone, for 240 fps: record in “Slo-mo” with the Camera app, then tap “Open a video”. To put a video or photo in the Photos app, tap ⬇ or 📷 and choose “Save Video” / “Save Image”.",
    installHint: "To use it like an app: tap Share → “Add to Home Screen”.",
    version: "Version", checkingUpdates: "Checking for updates…", updating: "Installing the update…",
    privacy: "🔒 The video stays on your phone, in memory: nothing is uploaded or saved unless you tap Save.",
    back: "Back", newVideo: "New video", save: "Save", share: "Share",
    prevFrame: "Previous frame", nextFrame: "Next frame", playPause: "Play/pause",
    frame: "fr.", analysing: "Analysing the video…", starting: "Starting camera…",
    cameraError: "Camera unavailable or permission denied.",
    recNotSupported: "This browser cannot record video. Use “Open a video”.",
    loadFail: "This video cannot be opened in the browser.",
    noAudio: "Microphone unavailable: recording without audio.",
    shareFail: "Sharing is not available in this browser.",
    photo: "Frame photo", photoFail: "Could not create the photo",
    savedGalleryVideo: "Video saved to Download: you'll find it in the Gallery", savedGalleryPhoto: "Photo saved to Download: you'll find it in the Gallery",
    savedVideo: "Video saved to downloads", savedPhoto: "Photo saved to downloads",
    trailsTitle: "Save the trails?", trailsSave: "Save", trailsDiscard: "Don't save",
    readyVideo: "Video ready", readyPhoto: "Photo ready", saveToPhotos: "Save to Photos",
    menu: "Menu", whatsNew: "What's new", guide: "Guide", about: "About", sourceCode: "Source code on GitHub", webApp: "Web app",
    aboutText: "Free, open-source app to review battles in slow motion. Source code, Android releases and issues are on the GitHub repository.",
    openRepo: "Open the repository", license: "GNU GPL v3.0 license",
  },
};
const LANG = (navigator.language || "en").toLowerCase().startsWith("it") ? "it" : "en";
const T = STR[LANG];
document.documentElement.lang = LANG;
document.querySelectorAll("[data-i18n]").forEach(el => { el.textContent = T[el.dataset.i18n]; });
document.querySelectorAll("[data-i18n-title]").forEach(el => {
  el.title = T[el.dataset.i18nTitle];
  el.setAttribute("aria-label", T[el.dataset.i18nTitle]);
});

const $ = s => document.querySelector(s);
const clamp = (v, lo, hi) => Math.min(hi, Math.max(lo, v));
const sleep = ms => new Promise(r => setTimeout(r, ms));
const SPEEDS = [0.1, 0.25, 0.5, 1, 2, 4, 8];
const SPEED_LABEL = { 0.1: "0.1×", 0.25: "¼×", 0.5: "½×", 1: "1×", 2: "2×", 4: "4×", 8: "8×" };

function waitEvent(target, ev, timeoutMs) {
  return new Promise((resolve, reject) => {
    const h = () => { clearTimeout(t); resolve(); };
    const t = setTimeout(() => { target.removeEventListener(ev, h); reject(new Error("timeout")); }, timeoutMs);
    target.addEventListener(ev, h, { once: true });
  });
}

let toastTimer = 0;
function toast(msg) {
  const el = $("#toast");
  el.textContent = msg;
  el.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.hidden = true; }, 3500);
}

const APP_VERSION = "1.4.2";
// Shown once after an update. Add the new version on top at every release of the web app.
const NEWS = [
  { version: "1.4.2", it: [
    "In caso di partenza anticipata si illumina solo la metà dello schermo che si è mossa per prima, sinistra o destra (anche se la rail non è stata trovata).",
    "Se l'intera scena si sposta insieme (la videocamera è stata mossa o urtata) il movimento viene ignorato.",
    "Non compare più un «3» prima dell'inizio del vero conto alla rovescia."],
    en: [
    "On an early start only the half of the screen that moved first lights up, left or right (also when the rail was not found).",
    "If the whole scene moves together (the camera was moved or bumped) the movement is ignored.",
    "No \"3\" is shown before the real countdown starts."] },
  { version: "1.4.1", it: [
    "Il conto alla rovescia parte 1,5 secondi dopo il tocco su registra e i movimenti sono controllati da 0,8 secondi dopo il tocco.",
    "Le tracce delle due trottole (mai più di due) compaiono a fine video in un riquadro in basso a destra, dove scegli se salvarle. Le tracce sono facoltative, dal menu.",
    "La condivisione usa sempre l'audio dell'ambiente."],
    en: [
    "The countdown starts 1.5 seconds after you tap record, and movement is watched from 0.8 seconds after the tap.",
    "The trails of the two tops (never more than two) appear at the end of the video in a box at the bottom right, where you choose whether to save them. Trails are optional, from the menu.",
    "Sharing always uses the ambient audio."] },
  { version: "1.4.0", it: [
    "Al termine di ogni video l'app disegna un'immagine dell'arena con il percorso di ogni trottola, ognuno di un colore diverso.",
    "Quando avvii una nuova registrazione ti chiede se salvare l'immagine nella Galleria."],
    en: [
    "At the end of each video the app draws an image of the arena with the path of each top, every path in a different colour.",
    "When you start a new recording it asks whether to save that image to the Gallery."] },
  { version: "1.3.1", it: [
    "La rail ora si trova dal suo colore verde, e funziona molto meglio sulle arene vere (provata su video di incontri reali). Se non c'è una rail verde, l'app cerca ancora la forma.",
    "La ricerca non blocca più la pagina."],
    en: [
    "The rail is now found by its green colour, which works much better on real arenas (tested on videos of real matches). If there is no green rail, the app still looks for the shape.",
    "The search no longer freezes the page."] },
  { version: "1.3.0", it: [
    "Rileva la rail: l'app trova l'arena nell'inquadratura, anche se è ruotata, e osserva solo l'interno, così mani e lanciatore fuori non contano.",
    "Ogni blader ha una metà dello schermo. Un lancio anticipato o in ritardo illumina di rosso quella metà, e i segnalibri dicono se era la sinistra o la destra. Ogni metà è giudicata per conto suo.",
    "L'app ti dice se il telefono non è nella posizione migliore, oppure che lo è: arena intera, al centro, telefono dritto."],
    en: [
    "Detect the rail: the app finds the arena in the frame, even if it is turned, and watches only the inside of it, so hands and the launcher outside do not count.",
    "Each blader has one half of the screen. An early or late launch lights up that half in red, and the bookmarks say whether it was the left or the right. Each half is judged on its own.",
    "The app tells you if the phone is not in the best position, or that it is: whole arena in view, in the middle, upright."] },
  { version: "1.2.0", it: ["Nuova guida all'uso: menu ⋮, Guida. Spiega la modalità assistita e cosa vogliono dire i colori dei segnalibri, e funziona anche offline."],
    en: ["New user guide: ⋮ menu, Guide. It explains assisted mode and what the bookmark colors mean, and works offline."] },
  { version: "1.1.0", it: ["Nei video assistiti c'è la scritta LANCIO sopra la barra del video, con due tacche sulla barra dall'inizio alla fine della parola."],
    en: ["Assisted videos show LAUNCH above the video bar, with two marks on the bar from the start to the end of the word."] },
  { version: "1.0.0", it: [
    "Modalità assistita: conto alla rovescia e contorno rosso se una trottola parte troppo presto o troppo tardi, con area e tolleranza regolabili.",
    "Segnalibri sulla barra del video dove c'è stato movimento: li tocchi e vai a quel punto.",
    "Scegli cosa sentire e condividere: solo il conto alla rovescia, solo l'ambiente o entrambi.",
    "Scelta di fotogrammi al secondo e durata massima, e condivisione in 1080×1920 per i social.",
    "Tutte le impostazioni sono nel menu ⋮.",
  ], en: [
    "Assisted mode: countdown and a red frame if a top starts too early or too late, with adjustable area and tolerance.",
    "Bookmarks on the timeline where something moved: tap one to jump there.",
    "Choose what you hear and share: the countdown only, the ambient audio only, or both.",
    "Choose frame rate and maximum length, and share at 1080×1920 for social networks.",
    "All settings are in the ⋮ menu.",
  ] },
  { version: "0.6.0", it: ["Dopo ogni aggiornamento l'app mostra cosa è cambiato."], en: ["After every update the app shows what has changed."] },
];
// A service worker already in control at load time means this is not the first visit.
const RETURNING = !!navigator.serviceWorker?.controller;
const screens = { splash: $("#splash"), home: $("#home"), camera: $("#camera"), player: $("#player"), about: $("#about"), guide: $("#guide") };
let screen = "splash";
let aboutReturn = "home";
function show(name) {
  screen = name;
  for (const [k, el] of Object.entries(screens)) el.hidden = k !== name;
  if (name === "player") requestAnimationFrame(() => { drawWheel(); applyZoom(); });
  if (typeof features !== "undefined") features.screenChanged();
}

/* ---------------- Home ---------------- */

const isIOS = /iPhone|iPad|iPod/.test(navigator.userAgent) ||
  (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
const standalone = matchMedia("(display-mode: standalone)").matches || navigator.standalone === true;
if (isIOS) {
  $("#iosHint").hidden = false;
  if (!standalone) $("#installHint").hidden = false;
}

$("#btnRecord").onclick = openCamera;
$("#btnOpen").onclick = () => $("#fileInput").click();
$("#fileInput").onchange = e => {
  const f = e.target.files[0];
  e.target.value = "";
  if (f) openPlayer(f, f.name);
};

/* ---------------- Camera ---------------- */

const preview = $("#preview");
let camStream = null, recorder = null, chunks = [], recStart = 0, recTimer = 0, recMime = "";

function camLabel() {
  const s = camStream?.getVideoTracks()[0]?.getSettings() || {};
  $("#camLabel").textContent = s.width ? `${Math.round(s.frameRate || 30)} fps · ${s.width}×${s.height}` : "";
}

async function openCamera() {
  if (!navigator.mediaDevices?.getUserMedia) { toast(T.cameraError); return; }
  show("camera");
  $("#camLabel").textContent = T.starting;
  const video = { facingMode: { ideal: "environment" }, width: { ideal: 1280 }, height: { ideal: 720 }, frameRate: { ideal: 60 } };
  try {
    camStream = await navigator.mediaDevices.getUserMedia({ video, audio: true });
  } catch {
    try {
      camStream = await navigator.mediaDevices.getUserMedia({ video, audio: false });
      toast(T.noAudio);
    } catch {
      camStream = null;
      show("home");
      toast(T.cameraError);
      return;
    }
  }
  if (screen !== "camera") { closeCamera(); return; } // user went back while the prompt was open
  // The frame rate chosen in the settings, or the highest the camera offers.
  await features.applyFps(camStream.getVideoTracks()[0]);
  preview.srcObject = camStream;
  preview.play().catch(() => {});
  camLabel();
}

function closeCamera() {
  if (recorder && recorder.state !== "inactive") { recorder.onstop = null; recorder.stop(); }
  recorder = null;
  clearInterval(recTimer);
  features.cameraClosed();
  camStream?.getTracks().forEach(t => t.stop());
  camStream = null;
  preview.srcObject = null;
  $("#recBtn").classList.remove("recording");
  $("#recTime").hidden = true;
}

function pickMime() {
  if (!window.MediaRecorder) return "";
  return [
    "video/mp4;codecs=avc1.42E01F,mp4a.40.2", "video/mp4;codecs=avc1,mp4a.40.2", "video/mp4",
    "video/webm;codecs=vp9,opus", "video/webm;codecs=vp8,opus", "video/webm",
  ].find(m => MediaRecorder.isTypeSupported(m)) || "";
}

function startRecording() {
  if (!window.MediaRecorder) { toast(T.recNotSupported); return; }
  if (!camStream || !features.canRecord()) return;
  chunks = [];
  recMime = pickMime();
  const fps = camStream.getVideoTracks()[0].getSettings().frameRate || 30;
  const opts = {
    videoBitsPerSecond: Math.round(clamp(fps * 200_000, 6_000_000, 24_000_000)),
    audioBitsPerSecond: 128_000,
    videoKeyFrameIntervalDuration: 200, // frequent keyframes = fast seeks (Chrome only, ignored elsewhere)
  };
  if (recMime) opts.mimeType = recMime;
  try { recorder = new MediaRecorder(camStream, opts); }
  catch { recorder = new MediaRecorder(camStream); }
  recorder.ondataavailable = e => { if (e.data && e.data.size) chunks.push(e.data); };
  recorder.onstop = onRecordingStopped;
  features.recordingStarted(recorder);
  recorder.start(1000);
  recStart = performance.now();
  $("#recBtn").classList.add("recording");
  $("#recTime").hidden = false;
  $("#recTime").textContent = "0:00";
  recTimer = setInterval(() => {
    const ms = performance.now() - recStart;
    $("#recTime").textContent = formatClock(ms / 1000);
    if (ms >= features.maxMs()) stopRecording();
  }, 200);
}

function stopRecording() {
  clearInterval(recTimer);
  if (recorder && recorder.state !== "inactive") recorder.stop();
}

function onRecordingStopped() {
  const type = (recorder?.mimeType || recMime || "video/webm").split(";")[0];
  const blob = new Blob(chunks, { type });
  chunks = [];
  recorder = null;
  const session = features.recordingStopped();
  closeCamera();
  if (!blob.size) { show("home"); toast(T.loadFail); return; }
  openPlayer(blob, newFileName(type.includes("mp4") ? "mp4" : "webm"), session);
}

$("#recBtn").onclick = () => {
  if (recorder && recorder.state === "recording") stopRecording();
  else startRecording();
};
$("#camBack").onclick = () => { closeCamera(); show("home"); };

function newFileName(ext) {
  const d = new Date(), p = n => String(n).padStart(2, "0");
  return `BeyVideo_${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}_${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}.${ext}`;
}

/* ---------------- Player ---------------- */

const video = $("#video");
let current = { url: null, blob: null, name: "" };
let fps = 30;          // frame rate of the open video, measured
let pos = 0;           // position shown to the user (seconds)
let speed = 1;         // last chosen speed
let dragging = false;  // slider in use

const dur = () => (isFinite(video.duration) ? video.duration : 0);
const frameOf = t => Math.max(0, Math.floor(t * fps + 0.01));
const lastFrame = () => Math.max(0, Math.ceil(dur() * fps - 0.01) - 1);

function setBusy(text) {
  $("#busy").hidden = !text;
  $("#busyText").textContent = text || "";
}

function setPitch() {
  // Audio follows the speed, like a tape: lower pitch when slower.
  try { video.preservesPitch = false; } catch {}
  try { video.webkitPreservesPitch = false; } catch {}
  try { video.mozPreservesPitch = false; } catch {}
}

async function openPlayer(blob, name, session = null) {
  video.pause();
  features.playerClosed();
  if (current.url) URL.revokeObjectURL(current.url);
  current = { url: URL.createObjectURL(blob), blob, name };
  show("player");
  resetZoom();
  setBusy(T.analysing);
  pos = 0;
  video.muted = true;
  video.src = current.url;
  video.load();
  try {
    await waitEvent(video, "loadeddata", 20000);
  } catch {
    setBusy(null);
    closePlayer();
    toast(T.loadFail);
    return;
  }
  await fixDuration();
  fps = await probeFps();
  video.pause();
  video.playbackRate = 1;
  speed = 1;
  setPitch();
  await seekAndWait(0.5 / fps);
  video.muted = false;
  features.playerReady(session);
  $("#slider").max = lastFrame();
  $("#fpsText").textContent = `${Math.round(fps)} fps`;
  setBusy(null);
  updateUI();
}

// Recordings without an index (some WebM files) report an infinite duration until the end is reached once.
async function fixDuration() {
  if (isFinite(video.duration) && video.duration > 0) return;
  video.currentTime = 1e101;
  await waitEvent(video, "durationchange", 5000).catch(() => {});
  await seekAndWait(0);
}

async function seekAndWait(t) {
  video.currentTime = t;
  await waitEvent(video, "seeked", 5000).catch(() => {});
}

// Measures the real frame rate: plays a slice muted at 0.1x and reads the timestamps of the frames shown.
// Slow enough that the screen shows every frame even of a 240 fps video.
async function probeFps() {
  if (!("requestVideoFrameCallback" in HTMLVideoElement.prototype)) return 30;
  const times = new Set();
  let running = true;
  const cb = (now, meta) => { times.add(Math.round(meta.mediaTime * 1e6)); if (running) video.requestVideoFrameCallback(cb); };
  video.requestVideoFrameCallback(cb);
  try { video.playbackRate = 0.1; } catch { video.playbackRate = 0.25; }
  try { await video.play(); } catch { running = false; return 30; }
  const t0 = performance.now();
  while (performance.now() - t0 < 1600 && times.size < 24) await sleep(50);
  running = false;
  video.pause();
  const sorted = [...times].sort((a, b) => a - b).map(u => u / 1e6);
  const deltas = [];
  for (let i = 1; i < sorted.length; i++) deltas.push(sorted[i] - sorted[i - 1]);
  if (deltas.length < 2) return 30;
  // The shortest gaps are single frames (longer ones are frames the screen skipped); take their median.
  deltas.sort((a, b) => a - b);
  const small = deltas.filter(d => d <= deltas[0] * 1.5);
  const frame = small[Math.floor(small.length / 2)];
  let f = 1 / frame;
  const common = [15, 24, 25, 30, 48, 50, 60, 90, 100, 120, 240, 480, 960];
  const near = common.find(c => Math.abs(c - f) / c < 0.05);
  if (near) f = near;
  return clamp(f, 1, 1000);
}

function closePlayer() {
  features.cancelShare();
  features.playerClosed();
  video.pause();
  video.removeAttribute("src");
  video.load();
  if (current.url) URL.revokeObjectURL(current.url);
  current = { url: null, blob: null, name: "" };
  show("home");
}

/* Seek coalescing: one seek in flight, only the latest target kept, so scrubbing never lags behind the finger. */
const seeker = {
  target: null, busy: false, timer: 0,
  request(t) {
    this.target = t;
    if (!this.busy) this.next();
  },
  next() {
    clearTimeout(this.timer);
    if (this.target == null) { this.busy = false; return; }
    this.busy = true;
    const t = this.target;
    this.target = null;
    video.currentTime = t;
    this.timer = setTimeout(() => this.next(), 400); // fallback if "seeked" never comes
  },
};
video.addEventListener("seeked", () => { if (seeker.busy) seeker.next(); });

function goFrame(f) {
  f = clamp(f, 0, lastFrame());
  pos = Math.min(dur(), (f + 0.5) / fps); // middle of the frame: always lands on frame f
  seeker.request(pos);
  updateUI();
}

function step(n) {
  pause();
  goFrame(frameOf(pos) + n);
}

function pause() {
  if (!current.blob) return;
  if (!video.paused) {
    video.pause();
    pos = video.currentTime;
  }
  updateUI();
}

function play(rate) {
  if (rate) speed = rate;
  try { video.playbackRate = speed; } catch { video.playbackRate = 1; speed = 1; }
  setPitch();
  if (seeker.busy || seeker.target != null) video.currentTime = pos;
  video.play().catch(() => {});
  updateUI();
}

function togglePlay() {
  if (video.paused) play(); else pause();
}

// Keep the shown position in step with the frame actually on screen.
function trackFrames() {
  if ("requestVideoFrameCallback" in HTMLVideoElement.prototype) {
    const cb = (now, meta) => {
      if (!seeker.busy && seeker.target == null && !jog) { pos = meta.mediaTime; updateUI(); }
      video.requestVideoFrameCallback(cb);
    };
    video.requestVideoFrameCallback(cb);
  } else {
    video.addEventListener("timeupdate", () => { if (!seeker.busy && !jog) { pos = video.currentTime; updateUI(); } });
  }
}
trackFrames();
video.addEventListener("play", updateUI);
video.addEventListener("pause", updateUI);

function formatClock(s) {
  s = Math.max(0, s);
  return `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, "0")}`;
}
function formatTime(s) {
  s = Math.max(0, s);
  const cs = Math.floor((s * 100) % 100);
  return `${formatClock(s)}.${String(cs).padStart(2, "0")}`;
}

const PLAY_PATH = "M8 5v14l11-7z", PAUSE_PATH = "M6 19h4V5H6v14zm8-14v14h4V5h-4z";
function updateUI() {
  if (screen !== "player") return;
  $("#timeText").textContent = `${formatTime(pos)} / ${formatTime(dur())}`;
  $("#frameText").textContent = `${T.frame} ${frameOf(pos) + 1} / ${lastFrame() + 1}`;
  if (!dragging) $("#slider").value = frameOf(pos);
  $("#playIcon").setAttribute("d", video.paused ? PLAY_PATH : PAUSE_PATH);
  for (const b of speedButtons) b.classList.toggle("active", !video.paused && +b.dataset.speed === speed);
}

/* Speeds */
const speedButtons = SPEEDS.map(s => {
  const b = document.createElement("button");
  b.className = "chip";
  b.dataset.speed = s;
  b.textContent = SPEED_LABEL[s];
  b.onclick = () => play(s);
  $("#speeds").appendChild(b);
  return b;
});

/* Slider */
const slider = $("#slider");
slider.addEventListener("pointerdown", () => { dragging = true; pause(); });
slider.addEventListener("input", () => { pause(); goFrame(+slider.value); });
slider.addEventListener("change", () => { dragging = false; });
window.addEventListener("pointerup", () => { dragging = false; });

/* Buttons */
$("#playBtn").onclick = togglePlay;
$("#prevBtn").onclick = () => step(-1);
$("#nextBtn").onclick = () => step(1);
$("#btnNew").onclick = closePlayer;

/*
 * Saving so that the file shows up in the phone's gallery:
 * - iPhone: a web page cannot write to Photos directly; the share sheet's "Save Video" / "Save Image" can.
 * - Android: downloads go to the Download folder, which the Gallery app lists.
 */
const isAndroid = /Android/i.test(navigator.userAgent);

function downloadFile(file) {
  const url = URL.createObjectURL(file);
  const a = document.createElement("a");
  a.href = url;
  a.download = file.name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

async function saveToGallery(file, kind) {
  if (isIOS && navigator.canShare?.({ files: [file] })) {
    try {
      await navigator.share({ files: [file] });
    } catch (e) {
      // Safari needs a fresh tap if preparing the file took too long: offer a button.
      if (e && e.name === "NotAllowedError") offerSave(file, kind);
    }
    return;
  }
  downloadFile(file);
  if (kind === "photo") toast(isAndroid ? T.savedGalleryPhoto : T.savedPhoto);
  else toast(isAndroid ? T.savedGalleryVideo : T.savedVideo);
}

function offerSave(file, kind) {
  $("#saveGo").textContent = T.saveToPhotos;
  $("#saveText").textContent = kind === "photo" ? T.readyPhoto : T.readyVideo;
  $("#savePrompt").hidden = false;
  $("#saveGo").onclick = () => {
    $("#savePrompt").hidden = true;
    navigator.share({ files: [file] }).catch(() => {});
  };
}
$("#saveCancel").onclick = () => { $("#savePrompt").hidden = true; };

$("#btnSave").onclick = () => {
  if (!current.blob) return;
  pause();
  const file = current.blob instanceof File && current.blob.name === current.name
    ? current.blob
    : new File([current.blob], current.name, { type: current.blob.type || "video/mp4" });
  saveToGallery(file, "video");
};

$("#btnShare").onclick = () => {
  if (!current.blob) return;
  const probe = new File([new Blob(["x"])], "video.mp4", { type: "video/mp4" });
  if (navigator.canShare?.({ files: [probe] })) features.share();
  else toast(T.shareFail);
};
if (!navigator.canShare) $("#btnShare").hidden = true;

/* Frame photo: the frame on screen at full video resolution, as JPEG. */
async function saveFramePhoto() {
  if (!current.blob || !video.videoWidth) return;
  pause();
  if (seeker.busy) await waitEvent(video, "seeked", 2000).catch(() => {});
  try {
    const c = document.createElement("canvas");
    c.width = video.videoWidth;
    c.height = video.videoHeight;
    c.getContext("2d").drawImage(video, 0, 0, c.width, c.height);
    const blob = await new Promise((res, rej) => c.toBlob(b => (b ? res(b) : rej()), "image/jpeg", 0.95));
    const name = `${current.name.replace(/\.[^.]+$/, "")}_frame${frameOf(pos) + 1}.jpg`;
    const file = new File([blob], name, { type: "image/jpeg" });
    await saveToGallery(file, "photo");
  } catch {
    toast(T.photoFail);
  }
}
$("#btnPhoto").onclick = saveFramePhoto;

/* Menu and About */
$("#appVersion").textContent = APP_VERSION;
document.querySelectorAll(".menu-btn").forEach(b => { b.onclick = () => { pause(); $("#menu").hidden = false; }; });
$("#menu").addEventListener("click", e => { if (e.target === $("#menu") || e.target.closest(".menu-item")) $("#menu").hidden = true; });
$("#menuAbout").onclick = () => { aboutReturn = screen; show("about"); };
$("#aboutBack").onclick = () => show(aboutReturn);

// The guide is docs/app/guide/<language>.md, shared with the Android app: headings, lists and bold only.
let guideReturn = "home";
$("#guideBack").onclick = () => show(guideReturn);
$("#menuGuide").onclick = async () => {
  if (screen !== "guide") guideReturn = screen;
  show("guide");
  const body = $("#guideBody");
  if (body.childElementCount) return;
  const text = await fetch(`guide/${LANG}.md`).then(r => (r.ok ? r.text() : Promise.reject(r.status)));
  let list = null;
  for (const line of text.split("\n")) {
    if (!line.trim() || line.startsWith("# ")) continue;
    const item = line.startsWith("- "), head = line.startsWith("## ");
    const e = document.createElement(item ? "li" : head ? "h2" : "p");
    (item ? line.slice(2) : head ? line.slice(3) : line).split("**").forEach((part, i) => {
      e.append(i % 2 ? Object.assign(document.createElement("strong"), { textContent: part }) : part);
    });
    if (item) { if (!list) body.append(list = document.createElement("ul")); list.append(e); }
    else { list = null; body.append(e); }
  }
};

/* Keyboard (desktop) */
document.addEventListener("keydown", e => {
  if (screen !== "player") return;
  if (e.key === "ArrowLeft") { step(e.shiftKey ? -10 : -1); e.preventDefault(); }
  else if (e.key === "ArrowRight") { step(e.shiftKey ? 10 : 1); e.preventDefault(); }
  else if (e.key === " ") { togglePlay(); e.preventDefault(); }
});

/* ---------------- Jog wheel ---------------- */

const wheel = $("#wheel");
const wctx = wheel.getContext("2d");
const DEG_PER_FRAME = 8;
let wheelAngle = 0;
let jog = null;

function cssVar(name) { return getComputedStyle(document.documentElement).getPropertyValue(name).trim(); }

function drawWheel() {
  const size = wheel.clientWidth;
  if (!size) return;
  const dpr = window.devicePixelRatio || 1;
  if (wheel.width !== Math.round(size * dpr)) { wheel.width = wheel.height = Math.round(size * dpr); }
  const c = wctx;
  c.setTransform(dpr, 0, 0, dpr, 0, 0);
  c.clearRect(0, 0, size, size);
  const m = size / 2, r = m - 2;
  c.fillStyle = cssVar("--wheel");
  c.strokeStyle = cssVar("--wheel-edge");
  c.lineWidth = 2;
  c.beginPath(); c.arc(m, m, r, 0, Math.PI * 2); c.fill(); c.stroke();
  c.strokeStyle = cssVar("--tick");
  c.lineWidth = 2;
  c.lineCap = "round";
  for (let i = 0; i < 48; i++) {
    const a = wheelAngle + (i * Math.PI * 2) / 48;
    const cos = Math.cos(a), sin = Math.sin(a);
    c.beginPath();
    c.moveTo(m + cos * r * 0.80, m + sin * r * 0.80);
    c.lineTo(m + cos * r * 0.93, m + sin * r * 0.93);
    c.stroke();
  }
  const da = wheelAngle - Math.PI / 2;
  c.fillStyle = cssVar("--dimple");
  c.beginPath(); c.arc(m + Math.cos(da) * r * 0.64, m + Math.sin(da) * r * 0.64, r * 0.065, 0, Math.PI * 2); c.fill();
}

function angleAt(e) {
  const b = wheel.getBoundingClientRect();
  return Math.atan2(e.clientY - (b.top + b.height / 2), e.clientX - (b.left + b.width / 2)) * 180 / Math.PI;
}

wheel.addEventListener("pointerdown", e => {
  wheel.setPointerCapture(e.pointerId);
  pause();
  jog = { last: angleAt(e), t: e.timeStamp, acc: 0 };
  e.preventDefault();
});
wheel.addEventListener("pointermove", e => {
  if (!jog) return;
  const a = angleAt(e);
  let d = a - jog.last;
  if (d > 180) d -= 360;
  if (d < -180) d += 360;
  jog.last = a;
  const dt = Math.max(1, e.timeStamp - jog.t);
  jog.t = e.timeStamp;
  const degPerMs = Math.abs(d) / dt;
  const mult = degPerMs > 0.25 ? Math.min(30, 1 + (degPerMs - 0.25) * 40) : 1; // spin fast to travel fast
  wheelAngle += (d * Math.PI) / 180;
  jog.acc += (d / DEG_PER_FRAME) * mult;
  const n = Math.trunc(jog.acc);
  if (n) {
    jog.acc -= n;
    goFrame(frameOf(pos) + n);
    if (Math.abs(n) === 1 && navigator.vibrate) navigator.vibrate(4);
  }
  drawWheel();
});
const endJog = () => { jog = null; };
wheel.addEventListener("pointerup", endJog);
wheel.addEventListener("pointercancel", endJog);

/* ---------------- Pinch zoom / pan / tap ---------------- */

const stage = $("#stage");
const zoom = { s: 1, x: 0, y: 0 };
const pointers = new Map();
let pinch = null, tap = null, lastTap = 0, tapTimer = 0;

function applyZoom() {
  const W = stage.clientWidth, H = stage.clientHeight;
  zoom.s = clamp(zoom.s, 1, 8);
  zoom.x = clamp(zoom.x, W - W * zoom.s, 0);
  zoom.y = clamp(zoom.y, H - H * zoom.s, 0);
  video.style.transform = `translate(${zoom.x}px, ${zoom.y}px) scale(${zoom.s})`;
}
function resetZoom() { zoom.s = 1; zoom.x = 0; zoom.y = 0; applyZoom(); }

function localPoint(e) {
  const b = stage.getBoundingClientRect();
  return { x: e.clientX - b.left, y: e.clientY - b.top };
}
function pinchInfo() {
  const [a, b] = [...pointers.values()];
  return { d: Math.hypot(a.x - b.x, a.y - b.y) || 1, m: { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 } };
}

stage.addEventListener("pointerdown", e => {
  stage.setPointerCapture(e.pointerId);
  const p = localPoint(e);
  pointers.set(e.pointerId, p);
  if (pointers.size === 1) tap = { x: p.x, y: p.y, t: e.timeStamp, moved: false };
  else { tap = null; pinch = pinchInfo(); }
});
stage.addEventListener("pointermove", e => {
  if (!pointers.has(e.pointerId)) return;
  const prev = pointers.get(e.pointerId);
  const p = localPoint(e);
  pointers.set(e.pointerId, p);
  if (pointers.size >= 2 && pinch) {
    const now = pinchInfo();
    const ns = clamp(zoom.s * now.d / pinch.d, 1, 8);
    const k = ns / zoom.s;
    zoom.x = now.m.x - (pinch.m.x - zoom.x) * k;
    zoom.y = now.m.y - (pinch.m.y - zoom.y) * k;
    zoom.s = ns;
    pinch = now;
    applyZoom();
  } else if (pointers.size === 1) {
    if (tap && Math.hypot(p.x - tap.x, p.y - tap.y) > 10) tap.moved = true;
    if (zoom.s > 1 && (!tap || tap.moved)) {
      zoom.x += p.x - prev.x;
      zoom.y += p.y - prev.y;
      applyZoom();
    }
  }
});
function stageUp(e) {
  pointers.delete(e.pointerId);
  if (pointers.size < 2) pinch = null;
  if (pointers.size === 0 && tap && !tap.moved && e.type === "pointerup" && e.timeStamp - tap.t < 300) {
    if (e.timeStamp - lastTap < 300) {   // double tap: reset zoom
      clearTimeout(tapTimer);
      lastTap = 0;
      resetZoom();
    } else {                              // single tap: play/pause
      lastTap = e.timeStamp;
      tapTimer = setTimeout(togglePlay, 280);
    }
  }
  if (pointers.size === 0) tap = null;
}
stage.addEventListener("pointerup", stageUp);
stage.addEventListener("pointercancel", stageUp);

/* ---------------- Lifecycle ---------------- */

window.addEventListener("resize", () => { if (screen === "player") { drawWheel(); applyZoom(); } });
matchMedia("(prefers-color-scheme: dark)").addEventListener?.("change", drawWheel);

document.addEventListener("visibilitychange", () => {
  if (document.visibilityState !== "hidden") return;
  if (screen === "camera") {
    if (recorder && recorder.state === "recording") stopRecording(); // keep what was recorded
    else { closeCamera(); show("home"); }
  } else if (screen === "player") {
    pause();
    features.cancelShare();
  }
});

/* ---------------- Splash + update check ---------------- */

const withTimeout = (p, ms) => Promise.race([p, sleep(ms).then(() => null)]);

// Returns true if a newer version was installed and the page is reloading into it.
async function checkForUpdate() {
  if (!("serviceWorker" in navigator) || location.protocol !== "https:") return false;
  const reg = await withTimeout(navigator.serviceWorker.register("sw.js").catch(() => null), 3000);
  if (!reg) return false;
  await withTimeout(reg.update().catch(() => {}), 3000);
  const fresh = reg.installing || reg.waiting;
  // No new worker, or first visit (nothing older to replace): carry on.
  if (!fresh || !navigator.serviceWorker.controller) return false;
  $("#splashStatus").textContent = T.updating;
  const ok = await withTimeout(new Promise(resolve => {
    const check = () => {
      if (fresh.state === "activated") resolve(true);
      else if (fresh.state === "redundant") resolve(false);
    };
    fresh.addEventListener("statechange", check);
    check();
  }), 10000);
  if (ok && !sessionStorage.getItem("bvaUpdating")) {
    sessionStorage.setItem("bvaUpdating", "1");
    location.reload();
    return true;
  }
  return false;
}

async function runSplash() {
  $("#splashVersion").textContent = `${T.version} ${APP_VERSION}`;
  $("#splashStatus").textContent = T.checkingUpdates;
  const start = performance.now();
  const justUpdated = sessionStorage.getItem("bvaUpdating") === "1";
  sessionStorage.removeItem("bvaUpdating");
  const reloading = justUpdated ? false : await checkForUpdate().catch(() => false);
  if (reloading) return;
  const left = 1400 - (performance.now() - start);
  if (left > 0) await sleep(left);
  show("home");
  showNews(justUpdated);
}

function isNewer(a, b) {
  const x = a.split(".").map(Number), y = b.split(".").map(Number);
  for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0);
  return false;
}

function showNews(justUpdated) {
  let seen = null;
  try { seen = localStorage.getItem("bvaSeen"); } catch { /* private mode */ }
  const news = seen ? NEWS.filter(n => isNewer(n.version, seen))
    : (justUpdated || RETURNING) ? NEWS.filter(n => n.version === APP_VERSION) : [];
  const done = () => { try { localStorage.setItem("bvaSeen", APP_VERSION); } catch {} };
  if (!news.length) { done(); return; }
  $("#newsList").replaceChildren(...news.flatMap(n => {
    const title = document.createElement("strong");
    title.textContent = `${T.version} ${n.version}`;
    const list = document.createElement("ul");
    list.append(...n[LANG].map(text => Object.assign(document.createElement("li"), { textContent: text })));
    return [title, list];
  }));
  $("#news").hidden = false;
  $("#newsOk").onclick = () => { done(); $("#news").hidden = true; };
}
runSplash();
