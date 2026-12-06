# KickFlow — Project Overview

KickFlow is an independent, privacy-respecting Android client for Kick. It is designed as a clean alternative viewing experience with local library features and no advertising, analytics, or tracking SDKs.

## Features

- Browse live streams and categories
- Search for channels
- View channel profiles, past broadcasts, and clips
- Watch live streams, VODs, and clips
- Display live chat and replay chat when available
- Choose playback quality and audio-only mode
- Continue playback in a mini-player or Picture-in-Picture mode
- Follow channels locally without requiring a Kick account
- Save videos and maintain a local watch history
- Download supported videos for offline playback
- Pause, resume, retry, and delete downloads
- Use light, dark, or system appearance settings
- Store personal library data locally on the device

## Technology

- Kotlin
- Jetpack Compose
- Material 3
- Navigation Compose
- Hilt dependency injection
- Room local database
- DataStore preferences
- Ktor HTTP client
- Coil image loading
- AndroidX Media3 and ExoPlayer
- Gradle Kotlin DSL

## Architecture

The project follows a layered Android architecture:

```text
UI / Compose screens
        ↓
ViewModels and UI state
        ↓
Repositories
        ↓
Kick clients, Room, DataStore, and Media3
```

The application separates remote API models from domain models. Local repositories handle follows, saved items, watch history, crash diagnostics, and offline-download metadata.

## Privacy model

KickFlow does not intentionally collect analytics or advertising data. The following information is stored locally on the device:

- Followed channels
- Saved videos
- Watch history and resume positions
- Offline-download metadata
- The latest local crash diagnostic

The application still makes network requests to services needed to provide content, images, video streams, and emotes. The current implementation uses Kick web/mobile endpoints and 7TV endpoints; some Kick endpoints are not officially documented and may change without notice.

## Requirements

- Android Studio Ladybug or newer
- JDK 21
- Android SDK 35
- Android 8.0 / API 26 or newer

## Build

```bash
./gradlew :app:assembleDebug
./gradlew :app:test
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/kickflow.apk
```

## Release signing

Release signing is intentionally configured through a local, ignored `keystore.properties` file. No keystore or password belongs in the repository.

See [SIGNING.md](SIGNING.md) for the complete signing guide.

## Project status

Version `0.1.0` is an early public release. The core browsing, playback, chat, library, and offline-download flows are implemented, while compatibility hardening and broader device testing remain ongoing.

## Roadmap

- Arabic localization and full RTL support
- Better cached browsing during network failures
- More resilient handling of Kick API changes
- Broader UI and device testing
- Release build automation
- Screenshots and installation documentation

## Disclaimer

KickFlow is an independent third-party project. It is not affiliated with or endorsed by Kick. Users are responsible for complying with the terms and policies of the services they access.

## License

KickFlow is licensed under the GNU General Public License v3.0. See [LICENSE](../LICENSE).
