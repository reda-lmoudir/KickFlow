# KickFlow

<p align="center">
  <img src="docs/assets/kickflow-icon.png" width="160" alt="KickFlow app icon">
</p>

<p align="center">
  <strong>Privacy-first Android client for Kick</strong>
</p>

<p align="center">
  Watch live streams, VODs and clips with chat — plus a local library and offline downloads.<br>
  No account needed. No ads. No analytics. No tracking.
</p>

<p align="center">
  <a href="https://github.com/reda-lmoudir/KickFlow/releases/latest">
    <img src="https://img.shields.io/badge/Download%20APK-GitHub%20Release-2ea44f?style=for-the-badge&logo=android&logoColor=white" alt="Download the KickFlow APK from the latest GitHub release">
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-0.1.0-2ea44f?style=flat-square" alt="Version 0.1.0">
  <img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square" alt="License GPL-3.0">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white" alt="Requires Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7f52ff?style=flat-square&logo=kotlin&logoColor=white" alt="Built with Kotlin 2.1.0">
</p>

https://github.com/user-attachments/assets/9ecb85f5-89d7-4597-98de-89bd436db5aa

> **Early release:** v0.1.0 is an initial public release. KickFlow relies on Kick web/mobile endpoints that are not officially documented and may change without notice.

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
- Sign-in happens on Kick's own login page in a WebView — KickFlow never sees your password, and the session is stored encrypted on your device

## Install

Download the latest APK from the [releases page](https://github.com/reda-lmoudir/KickFlow/releases/latest) and install it on your device. Android 8.0 (API 26) or newer is required.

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

## Privacy

KickFlow does not intentionally include advertising, analytics or tracking SDKs. Your follows, history, saved items and download metadata stay on your device. If you sign in, your Kick session is stored encrypted on your device and is only sent to Kick. Network requests go to Kick and 7TV services required to provide content and emotes.

## Roadmap

- Arabic localization and full RTL support
- More robust API compatibility and fallback handling
- Better cached/offline browsing when the network is unavailable
- More UI and device testing across Android versions and form factors
- Signed release builds and a distribution workflow

## Contributing

Contributions are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).

## Disclaimer

KickFlow is an independent third-party client and is not affiliated with or endorsed by Kick. Users are responsible for complying with the terms and policies of the services they access.

## License

KickFlow is free software licensed under the [GNU General Public License v3.0](LICENSE).
