# Changelog

All notable changes to this project are documented here. Format: [Keep a Changelog](https://keepachangelog.com/),
versioning: [Semantic Versioning](https://semver.org/).

*Tutte le modifiche rilevanti del progetto sono riportate qui, in inglese e in italiano.*

## [0.4.0] — 2026-12-08

### Changed · Modificato
- Updates are downloaded inside the app (with progress) and handed to Android's installer: the user just confirms.
  If needed, the app explains how to allow installing apps. Fallback: download from the browser.
  · *Gli aggiornamenti vengono scaricati dentro l'app (con avanzamento) e passati al programma di installazione di Android:
  basta confermare. Se serve, l'app spiega come consentire l'installazione di app. In alternativa: download dal browser.*

## [0.3.0] — 2026-12-08

### Added · Aggiunto
- Splash screen with app name, logo and version; at startup it checks GitHub for a newer release and offers to download it.
  The web app checks for a newer version of itself and installs it automatically.
  · *Schermata iniziale con nome, logo e versione; all'avvio controlla su GitHub se c'è una versione più recente e propone di scaricarla.
  L'app web controlla se esiste una sua versione più recente e la installa da sola.*

### Changed · Modificato
- The Android app now has the internet permission, used only for the update check (see PRIVACY.md).
  · *L'app Android ora ha il permesso Internet, usato solo per il controllo aggiornamenti (vedi PRIVACY.md).*

## [0.2.0] — 2026-12-07

### Added · Aggiunto
- Frame photo button: saves the frame on screen as a full-resolution JPEG (Android: `Pictures/BeyVideoAssist`).
  · *Tasto foto del fotogramma: salva il fotogramma a schermo come JPEG a piena risoluzione (Android: `Pictures/BeyVideoAssist`).*
- Menu (⋮) with an About page (version, license) and a link to the GitHub repository.
  · *Menu (⋮) con la pagina Informazioni (versione, licenza) e il link al repository GitHub.*
- Web app: saved videos and photos go to the Photos app on iPhone (via *Save Video* / *Save Image*) and to the Gallery on Android.
  · *App web: video e foto salvati finiscono nell'app Foto su iPhone (con* Salva video / Salva immagine*) e nella Galleria su Android.*
- Web app (PWA) for iPhone and any browser: open a video (e.g. an iPhone Slo-mo) or record one, then replay it
  with the same speeds, jog wheel and zoom. Works offline once opened.
  · *App web (PWA) per iPhone e qualsiasi browser: apri un video (es. uno Slow-mo dell'iPhone) o registrane uno,
  poi rivedilo con le stesse velocità, rotella e zoom. Funziona offline dopo la prima apertura.*

## [0.1.0] — 2026-12-07

First public release · *Prima versione pubblica*

### Added · Aggiunto
- High-speed recording with the rear camera at the best supported frame rate (240/120/60/30 fps), with audio, max 60 s.
  · *Registrazione ad alta velocità con la fotocamera posteriore alla massima frequenza supportata (240/120/60/30 fps), con audio, massimo 60 s.*
- Playback at 0.1×, ¼×, ½×, 1×, 2×, 4×, 8× with audio pitch following the speed.
  · *Riproduzione a 0.1×, ¼×, ½×, 1×, 2×, 4×, 8× con l'audio che segue la velocità.*
- Jog wheel with frame-by-frame steps, acceleration and haptic feedback; previous/next frame buttons; timeline.
  · *Rotella con avanzamento fotogramma per fotogramma, accelerazione e vibrazione; tasti fotogramma precedente/successivo; barra del tempo.*
- Pinch to zoom and pan during playback.
  · *Zoom e spostamento con due dita durante la riproduzione.*
- Temporary private storage: the video is deleted automatically unless saved.
  · *Memoria privata temporanea: il video viene cancellato automaticamente se non lo salvi.*
- Save to gallery (`Movies/BeyVideoAssist`) and share.
  · *Salvataggio in Galleria (`Movies/BeyVideoAssist`) e condivisione.*
- Portrait-only UI, light/dark theme, English and Italian.
  · *Interfaccia solo verticale, tema chiaro/scuro, inglese e italiano.*

[0.4.0]: https://github.com/giovannidad/BeyVideoAssist/releases/tag/v0.4.0
[0.3.0]: https://github.com/giovannidad/BeyVideoAssist/releases/tag/v0.3.0
[0.2.0]: https://github.com/giovannidad/BeyVideoAssist/releases/tag/v0.2.0
[0.1.0]: https://github.com/giovannidad/BeyVideoAssist/releases/tag/v0.1.0
