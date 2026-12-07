# KickFlow

<p align="center">
  <img src="docs/assets/kickflow-icon.png" width="160" alt="KickFlow app icon">
</p>

<p align="center">
  <a href="https://github.com/reda-lmoudir/KickFlow/releases/latest">
    <img src="https://img.shields.io/badge/Download%20APK-GitHub%20Release-2ea44f?style=for-the-badge&logo=android&logoColor=white" alt="Download APK from GitHub Release">
  </a>
</p>

KickFlow is a privacy-first Android client for Kick, built with Kotlin and Jetpack Compose. It combines live, VOD, and clip playback with chat, a local library, saved videos, watch history, and offline downloads—without ads, analytics, or tracking.

> **Early release:** v0.1.0 is an initial public release. KickFlow currently relies on Kick web/mobile endpoints that are not guaranteed to be stable or officially documented.

## Highlights

- No account required for browsing, searching, and watching
- Optional Kick sign-in — adds the channels you follow on Kick to Following
- No ads, analytics, or tracking in the app
- Jetpack Compose UI with light/dark/system themes
- Home feed with categories and viewer counts
- Channel pages with live status, past broadcasts, and clips
- Media3-based player with quality selection, audio-only mode, chat, replay chat, mini-player, and picture-in-picture
- Local following, saved items, watch history, and resume position
- Offline downloads with pause, resume, retry, delete, and progress notifications
- Local crash diagnostics shown in Settings

## Sign in (optional)

You can sign in to your Kick account from Settings or Following. Sign-in happens on Kick's own login page inside a WebView — KickFlow never sees your password. The session is stored encrypted on your device, and your followed channels appear first in Following. You can sign out from Settings at any time.

## Project status

The project is usable as an early preview, but it is not yet a production-ready Play Store release. The main known risk is the use of Kick endpoints that may change without notice.

### Roadmap

- Add Arabic localization and full RTL testing
- Improve cached/offline browsing when the network is unavailable
- Add more robust API compatibility and fallback handling
- Expand UI/device testing across Android versions and form factors
- Add screenshots, release builds, and a signed distribution workflow

## Requirements

- Android Studio Ladybug or newer
- JDK 21 for the Gradle toolchain
- Android SDK 35
- Android device or emulator running Android 8.0 (API 26) or newer

## Build and test

```bash
./gradlew :app:assembleDebug
./gradlew :app:test
```

The debug APK is produced as `app/build/outputs/apk/debug/kickflow.apk`.

## Release signing

Never commit a keystore, passwords, or signing secrets. Create a local `keystore.properties` file from the provided example, or configure the same values in your CI secret store. The file is ignored by Git.

See [docs/SIGNING.md](docs/SIGNING.md) for the complete Android signing workflow.

## Privacy

KickFlow does not intentionally include advertising, analytics, or tracking SDKs. Personal library data such as follows, history, saved items, and download metadata is stored locally on the device. If you sign in, your Kick session is stored encrypted on your device and is only sent to Kick. Network requests are made to Kick and 7TV services required to provide content and emotes.

## Disclaimer

KickFlow is an independent third-party client and is not affiliated with or endorsed by Kick. Users are responsible for complying with the terms and policies of the services they access.

## License

KickFlow is free software licensed under the [GNU General Public License v3.0](LICENSE).
