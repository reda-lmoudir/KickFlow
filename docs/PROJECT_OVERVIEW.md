# KickFlow — App Specifications and Features

## Application specifications

- **Platform:** Android
- **Application ID:** `com.reda.kickflow`
- **Current version:** `0.1.0`
- **Minimum Android version:** Android 8.0 / API 26
- **Target Android version:** API 35
- **Build technology:** Kotlin, Jetpack Compose, Material 3, Gradle Kotlin DSL
- **Playback engine:** AndroidX Media3 / ExoPlayer
- **Local storage:** Room Database and DataStore Preferences
- **Networking:** Ktor HTTP client
- **Image loading:** Coil
- **Dependency injection:** Hilt
- **License:** GNU General Public License v3.0

## Application features

### Discovery

- Browse live streams
- Sort streams by viewer count
- Browse categories and subcategories
- Filter the home feed by category
- Search for channels
- View channel profiles and channel statistics

### Video playback

- Watch live streams
- Watch past broadcasts (VOD)
- Watch clips
- Select video quality
- Audio-only playback mode
- Mini-player playback
- Android Picture-in-Picture support
- Play, pause, seek, skip, mute, and fullscreen controls
- Playback position and resume support

### Chat

- Live chat panel
- Chat replay for supported past broadcasts
- Native Kick emotes
- 7TV emotes
- Message pinning
- Copy chat messages
- Link and mention detection
- Latest-message navigation

### Personal library

- Follow channels locally without requiring an account
- Saved videos
- Watch history
- Resume position for recordings
- Downloaded videos library
- Download progress and status display
- Pause, resume, retry, and delete downloads
- Offline playback for completed downloads

### User experience

- Light theme
- Dark theme
- System theme
- Material 3 interface
- Splash screen
- Pull-to-refresh
- Empty states and retry states
- Picture-in-Picture transition when leaving the player
- Local crash diagnostics in Settings

### Privacy

- No advertising SDKs
- No analytics SDKs
- No tracking SDKs
- No account required for browsing and playback
- Follows, saved items, history, and download metadata remain local to the device
