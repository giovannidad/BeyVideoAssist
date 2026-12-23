# Changelog

All notable changes to this project are documented here. Format: [Keep a Changelog](https://keepachangelog.com/),
versioning: [Semantic Versioning](https://semver.org/).

*Tutte le modifiche rilevanti del progetto sono riportate qui, in inglese e in italiano.*

## [1.4.2] — 2026-12-23
- **Early start: only the half that moved first lights up**, left or right, also when the rail was not found (the half is then where most of the movement was).
  · *Partenza anticipata: si illumina solo la metà che si è mossa per prima, sinistra o destra, anche se la rail non è stata trovata (la metà è allora quella dove c'è stato più movimento).*
- **Camera movement is ignored**: when the whole scene moves together the change is not taken for a launch.
  · *I movimenti della videocamera sono ignorati: quando l'intera scena si sposta insieme il cambiamento non è scambiato per un lancio.*
- No "3" is shown before the real countdown starts. · *Non compare più un «3» prima dell'inizio del vero conto alla rovescia.*

## [1.4.1] — 2026-12-23
- **Timing.** The countdown starts 1.5 seconds after the record button is pressed; movement is watched from 0.8 seconds after the press (trails too). A movement before the "L" of "Launch" is an early start.
  · *Tempi. Il conto alla rovescia parte 1,5 secondi dopo il tocco su registra; i movimenti sono controllati da 0,8 secondi dopo il tocco (anche per le tracce). Un movimento prima della «L» di «Lancio» è una partenza anticipata.*
- **Trails** are optional (menu), never more than two, and shown at the end of the video in a box at the bottom right of the player, where you choose to save them or not. They are no longer asked about at the next recording.
  · *Le tracce sono facoltative (menu), mai più di due, e compaiono a fine video in un riquadro in basso a destra nel player, dove scegli se salvarle. Non vengono più chieste alla registrazione successiva.*
- **Sharing on social networks** always uses the ambient audio, whatever audio is chosen for playback.
  · *La condivisione sui social usa sempre l'audio dell'ambiente, qualunque audio sia scelto per la riproduzione.*

## [1.4.0] — 2026-12-22
- **Trails of the tops.** While recording, the app follows what moves in the arena. At the end it draws a still image of the arena with the path of each top (up to four), every path in a different colour, with a ring where it starts and a dot where it ends.
  · *Tracce delle trottole. Durante la registrazione l'app segue ciò che si muove nell'arena. Alla fine disegna un'immagine statica dell'arena con il percorso di ogni trottola (fino a quattro), ognuno di un colore diverso, con un anello dove parte e un punto dove finisce.*
- When you start a new recording the app asks whether to save that image to the gallery. It works in every mode, assisted or not.
  · *Quando avvii una nuova registrazione l'app chiede se salvare l'immagine in galleria. Funziona in ogni modalità, assistita o no.*
- Tried on synthetic scenes only, not yet on real matches: hands, reflections and tops that stop may give extra or broken paths.
  · *Provato solo su scene sintetiche, non ancora su incontri veri: mani, riflessi e trottole che si fermano possono dare percorsi in più o interrotti.*

## [1.3.1] — 2026-12-21
- **The rail is found by its green colour.** Tested on four videos of real matches, a green rail is found in most frames; without a green rail the shape search of 1.3.0 is used. A rail that is mostly out of the frame is not found, and the app says so.
  · *La rail si trova dal suo colore verde. Provato su quattro video di incontri reali, una rail verde è trovata nella maggior parte dei fotogrammi; senza rail verde si usa la ricerca per forma della 1.3.0. Una rail in gran parte fuori inquadratura non viene trovata, e l'app lo dice.*
- Web app: the search runs in a worker and no longer freezes the page. · *Web app: la ricerca gira in un worker e non blocca più la pagina.*

## [1.3.0] — 2026-12-21
- **Detect the rail.** The app finds the arena's rail in the frame, even when it is turned, and watches only the inside of it: hands and the launcher outside the arena no longer count. If the rail is not found, the rectangle stays.
  · *Rileva la rail. L'app trova la rail dell'arena nell'inquadratura, anche ruotata, e osserva solo l'interno: mani e lanciatore fuori dall'arena non contano più. Se la rail non viene trovata resta il rettangolo.*
- **One half of the screen for each blader.** An early or late launch lights up in red the half concerned, with "Left" or "Right"; each half is judged on its own, and the bookmarks carry an L or R (S or D in Italian). The halves are those of the screen, whatever the arena's position.
  · *Una metà dello schermo per ogni blader. Un lancio anticipato o in ritardo illumina di rosso la metà interessata, con «Sinistra» o «Destra»; ogni metà è giudicata per conto suo e i segnalibri portano una S o una D. Le metà sono quelle dello schermo, qualunque sia la posizione dell'arena.*
- **Best position.** After the detection the app says whether the phone is well placed (whole arena in view, big enough, in the middle, upright, seen from a little above) or what to correct. The phone is always held upright.
  · *Posizione ottima. Dopo il rilevamento l'app dice se il telefono è ben posizionato (arena intera, abbastanza grande, al centro, dritto, vista un po' dall'alto) o cosa correggere. Il telefono si tiene sempre in verticale.*
- The user guide explains it all (Android and web app).
  · *La guida spiega tutto (Android e web app).*
- Detection is tested on synthetic pictures only, not yet on real arenas; on busy backgrounds it may find nothing, and then the rectangle stays.
  · *Il rilevamento è provato solo su immagini sintetiche, non ancora su arene reali; con sfondi molto affollati può non trovare nulla, e allora resta il rettangolo.*

## [1.2.0] — 2026-12-16
- User guide in Italian and English, in the ⋮ menu of the Android app and of the web app, available offline.
  · *Guida all'uso in italiano e inglese, nel menu ⋮ dell'app Android e della web app, disponibile anche offline.*

## [1.1.0] — 2026-12-16
- Assisted videos show "LAUNCH" above the video bar, with two marks on the bar where the word starts and ends.
  · *Nei video assistiti c'è la scritta «LANCIO» sopra la barra del video, con due tacche sulla barra dove la parola inizia e finisce.*
- Android: "Open a video" in the ⋮ menu. · *Android: «Apri un video» nel menu ⋮.*

## [1.0.0] — 2026-12-16

### Added · Aggiunto
- Movement bookmarks on the timeline of assisted recordings, colored by the outcome of the launch. Tap one to jump to it.
  · *Segnalibri del movimento sulla barra dei video in modalità assistita, colorati in base all'esito del lancio. Si toccano per andare a quel punto.*
- Choice of the audio for playback and sharing of assisted videos: countdown only (default), ambient only, or both.
  Save keeps the original file.
  · *Scelta dell'audio per riproduzione e condivisione dei video assistiti: solo conto alla rovescia (predefinito), solo ambiente
  o entrambi. Salva mantiene il file originale.*

### Web app
- The web app catches up with Android 1.0.0: assisted mode, watched area, motion tolerance, bookmarks, audio choice,
  frame rate and length, sharing at 1080×1920. In the browser the countdown is spoken while recording; its soundtrack
  in playback and sharing is made of beeps.
  · *La web app raggiunge la 1.0.0 di Android: modalità assistita, area, tolleranza, segnalibri, scelta dell'audio, fps e
  durata, condivisione in 1080×1920. Nel browser il conto è a voce durante la registrazione; in riproduzione e
  condivisione la sua traccia è a bip.*

## [0.10.0] — 2026-12-16

### Added · Aggiunto
- Motion tolerance for assisted mode: three levels, plus a custom sensitivity from 1 to 100. The default (medium) is less
  sensitive than 0.9.0; "low" matches 0.9.0.
  · *Tolleranza al movimento per la modalità assistita: tre livelli, più una sensibilità personalizzata da 1 a 100. Il valore
  predefinito (media) è meno sensibile della 0.9.0; «bassa» corrisponde alla 0.9.0.*
- All camera settings are also available in the ⋮ menu.
  · *Tutte le impostazioni della fotocamera sono disponibili anche nel menu ⋮.*

## [0.9.0] — 2026-12-16

### Changed · Modificato
- Assisted mode watches a rectangle (98% of the screen width) instead of an oval. Three heights to choose from, plus a
  custom one set by dragging the top and bottom edges; the choice is remembered.
  · *La modalità assistita controlla un rettangolo (98% della larghezza dello schermo) invece di un ovale. Tre altezze tra
  cui scegliere, più una personalizzata che si imposta trascinando il bordo in alto e quello in basso; la scelta viene ricordata.*

## [0.8.0] — 2026-12-16

### Added · Aggiunto
- Assisted mode: spoken and on-screen countdown ("3, 2, 1, Ready, Launch!") and a thick red frame when motion in the
  stadium starts before or after the word "Launch". Detection is motion-based and meant as an aid for the referee.
  · *Modalità assistita: conto alla rovescia a voce e a video («3, 2, 1, Pronti, Lancio!») e contorno rosso spesso quando il
  movimento nell'arena inizia prima o dopo la parola «Lancio». Il rilevamento è basato sul movimento ed è un aiuto per l'arbitro.*

## [0.7.0] — 2026-12-15

### Added · Aggiunto
- Choose the recording frame rate among those the phone supports, and the maximum length (10 s to 3 min).
  · *Scelta dei fotogrammi al secondo tra quelli supportati dal telefono, e della durata massima (da 10 s a 3 min).*
- Share converts the video to 1080×1920, 30 fps, H.264 for Instagram and other social networks. Save keeps the original.
  · *Condividi converte il video in 1080×1920, 30 fps, H.264 per Instagram e gli altri social. Salva mantiene l'originale.*

## [0.6.0] — 2026-12-14

### Added · Aggiunto
- After an update, the app and the web app show once what has changed since the version you had.
  · *Dopo un aggiornamento, app e web app mostrano una volta cosa è cambiato rispetto alla versione che avevi.*

## [0.5.0] — 2026-12-14

### Added · Aggiunto
- Storage and RAM check: if something is missing, the app says roughly how much to free and recording stays blocked.
  · *Controllo di spazio e RAM: se manca qualcosa, l'app dice all'incirca quanto liberare e la registrazione resta bloccata.*

### Fixed · Corretto
- Going back quickly from the video could leave the camera busy or crash the app.
  · *Tornare indietro velocemente dal video poteva lasciare la fotocamera occupata o far chiudere l'app.*
- The record button is enabled only once frames really arrive from the camera; Back while recording stops it
  instead of leaving the app.
  · *Il tasto di registrazione si attiva solo quando arrivano davvero i fotogrammi; «indietro» durante la registrazione
  la ferma invece di uscire dall'app.*
- A microphone failure no longer fills the memory or loses the video.
  · *Un problema al microfono non riempie più la memoria e non fa perdere il video.*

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
