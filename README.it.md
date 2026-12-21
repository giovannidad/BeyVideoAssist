<p align="center">
  <img src="docs/images/icon.png" width="128" alt="Icona di BeyVideoAssist">
</p>

<h1 align="center">BeyVideoAssist</h1>

<p align="center">
  Registra una battaglia e rivedila al rallentatore, fotogramma per fotogramma, con una rotella.<br>
  <a href="README.md">🇬🇧 Read in English</a> · <a href="docs/app/guide/it.md">📖 Guida all'uso</a>
</p>

<p align="center">
  <a href="https://github.com/giovannidad/BeyVideoAssist/releases/latest"><img src="https://img.shields.io/github/v/release/giovannidad/BeyVideoAssist?label=download" alt="Ultima versione"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licenza-GPL--3.0-blue" alt="GPL-3.0"></a>
</p>

---

BeyVideoAssist è un'app Android gratuita e open source, pensata per analizzare le battaglie tra
trottole (lanci, scontri, l'istante esatto in cui una trottola viene buttata fuori), ma funziona
con qualsiasi cosa veloce.

È costruita intorno a tre idee: **facilissima da usare**, **nessun lag** e **nulla viene salvato
se non lo vuoi tu**.

## Funzionalità

- 🎥 **Registrazione ad alta velocità** con la fotocamera posteriore, alla frequenza che scegli tra quelle
  supportate dal telefono (240, 120, 60 o 30 fps) e con la durata massima che preferisci. Con audio.
- 🐢 **Rallentatore** a 0.1× · ¼× · ½× · 1× e **avanti veloce** a 2× · 4× · 8×.
  L'audio rallenta insieme al video.
- 🎛️ **Rotella**: girala piano per avanzare di un fotogramma alla volta (con una leggera vibrazione),
  girala veloce per spostarti rapidamente. In più ci sono i tasti fotogramma precedente/successivo
  e la barra del tempo.
- 🔍 **Zoom con due dita** sul video durante la visione; doppio tocco per tornare normale.
- 📸 **Foto del fotogramma**: salva il fotogramma a schermo come immagine a piena risoluzione.
- 🔒 **Privata di serie**: il video non finisce mai nella Galleria. Resta nella memoria privata
  dell'app e viene cancellato quando ne registri uno nuovo o chiudi l'app.
- 💾 **Salva** in `Movies/BeyVideoAssist` oppure **Condividi** con qualsiasi app (convertito in 1080×1920 per Instagram e gli altri social): due tasti separati.
- 📱 Solo verticale, segue il tema chiaro/scuro del telefono, in italiano e inglese.
- 🚀 **Schermata iniziale** che all'avvio controlla se c'è una nuova versione e, se vuoi, la scarica e la installa.
- 🧹 **Controllo delle risorse**: se spazio o RAM non bastano, l'app dice all'incirca quanto liberare prima di registrare.
- 🆕 **Novità**: dopo un aggiornamento, un breve elenco di cosa è cambiato.
- 🏁 **Modalità assistita**: conto alla rovescia a voce «3, 2, 1, Pronti, Lancio!» e contorno rosso se una trottola parte troppo presto o troppo tardi. L'area controllata è un rettangolo con tre altezze pronte o una personalizzata, e la tolleranza al movimento è regolabile. I movimenti sono segnati sulla barra del video, e scegli se sentire e condividere il conto alla rovescia, l'audio ambientale o entrambi. Sulla barra del video è segnato il momento del «Lancio!», dalla L alla O. L'app può anche **rilevare la rail dell'arena** (anche con il telefono ruotato), osservare solo l'interno e giudicare ogni blader sulla sua metà dello schermo, dicendoti se il telefono è nella posizione ottima.
- 🚫 Niente pubblicità, niente tracciamento. Internet serve solo per il controllo aggiornamenti ([dettagli](PRIVACY.md)).

## Scaricare e installare

1. Vai all'[ultima versione](https://github.com/giovannidad/BeyVideoAssist/releases/latest)
   e scarica `BeyVideoAssist-x.y.z.apk` sul telefono.
2. Apri il file. Android chiederà di consentire l'installazione da quell'app (browser o gestore
   file): consenti.
3. Se **Google Play Protect** avvisa che l'app non è riconosciuta, tocca
   **Altri dettagli → Installa comunque**. Succede con ogni app che non arriva dal Play Store.
4. Apri BeyVideoAssist e consenti **fotocamera** e **microfono**.

Aggiornamenti: dalla 0.4.0 l'app ti avvisa all'avvio quando esce una nuova versione, la scarica e apre l'installazione: basta confermare. (La prima volta Android chiede di consentire a BeyVideoAssist di installare app.) Puoi anche scaricare a mano il nuovo APK e installarlo sopra quello vecchio, senza disinstallare.

## App web per iPhone e altri dispositivi

Non hai un telefono Android? Apri **[l'app web](https://giovannidad.github.io/BeyVideoAssist/app/)** in Safari, Chrome o qualsiasi browser recente.
Ha lo stesso lettore (velocità, rotella, fotogramma per fotogramma, zoom), funziona offline e puoi aggiungerla
alla schermata Home (iPhone: Condividi → *Aggiungi alla schermata Home*).

- **Il modo migliore su iPhone:** registra con l'app Fotocamera in **Slow-mo** (240 fps), poi tocca *Apri un video*.
  L'app web misura la frequenza reale e ti fa scorrere ogni fotogramma.
- Può anche registrare direttamente, ma i browser danno alla fotocamera solo 30–60 fps: va bene per un'occhiata
  veloce, ma non è fluido come lo Slow-mo o l'app Android.
- Niente viene caricato: il video resta nella memoria della pagina finché non lo salvi.
- **Salvare in Galleria**: su iPhone tocca ⬇ o 📷 e scegli *Salva video* / *Salva immagine* per metterlo nell'app Foto
  (una pagina web non può scrivere direttamente nelle Foto). Su Android il file va nella cartella *Download*, visibile in Galleria.

L'hai provata su un iPhone? La [pagina di prova per iPhone](https://giovannidad.github.io/BeyVideoAssist/iphone-test/)
misura come funziona sul tuo modello: mandaci i risultati.

## Come si usa

| Schermata | Cosa fare |
|---|---|
| **Fotocamera** | In alto c'è la modalità in uso (es. `240 fps · 1280×720`). Tocca il tasto rosso per registrare, di nuovo per fermare. La registrazione si ferma da sola dopo 60 s. |
| **Lettore** | Tocca una velocità per riprodurre a quella velocità. Tocca il video o il tasto centrale per play/pausa. Gira la rotella per muoverti fotogramma per fotogramma. Allarga due dita per zoomare. |
| **Barra in alto** | **Nuovo video** torna alla fotocamera (il video attuale viene scartato). 📷 salva il fotogramma attuale come foto (`Pictures/BeyVideoAssist`), ⬇ salva il video in Galleria, l'icona di condivisione lo invia. ⋮ apre *Informazioni* e il link a questo repository. |

## Telefoni compatibili

- Android **8.0 (API 26)** o successivo, con fotocamera posteriore.
- La frequenza dipende dal telefono. I 240 fps richiedono una fotocamera con supporto
  *constrained high-speed video* (quasi tutti i telefoni di fascia media/alta dal 2019 circa).
  Gli altri registrano a 120, 60 o 30 fps: il rallentatore funziona lo stesso, ma è più fluido
  quanto più alta è la frequenza.

Provata su:

| Telefono | Android | Modalità |
|---|---|---|
| OnePlus Nord (AC2001) | 12 | 240 fps · 1280×720 |

L'hai provata su un altro telefono? [Apri una segnalazione](https://github.com/giovannidad/BeyVideoAssist/issues/new/choose)
con il modello e la modalità mostrata nella schermata della fotocamera: lo aggiungiamo alla tabella.

## Come funziona (per sviluppatori)

- **Kotlin + Jetpack Compose**, una sola activity, nessuna dipendenza esterna oltre ad AndroidX.
- **Registrazione**: sessione Camera2 *constrained high-speed* (o sessione normale come ripiego) →
  superficie di ingresso dell'encoder H.264 hardware; microfono → encoder AAC; entrambi uniti in MP4.
  L'encoder inserisce un fotogramma completo ogni 0,2 s, così si raggiunge qualsiasi punto quasi
  istantaneamente.
- **Riproduzione**: Media3 ExoPlayer con posizionamento esatto. I salti rapidi della rotella e della
  barra vengono accorpati (uno alla volta, si tiene solo l'ultima destinazione), così lo scorrimento
  non resta mai indietro rispetto al dito.
- Particolarità dei dispositivi gestite: alcune fotocamere Qualcomm si bloccano in modalità alta
  velocità se il flusso di registrazione non viene consumato di continuo; alcuni encoder usano
  l'orologio monotonico anche quando la fotocamera dichiara quello di avvio (rilevato a runtime).

La struttura del codice è descritta nel [README in inglese](README.md#how-it-works-for-developers).

## Compilare dai sorgenti

Servono JDK 17+ (consigliato 21) e l'Android SDK (piattaforma 37).

```bash
git clone https://github.com/giovannidad/BeyVideoAssist.git
cd BeyVideoAssist
./gradlew assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # installa su un telefono collegato via USB
```

`scripts/env.sh` imposta `JAVA_HOME`/`ANDROID_HOME` per il computer del manutentore; adatta i percorsi al tuo.

### Versione di rilascio

```bash
./gradlew assembleRelease      # → app/build/outputs/apk/release/app-release.apk
```

La versione di rilascio è firmata con una chiave conservata **fuori** dal repository, letta da
`~/.android-keys/beyvideoassist.properties` (o dal percorso in `BEY_SIGNING_PROPERTIES`).
Il formato del file è descritto nel [README in inglese](README.md#release-build).
Senza quel file l'APK di rilascio viene creato senza firma.

## Prossimi passi

- App iOS nativa (intanto c'è già l'[app web](#app-web-per-iphone-e-altri-dispositivi))
- Ripetizione in loop di un tratto scelto
- Confronto affiancato di due registrazioni

Idee e segnalazioni di bug sono benvenute nelle [issue](https://github.com/giovannidad/BeyVideoAssist/issues).

## Contribuire · Privacy · Novità

- [CONTRIBUTING.md](CONTRIBUTING.md) — come segnalare bug e proporre modifiche
- [PRIVACY.md](PRIVACY.md) — cosa fa (e cosa non fa) l'app con i tuoi dati
- [CHANGELOG.md](CHANGELOG.md) — storico delle versioni

## Licenza

BeyVideoAssist è software libero, distribuito con licenza
[GNU General Public License v3.0](LICENSE). Puoi usarlo, studiarlo, condividerlo e modificarlo;
le versioni modificate devono essere distribuite con la stessa licenza.

*Beyblade è un marchio registrato di Takara Tomy / Hasbro. BeyVideoAssist è un progetto
indipendente di appassionati e non è affiliato, approvato o sponsorizzato da loro.*
