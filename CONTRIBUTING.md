# Contributing · Contribuire

[English](#english) · [Italiano](#italiano)

## English

Thanks for helping! The most useful contributions right now:

1. **Device reports** — try the app on your phone and [open an issue](https://github.com/giovannidad/BeyVideoAssist/issues/new/choose)
   with the phone model, Android version and the mode shown on the camera screen (e.g. `240 fps · 1280×720`).
2. **Bug reports** — what you did, what happened, what you expected. Screenshots help a lot.
3. **Translations** — strings live in `app/src/main/res/values*/strings.xml`. Copy `values/strings.xml`
   to `values-<language>/strings.xml` and translate it.
4. **Code** — fork the repo, create a branch, open a pull request.

Guidelines for code:
- Keep the app simple: every new control must be usable with one hand in portrait mode.
- Performance first: nothing may block the main thread or make the jog wheel lag.
- Build with `./gradlew assembleDebug` without warnings before opening a pull request.
- By contributing you agree that your contribution is released under the GPL-3.0 license.

## Italiano

Grazie per l'aiuto! I contributi più utili adesso:

1. **Prove sui telefoni** — prova l'app sul tuo telefono e [apri una segnalazione](https://github.com/giovannidad/BeyVideoAssist/issues/new/choose)
   con modello, versione di Android e la modalità mostrata nella schermata della fotocamera (es. `240 fps · 1280×720`).
2. **Segnalazioni di bug** — cosa hai fatto, cosa è successo, cosa ti aspettavi. Gli screenshot aiutano molto.
3. **Traduzioni** — i testi sono in `app/src/main/res/values*/strings.xml`. Copia `values/strings.xml`
   in `values-<lingua>/strings.xml` e traducilo.
4. **Codice** — fai un fork, crea un branch, apri una pull request.

Regole per il codice:
- L'app deve restare semplice: ogni nuovo comando deve essere usabile con una mano in verticale.
- Prima le prestazioni: niente deve bloccare il thread principale o rallentare la rotella.
- Prima di aprire una pull request, compila con `./gradlew assembleDebug` senza avvisi.
- Contribuendo accetti che il tuo contributo sia distribuito con licenza GPL-3.0.
