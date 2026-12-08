# KickFlow

<p align="center">
  <img src="docs/assets/kickflow-icon.png" width="160" alt="KickFlow app icon">
</p>

### A privacy-respecting Kick client for Android.

KickFlow is a Kick client built with Jetpack Compose and Material 3.

Watch live streams, VODs and clips with chat — plus a local library and offline downloads. No account needed. No ads. No analytics. No tracking.

[**Download APK**](https://github.com/reda-lmoudir/KickFlow/releases/latest) · [**Releases**](https://github.com/reda-lmoudir/KickFlow/releases) · [**Report an issue**](https://github.com/reda-lmoudir/KickFlow/issues)

<p align="center">
  <img src="https://img.shields.io/badge/version-0.2.0-2ea44f?style=flat-square" alt="Version 0.2.0">
  <img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square" alt="License GPL-3.0">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white" alt="Requires Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7f52ff?style=flat-square&logo=kotlin&logoColor=white" alt="Built with Kotlin 2.1.0">
</p>

https://github.com/user-attachments/assets/9ecb85f5-89d7-4597-98de-89bd436db5aa

> **Early release:** v0.2.0 is an early public release. KickFlow relies on Kick web/mobile endpoints that are not officially documented and may change without notice.

---

## Why KickFlow?

Kick's official app and website track what you watch, and the basics expect an account.

KickFlow gives you live streams, VODs, clips and chat without signing in and without being tracked. Your follows, history and downloads stay on your device, and signing in is optional — when you do, it happens on Kick's own login page inside the app, so KickFlow never sees your password.

---

## Features

### Watch
- Live streams, past broadcasts (VODs) and clips
- Media3 player with quality selection, audio-only mode and picture-in-picture
- Mini-player and background playback — keep watching while you browse
- Resume where you left off

### Chat
- Live chat and replay chat synced with VOD playback
- 7TV emotes

### Library
- Follow channels locally, save videos and keep watch history — all on your device
- Home feed with categories and viewer counts
- Channel pages with live status, past broadcasts and clips

### Offline
- Download videos for offline watching
- Pause, resume, retry and delete, with progress notifications

### Account (optional)
- Sign in to your Kick account from Settings or Following
- Your followed channels appear first in Following
- Sign-in happens on Kick's own login page in a WebView, and the session is stored encrypted on your device

### Privacy
- No ads, analytics, or tracking SDKs
- No Google account required
- All data stored locally on your device
- Network requests go only to Kick and 7TV services required to provide content and emotes

---

## Download

### Stable Release
Each release has a single universal APK that works on every device.

- **Not sure?** Download the APK from the [latest release](https://github.com/reda-lmoudir/KickFlow/releases/latest) — it installs on any Android 8.0+ phone or tablet.

### Requirements
**Minimum Requirement:** Android 8.0+

### Verifying Authenticity
To ensure the authenticity of the APK and verify it has not been tampered with, you can check the signing certificate fingerprint using tools like AppVerifier.

**Debug Certificate SHA-256 Fingerprint:** `BB:94:C4:2B:BA:85:38:EB:87:B5:12:2D:E4:56:2A:D4:CB:AD:D5:43:81:2B:6A:13:6A:38:0F:80:5C:DE:56:06`

---

## Build from source

Requirements:
- Android Studio Ladybug or newer
- JDK 21 for the Gradle toolchain
- Android SDK 35

```bash
./gradlew :app:assembleDebug
./gradlew :app:test
```

The debug APK is produced as `app/build/outputs/apk/debug/kickflow.apk`.

See [docs/SIGNING.md](docs/SIGNING.md) for the release signing workflow. Never commit a keystore, passwords or signing secrets.

---

## Roadmap

- Arabic localization and full RTL support
- More robust API compatibility and fallback handling
- Better cached/offline browsing when the network is unavailable
- More UI and device testing across Android versions and form factors
- Signed release builds and a distribution workflow

## Contributing

Contributions are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Acknowledgments

KickFlow stands on the shoulders of giants. Special thanks to:

- **[Media3 / ExoPlayer](https://github.com/androidx/media):** The gold standard for Android media playback.
- **[Jetpack Compose](https://developer.android.com/compose):** For enabling the beautiful, modern UI.
- **[Material Design 3](https://m3.material.io):** For the design system and guidelines.
- **[7TV](https://7tv.app):** For the emotes in chat.
- **[OpenKick](https://github.com/Gallbladderz/OpenKick):** An open-source Kick client whose sign-in approach informed KickFlow's.

---

## Disclaimer

KickFlow is an independent third-party client and is not affiliated with or endorsed by Kick. Users are responsible for complying with the terms and policies of the services they access.

---

## License & Copyright

**KickFlow** is Free Software: You can use, study, share, and improve it at your will.

It is distributed under the **GNU General Public License v3 (GPLv3)**.

**Copyright © 2026 reda-lmoudir**
