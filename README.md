<p align="center">
  <img src="docs/images/icon.png" width="128" alt="BeyVideoAssist icon">
</p>

<h1 align="center">BeyVideoAssist</h1>

<p align="center">
  Record a battle, then replay it in slow motion — frame by frame, with a jog wheel.<br>
  <a href="README.it.md">🇮🇹 Leggi in italiano</a> · <a href="docs/app/guide/en.md">📖 User guide</a>
</p>

<p align="center">
  <a href="https://github.com/giovannidad/BeyVideoAssist/releases/latest"><img src="https://img.shields.io/github/v/release/giovannidad/BeyVideoAssist?label=download" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="GPL-3.0"></a>
</p>

---

BeyVideoAssist is a free, open-source Android app made for analysing spinning-top battles
(launches, clashes, the exact moment a top is knocked out), but it works for anything fast.

It is designed around three ideas: **very easy to use**, **no lag**, and **nothing saved unless you want it**.

## Features

- 🎥 **High-speed recording** with the rear camera, at the frame rate you choose among those your phone supports:
  240 fps → 120 fps → 60 fps → 30 fps, chosen automatically. Audio included.
- 🐢 **Slow motion** at 0.1× · ¼× · ½× · 1×, and **fast forward** at 2× · 4× · 8×.
  Audio slows down together with the video.
- 🎛️ **Jog wheel**: turn it slowly to move one frame at a time (with a haptic tick),
  spin it fast to cross the video quickly. Plus previous/next frame buttons and a timeline.
- 🔍 **Pinch to zoom** on the video while reviewing; double tap to reset.
- 📸 **Frame photo**: save the frame on screen as a full-resolution picture.
- 🔒 **Private by default**: the video is never written to your gallery. It lives in the app's
  private storage and is deleted when you record a new one or close the app.
- 💾 **Save** to `Movies/BeyVideoAssist` or **Share** to any app (converted to 1080×1920 for Instagram and other social networks) — two separate buttons.
- 📱 Portrait only, follows your phone's light/dark theme, available in English and Italian.
- 🧹 **Resource check**: if storage or RAM is short, the app says roughly how much to free before you can record.
- 🆕 **What's new**: after an update, a short list of what changed.
- 🏁 **Assisted mode**: spoken countdown "3, 2, 1, Ready, Launch!" and a red frame if a top starts too early or too late. The watched area is a rectangle with three preset heights or a custom one, and the motion tolerance is adjustable. Movements are bookmarked on the timeline, the launch window is marked on it from the L to the end of the word, and you choose whether to hear and share the countdown, the ambient audio or both. The app can also **detect the arena's rail** (even if the phone is turned), watch only the inside of it and judge each blader on their own half of the screen, telling you if the phone is in the best position.
- 🚀 **Splash screen** that checks for a new version at startup, then downloads and installs it if you agree.
- 🚫 No ads, no tracking. The internet is used only for the update check ([details](PRIVACY.md)).

## Download & install

