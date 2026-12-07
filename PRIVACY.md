# Privacy

[English](#english) · [Italiano](#italiano)

## English

BeyVideoAssist does **not collect, send or share any data**. It has no accounts, no analytics,
no ads, and **no internet permission**: it cannot connect to the network at all.

**Videos**
- A recording is stored only in the app's private storage, which other apps cannot read and which
  does not appear in your gallery.
- It is deleted when you record a new video, go back to the camera, or close the app.
- It leaves the app only when *you* tap **Save** (copied to `Movies/BeyVideoAssist` on your phone)
  or **Share** (sent to the app you choose). A **frame photo** is saved only when you tap 📷
  (to `Pictures/BeyVideoAssist`).
- The GitHub link in the menu opens your browser; the app itself still has no internet access.

**Permissions**

| Permission | Why |
|---|---|
| Camera | To record the video. |
| Microphone | To record the audio track. |
| Storage (Android 8–9 only) | To save a video to the gallery when you tap Save. Newer Android versions do not need it. |
| Network state, wake lock | Added automatically by the video player library (AndroidX Media3). Network state is only *read* — without the internet permission no data can be transmitted. |

**Web app** (`giovannidad.github.io/BeyVideoAssist/app/`)
- The page is downloaded from GitHub Pages, which, like any website host, sees your IP address
  ([GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
  After that it works offline.
- The page has no analytics and sends nothing: videos are opened or recorded in the browser's memory and
  are gone when you close the page, unless you tap **Save** or **Share**.
- The browser asks for camera and microphone only if you tap **Record**.

Questions: open an [issue](https://github.com/giovannidad/BeyVideoAssist/issues).

## Italiano

BeyVideoAssist **non raccoglie, non invia e non condivide alcun dato**. Non ha account, statistiche
d'uso né pubblicità, e **non ha il permesso di accesso a Internet**: non può collegarsi alla rete.

**Video**
- La registrazione viene conservata solo nella memoria privata dell'app, che le altre app non
  possono leggere e che non compare in Galleria.
- Viene cancellata quando registri un nuovo video, torni alla fotocamera o chiudi l'app.
- Esce dall'app solo quando *tu* tocchi **Salva** (copiata in `Movies/BeyVideoAssist` sul telefono)
  o **Condividi** (inviata all'app che scegli). Una **foto del fotogramma** viene salvata solo quando
  tocchi 📷 (in `Pictures/BeyVideoAssist`).
- Il link a GitHub nel menu apre il browser; l'app continua a non avere accesso a Internet.

**Permessi**

| Permesso | Perché |
|---|---|
| Fotocamera | Per registrare il video. |
| Microfono | Per registrare l'audio. |
| Memoria (solo Android 8–9) | Per salvare il video in Galleria quando tocchi Salva. Le versioni più recenti di Android non lo richiedono. |
| Stato della rete, blocco riattivazione | Aggiunti automaticamente dalla libreria del lettore video (AndroidX Media3). Lo stato della rete viene solo *letto*: senza il permesso Internet nessun dato può essere trasmesso. |

**App web** (`giovannidad.github.io/BeyVideoAssist/app/`)
- La pagina viene scaricata da GitHub Pages che, come qualsiasi sito, vede il tuo indirizzo IP
  ([informativa privacy di GitHub](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)).
  Dopo funziona anche offline.
- La pagina non ha statistiche e non invia nulla: i video vengono aperti o registrati nella memoria del browser
  e spariscono quando chiudi la pagina, se non tocchi **Salva** o **Condividi**.
- Il browser chiede fotocamera e microfono solo se tocchi **Registra**.

Domande: apri una [segnalazione](https://github.com/giovannidad/BeyVideoAssist/issues).
