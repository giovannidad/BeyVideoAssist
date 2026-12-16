# Privacy

[English](#english) · [Italiano](#italiano)

## English

BeyVideoAssist does **not collect, send or share any data**. It has no accounts, no analytics,
and no ads. It uses the internet **only for one thing**: at startup it asks GitHub whether a newer version
has been released (see *Update check* below). Your videos and photos never leave the phone unless you share them.

**Videos**
- A recording is stored only in the app's private storage, which other apps cannot read and which
  does not appear in your gallery.
- It is deleted when you record a new video, go back to the camera, or close the app.
- It leaves the app only when *you* tap **Save** (copied to `Movies/BeyVideoAssist` on your phone)
  or **Share** (sent to the app you choose). A **frame photo** is saved only when you tap 📷
  (to `Pictures/BeyVideoAssist`).
- A video you pick with **Open a video** is copied into the same private storage and deleted in the same way.
  The original is not touched.
- The GitHub link in the menu opens your browser.

**Update check**
- At every launch the splash screen sends one anonymous request to the public GitHub API
  (`api.github.com/repos/giovannidad/BeyVideoAssist/releases/latest`) to read the latest version number.
- No identifier, video, photo or usage data is sent. GitHub, like any server, sees your IP address
  ([GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
- If a newer version exists the app asks you. Only if you tap *Download and install* it downloads the APK from GitHub
  into its private storage and opens Android's installer, where you confirm. The file is deleted at the next launch.
- Offline? The check gives up after a few seconds and the app works normally.

**Permissions**

| Permission | Why |
|---|---|
| Camera | To record the video. |
| Microphone | To record the audio track. |
| Internet | Only for the update check at startup and, if you accept, downloading the update. |
| Install apps | To open Android's installer for a downloaded update. Android asks you to allow it the first time. |
| Storage (Android 8–9 only) | To save a video to the gallery when you tap Save. Newer Android versions do not need it. |
| Network state, wake lock | Added automatically by the video player library (AndroidX Media3). Network state is only *read*. |

**Web app** (`giovannidad.github.io/BeyVideoAssist/app/`)
- The page is downloaded from GitHub Pages, which, like any website host, sees your IP address
  ([GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
  After that it works offline; at startup it checks GitHub Pages for a newer version of its own files.
- The page has no analytics and sends nothing: videos are opened or recorded in the browser's memory and
  are gone when you close the page, unless you tap **Save** or **Share**.
- The browser asks for camera and microphone only if you tap **Record**.

Questions: open an [issue](https://github.com/giovannidad/BeyVideoAssist/issues).

## Italiano

BeyVideoAssist **non raccoglie, non invia e non condivide alcun dato**. Non ha account, statistiche
d'uso né pubblicità. Usa Internet **per una sola cosa**: all'avvio chiede a GitHub se è uscita una versione
più recente (vedi *Controllo aggiornamenti* sotto). Video e foto non escono mai dal telefono, a meno che tu non li condivida.

**Video**
- La registrazione viene conservata solo nella memoria privata dell'app, che le altre app non
  possono leggere e che non compare in Galleria.
- Viene cancellata quando registri un nuovo video, torni alla fotocamera o chiudi l'app.
- Esce dall'app solo quando *tu* tocchi **Salva** (copiata in `Movies/BeyVideoAssist` sul telefono)
  o **Condividi** (inviata all'app che scegli). Una **foto del fotogramma** viene salvata solo quando
  tocchi 📷 (in `Pictures/BeyVideoAssist`).
- Un video che scegli con **Apri un video** viene copiato nella stessa memoria privata e cancellato allo stesso modo.
  L'originale non viene toccato.
- Il link a GitHub nel menu apre il browser.

**Controllo aggiornamenti**
- A ogni avvio la schermata iniziale invia una richiesta anonima all'API pubblica di GitHub
  (`api.github.com/repos/giovannidad/BeyVideoAssist/releases/latest`) per leggere il numero dell'ultima versione.
- Non viene inviato nessun identificativo, video, foto o dato d'uso. GitHub, come qualsiasi server, vede il tuo indirizzo IP
  ([informativa privacy di GitHub](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
- Se c'è una versione più recente l'app te lo chiede. Solo se tocchi *Scarica e installa* scarica l'APK da GitHub
  nella sua memoria privata e apre il programma di installazione di Android, dove confermi. Il file viene cancellato all'avvio successivo.
- Senza connessione il controllo si arrende dopo pochi secondi e l'app funziona normalmente.

**Permessi**

| Permesso | Perché |
|---|---|
| Fotocamera | Per registrare il video. |
| Microfono | Per registrare l'audio. |
| Internet | Solo per il controllo aggiornamenti all'avvio e, se accetti, per scaricare l'aggiornamento. |
| Installazione app | Per aprire il programma di installazione di Android con l'aggiornamento scaricato. Android ti chiede di consentirlo la prima volta. |
| Memoria (solo Android 8–9) | Per salvare il video in Galleria quando tocchi Salva. Le versioni più recenti di Android non lo richiedono. |
| Stato della rete, blocco riattivazione | Aggiunti automaticamente dalla libreria del lettore video (AndroidX Media3). Lo stato della rete viene solo *letto*. |

**App web** (`giovannidad.github.io/BeyVideoAssist/app/`)
- La pagina viene scaricata da GitHub Pages che, come qualsiasi sito, vede il tuo indirizzo IP
  ([informativa privacy di GitHub](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
  Dopo funziona anche offline; all'avvio controlla su GitHub Pages se esiste una versione più recente dei suoi file.
- La pagina non ha statistiche e non invia nulla: i video vengono aperti o registrati nella memoria del browser
  e spariscono quando chiudi la pagina, se non tocchi **Salva** o **Condividi**.
- Il browser chiede fotocamera e microfono solo se tocchi **Registra**.

Domande: apri una [segnalazione](https://github.com/giovannidad/BeyVideoAssist/issues).