1. Go to the [latest release](https://github.com/giovannidad/BeyVideoAssist/releases/latest)
   and download `BeyVideoAssist-x.y.z.apk` on your phone.
2. Open the file. Android will ask you to allow installs from that app (browser or file manager):
   allow it.
3. If **Google Play Protect** warns that the app is unknown, tap **More details → Install anyway**.
   This happens with every app not installed from the Play Store.
4. Open BeyVideoAssist and allow **camera** and **microphone**.

Updates: from 0.4.0 the app tells you at startup when a new version is out, downloads it and opens the installer — just confirm. (The first time Android asks you to allow BeyVideoAssist to install apps.) You can also download the new APK by hand and install it over the old one — no need to uninstall.

## Web app for iPhone and other devices

No Android phone? Open **[the web app](https://giovannidad.github.io/BeyVideoAssist/app/)** in Safari, Chrome or any modern browser.
It has the same player (speeds, jog wheel, frame by frame, zoom), works offline, and you can add it to the
home screen (iPhone: Share → *Add to Home Screen*).

- **Best on iPhone:** record with the Camera app in **Slo-mo** (240 fps), then tap *Open a video*.
  The web app measures the real frame rate and lets you step through every frame.
- It can also record directly, but browsers only give the camera 30–60 fps: fine for a quick look,
  not as smooth as Slo-mo or the Android app.
- Nothing is uploaded: the video stays in the page's memory until you save it.
- **Saving to the gallery**: on iPhone tap ⬇ or 📷 and choose *Save Video* / *Save Image* to put it in Photos
  (a web page cannot write to Photos directly). On Android the file goes to the *Download* folder, shown in the Gallery.

Tried it on an iPhone? The [iPhone test page](https://giovannidad.github.io/BeyVideoAssist/iphone-test/)
measures how well it works on your model — please send us the results.

## How to use

| Screen | What to do |
|---|---|
| **Camera** | The top label shows the mode in use (e.g. `240 fps · 1280×720`). Tap the red button to record, tap again to stop. Recording stops automatically after 60 s. |
| **Player** | Tap a speed to play at that speed. Tap the video or the centre button to play/pause. Turn the wheel to move frame by frame. Pinch to zoom. |
| **Top bar** | **New video** goes back to the camera (the current video is discarded). 📷 saves the current frame as a photo (`Pictures/BeyVideoAssist`), ⬇ saves the video to the gallery, the share icon sends it. ⋮ opens *About* and the link to this repository. |

## Device compatibility

- Android **8.0 (API 26)** or newer, with a rear camera.
- The frame rate depends on the phone. 240 fps requires a camera with *constrained high-speed
  video* support (most mid/high-end phones from ~2019). Other phones record at 120, 60 or 30 fps;
  slow motion still works, but it is smoother the higher the frame rate.

Tested on:

| Phone | Android | Mode |
|---|---|---|
| OnePlus Nord (AC2001) | 12 | 240 fps · 1280×720 |

Tried it on another phone? Please [open an issue](https://github.com/giovannidad/BeyVideoAssist/issues/new/choose)
with the model and the mode shown on the camera screen, and we will add it to the table.

## How it works (for developers)

- **Kotlin + Jetpack Compose**, single activity, no third-party dependencies beyond AndroidX.
- **Recording**: Camera2 constrained high-speed session (or a regular session as fallback) →
  hardware H.264 encoder input surface; microphone → AAC encoder; both muxed into MP4.
  The encoder uses a keyframe every 0.2 s so any frame can be reached almost instantly.
- **Playback**: Media3 ExoPlayer with exact seeking. Rapid seeks from the wheel and the slider
  are coalesced (one in flight, only the latest target kept), so scrubbing never lags behind the finger.
- Device quirks handled: some Qualcomm camera HALs stall in high-speed mode unless the
  recording stream is always consumed; some encoders timestamp frames with the monotonic clock
  even when the camera reports boot-time timestamps (detected at runtime).

```
app/src/main/java/com/beyvideoassist/
├── MainActivity.kt          permissions, navigation camera ⇄ player
├── VideoFiles.kt            temporary file, save to gallery, share
├── recorder/
│   ├── CaptureConfig.kt     picks the best fps/size for the device
│   ├── VideoRecorder.kt     Camera2 + MediaCodec + AudioRecord pipeline
│   └── SyncMuxer.kt         thread-safe MP4 muxer with timestamp alignment
├── player/FrameSeeker.kt    seek coalescing for lag-free scrubbing
└── ui/                      CameraScreen, PlayerScreen, JogWheel, Theme
```

The web app lives in `docs/app/` (plain HTML/CSS/JS, no build step) and is published with GitHub Pages.

## Build from source

Requirements: JDK 17+ (21 recommended) and the Android SDK (platform 37).

```bash
git clone https://github.com/giovannidad/BeyVideoAssist.git
cd BeyVideoAssist
./gradlew assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # install on a phone connected via USB
```

`scripts/env.sh` sets `JAVA_HOME`/`ANDROID_HOME` for the maintainer's machine; adapt the paths to yours.

### Release build

```bash
./gradlew assembleRelease      # → app/build/outputs/apk/release/app-release.apk
```

The release is signed with a key kept **outside** the repository, read from
`~/.android-keys/beyvideoassist.properties` (or the path in `BEY_SIGNING_PROPERTIES`):

```properties
storeFile=/path/to/beyvideoassist-release.jks
storePassword=...
keyAlias=beyvideoassist
keyPassword=...
```

Without that file the release APK is built unsigned.

## Roadmap

- Native iOS app (a [web app](#web-app-for-iphone-and-other-devices) is already available)
- Loop a selected range
- Side-by-side comparison of two recordings

Ideas and bug reports are welcome in the [issues](https://github.com/giovannidad/BeyVideoAssist/issues).

## Contributing · Privacy · Changelog

- [CONTRIBUTING.md](CONTRIBUTING.md) — how to report bugs and propose changes
- [PRIVACY.md](PRIVACY.md) — what the app does (and does not do) with your data
- [CHANGELOG.md](CHANGELOG.md) — version history

## License

BeyVideoAssist is free software, released under the [GNU General Public License v3.0](LICENSE).
You can use, study, share and modify it; modified versions must be released under the same license.

*Beyblade is a trademark of Takara Tomy / Hasbro. BeyVideoAssist is an independent fan project
and is not affiliated with, endorsed or sponsored by them.*
