# Senjya Android

Native Android client for the [Senjya](https://github.com/syfq91/senjya) self-hosted media server (requires server `1.0.0`+), targeting **phones**, **tablets**, **Android TV**, and **Android Auto**.

## Features

- **Libraries & Discovery**: Browse home shelves, libraries, favorites, and search across movies, TV shows, music, books, and comics.
- **Video Playback**: Media3 (`ExoPlayer`) with direct play and automatic transcode fallback, ASS/SSA subtitle rendering via `libass-android` (`ass-media`), chapter/segment skipping, audio/subtitle/quality selection, and Picture-in-Picture on mobile.
- **Music & Android Auto**: Background `MediaSessionService` playback, queue management, synced/unsynced lyrics, and Android Auto media browsing/resumption.
- **Books & Comics (Mobile)**: EPUB, PDF, and comic reading powered by Readium Kotlin Toolkit with reading progress sync.
- **Offline Downloads**: Download media for offline playback with progress sync on reconnect, opt-in Wi-Fi smart downloads (mobile, off by default), and automatic offline fallback on Home and detail screens when the server is unreachable.
- **TV & Gamepad Support**: 10-foot `androidx.tv` UI with D-pad focus restoration, media-remote keys, and full gamepad controls on TV plus playback shortcuts on mobile.
- **Self-Hosted Friendly**: User-configured server URL with automatic local LAN endpoint fallback, encrypted token storage, and explicit opt-in for plain HTTP on local networks.
- **App Updates**: Optional GitHub Releases update checker/downloader (with SHA-256 verification via `SHA256SUMS.txt` and an opt-in daily auto-check toggle, off by default).

## Screenshots

### Phone

| Home | Movie Detail | Now Playing | Video Player |
| --- | --- | --- | --- |
| ![Phone Home](app-mobile/src/test/screenshots/com.senjya.android.MobileShellScreenshotTest.phoneBottomBarHome.png) | ![Phone Movie Detail](app-mobile/src/test/screenshots/com.senjya.android.ItemDetailScreenshotTest.phoneMovieDetail.png) | ![Phone Now Playing](app-mobile/src/test/screenshots/com.senjya.android.NowPlayingScreenshotTest.phoneNowPlaying.png) | ![Phone Video Player](app-mobile/src/test/screenshots/com.senjya.android.VideoPlayerScreenshotTest.phoneVideoPlayerControls.png) |

### Tablet

| Home | Episode Detail |
| --- | --- |
| ![Tablet Home](docs/screenshots/tablet-home.png) | ![Tablet Episode Detail](docs/screenshots/tablet-detail.png) |

| Now Playing | Lyrics |
| --- | --- |
| ![Tablet Now Playing](docs/screenshots/tablet-now-playing.png) | ![Tablet Lyrics](docs/screenshots/tablet-now-playing-lyrics.png) |

| Video Player |
| --- |
| ![Tablet Video Player](docs/screenshots/tablet-video-player.png) |

### Android TV

| Home | Movie Detail |
| --- | --- |
| ![TV Home](app-tv/src/test/screenshots/com.senjya.android.tv.TvHomeScreenshotTest.tvHomeShelves.png) | ![TV Movie Detail](app-tv/src/test/screenshots/com.senjya.android.tv.TvItemDetailScreenshotTest.tvMovieDetailWithStreams.png) |

| Now Playing | Video Player |
| --- | --- |
| ![TV Now Playing](app-tv/src/test/screenshots/com.senjya.android.tv.TvNowPlayingScreenshotTest.tvNowPlaying.png) | ![TV Video Player](app-tv/src/test/screenshots/com.senjya.android.tv.TvVideoPlayerScreenshotTest.tvVideoPlayerControls.png) |

## Tech Stack

- **Language & Async**: Kotlin, Coroutines, Flow
- **UI**: Jetpack Compose, Material 3 (Adaptive / WindowSizeClass), Compose for TV (`androidx.tv:tv-material`)
- **Media**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`), `ass-media` (`libass-android`)
- **Reader**: Readium Kotlin Toolkit (mobile only)
- **Networking & Storage**: OpenAPI-generated client (Retrofit, OkHttp, Moshi), Room, WorkManager, Coil 3
- **DI**: Hilt
- **SDK**: `minSdk 24` · `targetSdk 36` · `compileSdk 37`

## Module Structure

```text
app-mobile/        Phone and tablet application entry point (com.senjya.android)
app-tv/            Android TV application entry point (com.senjya.android.tv)
core-api/          Generated OpenAPI client, auth, repositories, downloads
core-model/        Shared domain models
core-player/       Media3 setup, libass integration, playback service, progress sync
core-ui/           Shared Compose components, theme, and input helpers
feature-library/   Home, browse, item detail, search, favorites, downloads
feature-video/     Video player UI, gestures, chapters/segments, PiP
feature-music/     Music queue, now-playing, mini-player, lyrics
feature-reader/    Readium-based book/comic reader (mobile only)
feature-settings/  Server connection, authentication, preferences
```

## Building & Testing

```bash
./gradlew assembleDebug              # Build both mobile and TV debug APKs
./gradlew test                       # Run unit tests
./gradlew lint                       # Run Android lint
./gradlew ktlintCheck                # Check Kotlin formatting (ktlint)
./gradlew verifyRoborazziDebug       # Verify Roborazzi screenshot tests
./gradlew connectedDebugAndroidTest  # Run instrumented tests (requires emulator/device)
```

Run the full local check suite before pushing:

```bash
./gradlew ktlintCheck lint test verifyRoborazziDebug assembleDebug
```

After updating dependency versions, refresh the committed Gradle lockfiles:

```bash
./gradlew resolveAndLockAll --write-locks
```

For release signing, configure `keystore.properties` at the repository root or set the `SENJYA_KEYSTORE_PATH` environment variable (see [docs/release-checklist.md](docs/release-checklist.md)).

## Design System

The app uses the flat Senjya dusty-mauve dusk palette (dark default, light theme, System/Dark/Light setting on mobile), semantic tokens via `SenjyaThemeTokens` (including the `#FFE0A3` dark / `#5B4668` light focus ring), adaptive and monochrome launcher icons, a vector TV banner, and self-hosted **Outfit** fonts (`400`/`500`/`600`). Outfit is licensed under the SIL Open Font License 1.1; see [core-ui/FONT_LICENSE_OUTFIT.txt](core-ui/FONT_LICENSE_OUTFIT.txt).

## Documentation

- [Architecture & Decisions](docs/decisions.md)
- [API Notes](docs/api-notes.md)
- [Reading Progress Sync](docs/reading-sync.md)
- [Android Auto](docs/android-auto.md)
- [UI Conventions](docs/ui-conventions.md)
- [Release Checklist](docs/release-checklist.md)
