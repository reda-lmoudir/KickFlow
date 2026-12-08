<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banners/kickflow-android-dark.svg">
    <img alt="KickFlow. Privacy-first Kick client for Android." src="docs/assets/banners/kickflow-android-light.svg" width="100%">
  </picture>

  <p>
    <a href="https://github.com/reda-lmoudir/KickFlow/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/pill/get-github-dark.svg"><img alt="Get it on GitHub" src="docs/assets/badges/pill/get-github-light.svg" height="60"></picture></a>
    <a href="https://ko-fi.com/redalmoudir"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/pill/support-kofi-dark.svg"><img alt="Support on Ko-fi" src="docs/assets/badges/pill/support-kofi-light.svg" height="60"></picture></a>
  </p>

  <p>
    <picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/split/android-dark.svg"><img alt="Android 8.0+" src="docs/assets/badges/split/android-light.svg" height="32"></picture>
    <a href="https://github.com/reda-lmoudir/KickFlow/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/split/release-dark.svg"><img alt="Latest release" src="docs/assets/badges/split/release-light.svg" height="32"></picture></a>
    <a href="LICENSE"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/split/license-dark.svg"><img alt="License: GPL-3.0" src="docs/assets/badges/split/license-light.svg" height="32"></picture></a>
    <a href="#verifying-authenticity"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/split/signed-dark.svg"><img alt="Signed: SHA-256 certificate" src="docs/assets/badges/split/signed-light.svg" height="32"></picture></a>
  </p>

  <p>
    KickFlow is a Kick client built with Jetpack Compose and Material 3.<br>
    Watch live streams, VODs and clips with chat — plus a local library and offline downloads. No account needed. No ads. No analytics. No tracking.
  </p>

  <p>
    <a href="https://github.com/reda-lmoudir/KickFlow/releases/latest"><img alt="Download APK" src="docs/assets/badges/links/download-apk.svg" height="40"></a>
    <a href="https://github.com/reda-lmoudir/KickFlow/issues"><img alt="Report an issue" src="docs/assets/badges/links/report-issue.svg" height="40"></a>
  </p>
</div>

https://github.com/user-attachments/assets/9ecb85f5-89d7-4597-98de-89bd436db5aa

> **Early release:** v0.2.1 is an early public release. KickFlow relies on Kick web/mobile endpoints that are not officially documented and may change without notice.

---

## Why KickFlow?

Kick's official app and website track what you watch, and the basics expect an account.

KickFlow gives you live streams, VODs, clips and chat without signing in and without being tracked. Your follows, history and downloads stay on your device, and signing in is optional — when you do, it happens on Kick's own login page inside the app, so KickFlow never sees your password.

---

## Features

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-watch.svg" width="64" height="64"><br>
      <b>Watch</b><br>
      Live streams, VODs and clips. Media3 player with quality selection, audio-only mode, PiP, mini-player and background playback. Resume where you left off.
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-chat.svg" width="64" height="64"><br>
      <b>Chat</b><br>
      Live chat and replay chat synced with VOD playback. 7TV emotes.
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-library.svg" width="64" height="64"><br>
      <b>Library</b><br>
      Follow channels locally, save videos and keep watch history — all on your device. Home feed and channel pages.
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-offline.svg" width="64" height="64"><br>
      <b>Offline</b><br>
      Download videos for offline watching. Pause, resume, retry and delete, with progress notifications.
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-account.svg" width="64" height="64"><br>
      <b>Account</b><br>
      Optional Kick sign-in on Kick's own login page. Followed channels appear first. Session stored encrypted.
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/icons/feature-privacy.svg" width="64" height="64"><br>
      <b>Privacy</b><br>
      No ads, analytics or tracking SDKs. No Google account required. All data stays on your device.
    </td>
  </tr>
</table>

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

## 💰 Support Development

KickFlow is a free and open-source project. Your support helps keep it alive and add new features.

<a href="https://ko-fi.com/redalmoudir"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/pill/support-kofi-dark.svg"><img alt="Support on Ko-fi" src="docs/assets/badges/pill/support-kofi-light.svg" height="60"></picture></a>

*Your support helps maintain the project and add new features!*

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
