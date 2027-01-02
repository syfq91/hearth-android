# AGENTS.md

Guidance for AI coding agents working on **Senjya Android**, a native Android client (phone, tablet, Android TV) for the [Senjya](https://github.com/syfq91/senjya) self-hosted media server. Read this file fully before making changes.

## Project summary

- Senjya serves movies, TV, music, books and comics from the user's own server. This app is a client for it.
- Targets: **phone**, **tablet**, **Android TV**.
- Senjya is a work in progress and its API can change. Treat the server's OpenAPI schema as the source of truth for the API.

## Mandated technology choices

Do not replace these without asking the user.

| Area | Choice |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, adaptive layouts (window size classes) |
| TV UI | Compose for TV (`androidx.tv`) |
| Video and music playback | Media3 (ExoPlayer, MediaSession) |
| ASS/SSA subtitles | [libass-android](https://github.com/peerless2012/libass-android) via its Media3 extension (`io.github.peerless2012:ass-media`) |
| Book reading (mobile only) | Readium Kotlin Toolkit |
| Networking | Typed client generated from Senjya's OpenAPI schema |
| DI | Hilt (or Koin if the user prefers; ask once, then stay consistent) |
| Async | Kotlin coroutines and Flow |
| Build | Gradle with Kotlin DSL and a version catalog (`libs.versions.toml`) |

## Module layout

```
app-mobile/        Phone and tablet application entry point
app-tv/            Android TV application entry point
core-api/          Generated OpenAPI client, auth, repositories
core-model/        Shared domain models
core-player/       Media3 setup, libass integration, playback state, progress sync
core-ui/           Shared Compose components and theme (no TV-only or mobile-only code)
feature-library/   Browse, detail pages, search, favorites
feature-video/     Video player screens
feature-music/     Music queue and now-playing
feature-reader/    Readium-based reader (mobile only)
feature-settings/  Server connection, accounts, preferences
```

Rules:
- `feature-*` modules depend on `core-*`, never on each other.
- `core-*` modules never depend on `feature-*` or `app-*`.
- The TV app does not include `feature-reader`.
- Form-factor-specific UI lives in the app module or a clearly named `tv`/`mobile` package. Do not stretch tablet layouts onto TV.

## Commands

Run these before declaring work finished. Fix failures; do not skip or disable checks.

```
./gradlew assembleDebug           # build both apps
./gradlew test                    # unit tests
./gradlew lint                    # Android lint
./gradlew ktlintCheck             # formatting (ktlint) [adjust if another formatter is chosen]
./gradlew verifyRoborazziDebug    # screenshot tests [adjust if another tool is chosen]
./gradlew connectedDebugAndroidTest  # instrumented tests (needs emulator)
```

If a command does not exist yet, say so rather than inventing success.

## Working with the Senjya server

- Generate the API client from the server's OpenAPI schema. Do not hand-write request and response types that the schema already defines.
- Never hardcode server URLs, credentials or tokens. The user enters the server address at first run.
- Store tokens in encrypted storage (Android Keystore-backed). Never log tokens, passwords or full authorization headers.
- Home servers are often plain HTTP on the local network. Handle cleartext through an explicit, user-visible choice and a scoped network security config, not a blanket `usesCleartextTraffic="true"` without justification.
- For testing, run a local Senjya instance with sample media (Docker, see the Senjya README). Prefer it over mocks for integration tests; use mocks only for unit tests.
- Playback must follow Senjya's documented playback contract. Read `docs/development/api.md` in the Senjya repo before writing playback code.

## Feature conventions

### Playback
- Use a single player owner (service or scoped holder). No players created inside composables.
- Release the player in the correct lifecycle callbacks. Check for leaks when changing player code.
- Sync resume position to the server periodically and on pause, stop and exit.
- Subtitles: keep ASS rendering behind a small interface in `core-player` so the library can be swapped. Verify both embedded tracks and external `.ass` files, and behavior when the server transcodes.
- Music uses a MediaSession so notification, lock screen and Bluetooth controls work.

### Reading (mobile only)
- Use Readium for EPUB first. Check its support for PDF and CBZ before adding other libraries. Confirm CBR (RAR) support before promising it.
- Map Readium locators to whatever reading-position format Senjya stores. Document the mapping in `docs/`.
- Check Readium's license terms against how the app will be distributed.

### Android TV
- Every interactive element must be reachable and visibly focused with a D-pad. Test with an emulator or device remote, not touch.
- Handle Back, Select, media keys and long-press.
- Provide the leanback launcher banner and required TV manifest entries.
- Use 10-foot sizing: large text, safe-area margins, no small tap targets.

### Phone and tablet
- Use window size classes for adaptive layouts. Support rotation, split screen and foldables without losing state.

## Code standards

- Follow Kotlin official style and the formatter config in the repo.
- Unidirectional data flow: UI observes `StateFlow` from a ViewModel. No business logic in composables.
- Composables take state and callbacks; keep them previewable. Add `@Preview` for new reusable components.
- No `!!` in production code. No `GlobalScope`. No blocking calls on the main thread.
- Prefer small, focused functions and explicit types at public API boundaries.
- All user-facing strings go in string resources. Support RTL and large font sizes.
- Add dependencies only through the version catalog, and only when needed. State why in the PR description.

## Testing

- New logic needs unit tests (repositories, ViewModels, mappers).
- New or changed screens need a screenshot test for each relevant form factor (phone, tablet, TV).
- Player, reader and sync changes need at least one integration test or a documented manual test.
- Keep tests deterministic. No real network calls in unit tests.

## Workflow

1. Work on one vertical slice at a time (UI, ViewModel, repository, tests together).
2. Use a branch per feature. Commit each task separately with a clear message; do not combine multiple tasks into one commit.
3. Update relevant docs (`docs/`, `README.md`) and `CHANGELOG.md` (`## [Unreleased] - X.Y.Z`) whenever a change is user-facing or alters architecture/conventions. Set/bump `X.Y.Z` using SemVer based on the accumulated unreleased changes (`major` for breaking changes, `minor` for new features, `patch` for fixes only).
4. Make sure all commands above pass before finishing and before pushing; CI runs `ktlintCheck`, `lint`, `test`, `verifyRoborazziDebug`, and `assembleDebug`.
5. In your final message, summarize what changed, what was tested, and anything left unverified.

## Boundaries: ask the user first

- Changing a mandated technology choice or module structure.
- Adding analytics, crash reporting or any third-party service that sends data off the device.
- Changing permissions, signing configuration, or application IDs.
- Anything that deletes user data or modifies the Senjya server.
- Raising the minimum SDK version.

## Security and privacy

- The app talks only to the user's own Senjya server. No telemetry and no external requests without explicit approval.
- Do not commit secrets, keystores or `.env` files.
- Treat all server responses, file names and subtitle or book content as untrusted input.

## Known risks

- Senjya's API is still changing. Regenerate the client and fix breakages rather than patching generated code.
- libass-android is a small community library. Pin its version and note any workaround in `docs/`.
- ASS handling during transcoding may need server-side support. Report findings instead of guessing.
- TV focus handling is the most error-prone area. Verify it by running the app.

## Decided project settings

- Application IDs: `com.senjya.android` (mobile) and `com.senjya.android.tv` (TV), with `.debug` suffix on debug builds; app name "Senjya" ("Senjya Debug" / "Senjya TV Debug" on debug builds)
- SDK: `minSdk 24`, `targetSdk 36`, `compileSdk 37`
- DI: Hilt
- Minimum supported Senjya server: `1.0.0` (see `ServerVersionWarning`)
- Distribution: GitHub Releases APKs only (see `docs/release-checklist.md`)
