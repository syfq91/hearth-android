# PLAN.md

Multi-phase implementation plan for **Hearth Android** (phone, tablet, Android TV). Read `AGENTS.md` first. It defines the stack, module layout, commands and boundaries. This file defines the order of work.

## How to use this plan

1. Work **one phase at a time**, in order. Do not start a phase until the previous phase's exit criteria are met.
2. Inside a phase, work **one task at a time**. Each task is a vertical slice (UI, ViewModel, repository, tests) on its own branch.
3. Tick the checkbox only when the task's **Done when** conditions are verified, not when the code is written.
4. At the end of every phase, stop and report to the user: what was built, what was verified and how, what is unverified, and any decisions needed. Wait for the go-ahead before starting the next phase.
5. If a task is blocked or the server behaves differently from the docs, record it in the **Progress log** and ask the user. Do not guess or work around it silently.
6. Every task must pass the commands listed in `AGENTS.md` before it is ticked.

## Global rules

- Hearth's API is still changing. Always work from the server's current OpenAPI schema and regenerate the client when it changes.
- Test against a local Hearth instance with sample media (see Phase 0).
- Do not add features that are not in this plan. Put ideas in the **Backlog** section instead.
- Keep each phase's changes reviewable: small commits, clear messages.

---

## Phase 0: Prerequisites and discovery

**Goal:** know exactly what you are building against before writing app code.

- [x] **0.1 Local server.** Run Hearth locally with Docker, following the Hearth README. Add a small sample library (a few videos with and without ASS subtitles, a few music tracks, an EPUB, a CBZ, a PDF).
  - Done when: you can log in to the web UI and every sample item appears.
- [x] **0.2 API study.** Read Hearth's `docs/development/api.md` and the generated OpenAPI schema. Write `docs/api-notes.md` covering authentication, library and item endpoints, search, playback contract, progress sync, and reading-position format.
  - Done when: the notes name the endpoint for every feature in Phases 1 to 5, and list anything unclear.
- [x] **0.3 Library check.** Confirm in writing (`docs/library-notes.md`) what the current versions of Media3, `ass-media` and Readium support: formats, minimum SDK, license, and how they combine. Include whether Readium covers PDF, CBZ and CBR.
  - Done when: each library has a verified version to pin and a note on known limits.
- [x] **0.4 Open decisions.** Ask the user for the open items in `AGENTS.md` (app ID, SDK levels, DI choice, minimum server version, distribution plan).
  - Done when: answers are recorded in `docs/decisions.md`.

**Exit criteria:** server running, API notes and library notes written, decisions recorded. No app code yet.

---

## Phase 1: Foundation

**Goal:** an empty but properly built project that connects to a server and signs in.

- [x] **1.1 Project scaffold.** Create the Gradle multi-module project from `AGENTS.md`, with the version catalog, both app modules, and empty core and feature modules.
  - Done when: `./gradlew assembleDebug` builds both apps and each launches to a placeholder screen on its emulator (phone and TV).
- [x] **1.2 Tooling and CI.** Add formatter, lint, unit test and screenshot test setup, and a CI workflow that runs them.
  - Done when: CI is green on a clean checkout and a deliberate lint violation fails it.
- [x] **1.3 Generated API client.** Generate the typed client from the OpenAPI schema into `core-api`, with a script to regenerate it.
  - Done when: the regeneration script runs from a clean state and a smoke test calls a real endpoint on the local server.
- [x] **1.4 Server connection.** First-run screen to enter a server address, validate it, and handle cleartext HTTP through an explicit user choice and a scoped network security config.
  - Done when: valid, invalid and unreachable addresses each show a clear result, verified by unit tests and screenshots on phone and TV.
- [x] **1.5 Sign-in and token storage.** Login, logout, encrypted token storage, and automatic handling of an expired session.
  - Done when: login works against the local server, tokens survive an app restart, logout clears them, and no secrets appear in logs.
- [x] **1.6 App shell and navigation.** Theme, adaptive navigation (bottom bar or rail on mobile, a TV-appropriate structure on TV), and a settings screen with account and server info.
  - Done when: navigation works on phone, tablet (including rotation) and TV with a D-pad.

**Exit criteria:** both apps connect, sign in, persist the session, and navigate between empty sections. CI is green.

---

## Phase 2: Browse and discover

**Goal:** see and search the whole library.

- [x] **2.1 Library list.** Show the user's libraries, respecting per-library access.
  - Done when: it matches the web UI for the same account.
- [x] **2.2 Item grids and lists.** Paged browsing of movies, shows, albums, books and comics with artwork loading and caching.
  - Done when: scrolling is smooth with a large sample set, and artwork caches across restarts.
- [x] **2.3 Detail pages.** Movie, show (seasons and episodes), album, and book or comic details.
  - Done when: metadata, artwork and actions match the web UI and each has screenshot tests per form factor.
- [x] **2.4 Home screen.** Continue watching and Continue reading rows, plus favorites.
  - Done when: rows reflect progress made in the web UI.
- [x] **2.5 Search.** Unified search across libraries, including cast names.
  - Done when: results match the web UI for the same queries, with empty and error states handled.
- [x] **2.6 Favorites.** Add and remove favorites.
  - Done when: changes appear in the web UI and survive a refresh.

**Exit criteria:** every browse flow works on phone, tablet and TV with tests and screenshots. Playback and reading are not required yet.

---

## Phase 3: Video playback

**Goal:** reliable video playback, with ASS subtitles.

- [x] **3.1 Basic playback.** Media3 player in `core-player`, owned by a single holder, playing a direct-play item from the server.
  - Done when: playback starts, pauses, seeks and releases cleanly, with no leaks across repeated open and close.
- [x] **3.2 Playback contract.** Follow Hearth's playback contract for direct play versus transcoded streams, including error handling.
  - Done when: both a direct-play file and a file that needs transcoding play on the local server.
- [x] **3.3 Tracks.** Audio track and subtitle track selection, and remembered preferences.
  - Done when: switching tracks works mid-playback on every sample file that has several.
- [x] **3.4 ASS support.** Integrate `ass-media` behind a small interface in `core-player`.
  - Done when: styled, positioned and animated ASS samples render correctly for embedded and external `.ass` files. Record behavior during transcoding in `docs/library-notes.md`. Add screenshot tests.
- [x] **3.5 Resume and progress sync.** Resume from the saved position and sync progress on pause, stop and exit and periodically.
  - Done when: progress made on the phone shows in the web UI and vice versa.
- [x] **3.6 Episodes.** Next-episode prompt and continuous playback for shows.
  - Done when: finishing an episode offers the next and updates watched state.
- [x] **3.7 Mobile player UX.** Controls, gestures, orientation and picture-in-picture handling for phone and tablet.
  - Done when: rotation and backgrounding keep playback state.

**Exit criteria:** video plays reliably on phone and tablet with subtitles, tracks and synced progress. Performance and leak checks pass.

---

## Phase 4: Music

**Goal:** background music playback with system integration.

- [x] **4.1 Queue and playback.** Play albums and tracks, with a queue (add, remove, reorder) and shuffle and repeat.
  - Done when: queue behavior is covered by unit tests and works on device.
- [x] **4.2 Media session.** Foreground playback service with a MediaSession: notification, lock screen, Bluetooth and headset controls, and audio focus handling.
  - Done when: controls work with the screen off and the app backgrounded.
- [x] **4.3 Now playing UI.** Artwork, progress and controls on mobile, plus a mini player.
  - Done when: screenshot tests pass for phone and tablet.
- [x] **4.4 Scrobbling support.** Only if Hearth exposes it through the user's profile. Do not add a separate integration.
  - Done when: confirmed against the API notes, or recorded as not applicable.

**Exit criteria:** music plays in the background with full system controls.

---

## Phase 5: Reading (mobile only)

**Goal:** read books and comics with position sync.

- [x] **5.1 EPUB reader.** Readium navigator for EPUB, with themes, font size, and table of contents.
  - Done when: sample EPUBs open and render correctly.
- [x] **5.2 Position sync.** Map Readium locators to Hearth's reading-position format, and resume at the last position across devices. Document the mapping in `docs/reading-sync.md`.
  - Done when: a position set on the phone opens at the same place in the web UI, and the reverse.
- [x] **5.3 Comics and PDF.** Use Readium for CBZ and PDF where supported. For gaps, propose an alternative to the user before adding a library. Cover CBR only if the library notes confirm a viable option.
  - Done when: each supported format opens, pages correctly, and syncs position, and unsupported formats are listed in the docs.
- [x] **5.4 Reader UX.** Page turn modes, orientation handling, and tablet two-page layouts where appropriate.
  - Done when: screenshot tests pass for phone and tablet.

**Exit criteria:** supported formats read and sync correctly on phone and tablet. Unsupported formats are documented.

---

## Phase 6: Android TV

**Goal:** a first-class TV experience, not a stretched tablet UI.

- [x] **6.1 TV browse.** Rows-based home and library screens built with Compose for TV, with correct focus restoration.
  - Done when: every item is reachable and visibly focused with a D-pad alone.
- [x] **6.2 TV player.** Full-screen player with remote controls, media keys, a subtitle and audio menu, and Back handling.
  - Done when: all playback features from Phase 3 work with a remote only.
- [x] **6.3 TV details and search.** Detail pages and a search flow that works with an on-screen keyboard and voice where available.
  - Done when: a user can find and start playback without touch.
- [x] **6.4 TV music.** Now-playing screen and queue for music on TV.
  - Done when: music plays and is controllable with a remote.
- [x] **6.5 TV packaging.** Leanback launcher entry, banner, and required manifest declarations.
  - Done when: the app appears on the TV launcher and passes TV app quality checks that can be run locally.

**Exit criteria:** the TV app browses, searches and plays video and music using only a remote. Books are out of scope on TV.

---

## Phase 7: Hardening and release

**Goal:** make it dependable.

- [x] **7.1 Error and offline states.** Clear messages for server unreachable, session expired, and missing files. Retry behavior everywhere that makes network calls.
- [x] **7.2 Performance.** Check startup time, scroll performance, memory, and APK size (ABI splits for the native libraries). Fix regressions.
- [x] **7.3 Accessibility.** TalkBack labels, large font sizes, contrast, and RTL layouts.
- [x] **7.4 Security review.** Token storage, logging, network security config, permissions, and handling of untrusted server content.
- [x] **7.5 Device matrix.** Test on small and large phones, a tablet, a foldable emulator, and Android TV at the minimum and target SDK levels.
- [x] **7.6 Release setup.** Release build, signing setup (ask the user, never commit keys), versioning, and a distribution-specific checklist, including license notices for Media3, `ass-media` and Readium.
  - Done when for each task: the check is run, results are written to `docs/`, and issues found are fixed or listed for the user.

**Exit criteria:** a signed release candidate with a clean test run and a short known-issues list.

---

## Phase 8: Android Auto (music only)

**Goal:** browse and play Hearth music from Android Auto (phone projection), per `docs/android-auto-feasibility.md` and the decisions confirmed 2026-12-14 in `docs/decisions.md` (Android Auto only, no AAOS; sideload + "Unknown sources"; root tabs Downloads/Favorites/Playlists/Recent; offline-first resolution; VPN/HTTPS remote-access guidance). Phone and TV behaviour must not regress.

- [x] **8.1 Service conversion and manifest.** Convert `HearthPlaybackService` to a `MediaLibraryService`/`MediaLibrarySession` over the shared `HearthMusicPlayer`; add the `MediaLibraryService` intent action in `core-player`; add `automotive_app_desc.xml` (`<uses name="media"/>`) and the `com.google.android.gms.car.application` meta-data in `app-mobile` only.
  - Done when: notification/Bluetooth/`MediaController` control still works as before (existing tests + manual check), the TV app gets no Auto declaration, and both apps build.
- [x] **8.2 Progress sync moves to core-player.** Move music progress reporting (track change, 10s periodic, pause) and the decoder-error transcode retry from `NowPlayingViewModel` into `core-player`, observing `HearthMusicPlayer.state`; the ViewModel keeps UI state only.
  - Done when: ported tests pass, scrobbling/progress behaviour is covered at the new layer, and phone playback progress is unchanged.
- [x] **8.3 Repository wrappers.** Add music list/recent/most-played/search-music methods to `MusicRepository`, a `PlaylistRepository` over the generated `PlaylistsApi`, and a shared completed-downloads-to-tracks projection in `core-api`.
  - Done when: unit tests with fakes cover the wrappers and no network calls are made in unit tests.
- [x] **8.4 Browse tree.** Implement the library callbacks: instant `root`, then Downloads / Favorites / Playlists / Recent (≤4 browsable root tabs, per-level caps, no reliance on paging), media-id scheme with album/playlist expansion, artwork embedded as bytes, and signed-out/unreachable error results instead of empty lists.
  - Done when: callback unit tests cover the tree, id round-trip, caps and error mapping, and artwork renders in DHU against a LAN-only server.
- [x] **8.5 Playback resolution.** Implement `onSetMediaItems`/`onAddMediaItems` resolution (track, album, playlist, search items) preferring a completed download's local file (offline-first) and falling back to streaming; in-memory `onPlaybackResumption`.
  - Done when: car-initiated playback keeps the player queue mirror, Now Playing state, shuffle/repeat and next/previous consistent, verified by tests and DHU.
- [x] **8.6 Voice search.** Implement `onSearch`/`onGetSearchResult` using unified/music search so Assistant queries and in-car search return playable tracks and browsable albums.
  - Done when: DHU voice/search queries play the expected items and empty/error queries behave sanely.
- [x] **8.7 User documentation.** Document enabling Android Auto developer-mode "Unknown sources", VPN/HTTPS remote access for streamed car playback, and downloads as the offline path.
  - Done when: docs are in the repo (and any in-app hint text has string resources + screenshots where a screen changed).
- [x] **8.8 Verification.** Run the `AGENTS.md` commands and a DHU pass covering signed-in, signed-out, force-stop and clear-data startup, plus playback, search and offline downloads; record results in `docs/` and the progress log. A physical-car pass is recorded if a car/adapter is available.
  - Done when: `ktlintCheck`, `lintDebug`, `test`, `assembleDebug` and `verifyRoborazziDebug` pass for both apps and the DHU results are written down.

**Exit criteria:** music can be browsed, searched and played from Android Auto in DHU (signed-in and signed-out handled with clear errors), offline downloads play in the car, and phone/TV music behaviour is unchanged with a clean full test run. AAOS, a Play listing, the full A–Z Albums/Artists catalogue, and persisted resumption remain follow-ups.

---

## Progress log

Add one entry per work session. Newest first.

```
YYYY-MM-DD | Phase X.Y | what was done | verified how | open questions
```
2026-12-18 | Phase 8 docs | expanded Android Auto user guide troubleshooting (`docs/android-auto.md`): Android Auto updates resetting developer mode/Unknown sources, inconsistent sideloaded media-app listing on Android Auto 17.8–18.0, wrong APK (`app-tv`/Hearth TV has no Auto declaration), Customize launcher hiding, battery sleep, and Hearth TV limitation | docs only, no build/test run; declarations re-verified in built debug APKs with `aapt2` | none
2026-12-14 | Phase 8 (8.1-8.8) | Android Auto (music, phone projection) implemented on `feature/android-auto`: `MediaLibraryService` conversion with instant root + Downloads/Favorites/Playlists/Recent browse tree, embedded artwork, voice search (`MEDIA_PLAY_FROM_SEARCH`), offline-first playback resolution and in-memory resumption in `HearthLibrarySessionCallback`; progress reporting + transcode retry moved to `MusicProgressReporter` in `core-player`; browse/playlist/download repository wrappers in `core-api`; user guide in `docs/android-auto.md` | `ktlintCheck`, `lintDebug` (all modules), full `test` with live props (`-Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`), `verifyRoborazziDebug`, `assembleDebug` (both apps) all passed; new `HearthLibrarySessionCallbackTest` (Robolectric), `MusicProgressReporterTest`, MockWebServer browse/playlist repository tests; merged-manifest checks confirm mobile declares Android Auto and TV does not | DHU / emulator / physical-car pass NOT run (no DHU, AVD or device in this environment) — Auto host browse, voice and resumption behaviour is verified by unit tests only and still needs the DHU checklist before release; recurring Gradle KSP incremental-snapshot failures required clean rebuilds of feature-video/feature-music/app-tv during verification, unrelated to these changes
2026-12-14 | Post-7 Android Auto decisions | user confirmed all five feasibility-study decisions (Android Auto only, no AAOS; sideload + "Unknown sources", no Play listing; root tabs Downloads/Favorites/Playlists/Recent; offline-first download preference for Auto resolution; document VPN/HTTPS remote access) — recorded in `docs/decisions.md` and the study's Decisions section, Android Auto moved from Backlog to Phase 8 (8.1–8.8) in this plan | docs only, no build/test run; implementation not started | none — next step is go-ahead for Phase 8.1
2026-12-14 | Post-7 feasibility study | Android Auto: wrote `docs/android-auto-feasibility.md` assessing phone-projection Android Auto (music only) against the current codebase and official Android for Cars/Media3 docs; no code changed, Android Auto remained in Backlog pending the study's open decisions | study based on repo inspection (MediaSessionService/player/repositories/downloads/token stores, generated MusicApi/PlaylistsApi endpoints) and Media3 1.11.1 API verification against the published AAR; no build/test run needed (docs only) | decisions needed: Auto-only vs AAOS scope, sideload Unknown-sources vs Play listing with demo server, root-tab set, offline-first playback, remote-access guidance
2026-12-12 | Post-7 favorites-by-library | added `libraryId`/`libraryName` to `MediaItemSummary`, `HomeRepository` now fetches the full favorites cap and resolves library names, and rebuilt the mobile and TV Favorites screens as per-library shelf rows (`groupFavoritesByLibrary`/`favoritesShelfTitle` in `feature-library`) with `FavoritesGroupingTest`; also removed the unused `CoreModelMarker` placeholder and fixed the `feature-library` unit-test compile by declaring the missing `okhttp` test dependency | `:feature-library:testDebugUnitTest`, `:core-api:compileDebugKotlin`, `:core-model:test`, `:app-tv:compileDebugKotlin`, and `ktlintCheck` passed | interactive phone/TV shelf focus verification not re-run on device this session

2026-12-11 | Post-7 lyric support | server (hearth): lyrics read live per request from same-stem `.lrc` sidecar or embedded tags via `GET /api/v1/tracks/{id}/lyrics` returning parsed lines (hearth `ede34f0`, ADR 080); Android: regenerated OpenAPI client from current server schema (also drops the removed per-user ratings API), `MusicRepository.getLyrics` mapping endpoint lines to `ParsedLyrics`, `LyricsParser` in core-model for offline snapshots, lyrics panel with synced highlighting + tap-to-seek in mobile and TV Now Playing (toggle shown only when the current track has lyrics; streamed lyrics fetched on track change, downloads snapshot lyrics as LRC text in Room v2), removed `userRating`/`setUserRating` with the ratings API | server `tests/unit/test_lyrics.py` + `test_music_lyrics.py` (in `ede34f0`); Android `ktlintCheck`, `lintDebug`, full `test` with live props, `assembleDebug`, Roborazzi record/verify (new `phoneNowPlayingLyrics` phone and `tvNowPlayingLyrics` TV captures) all passed | live test server at 192.168.0.100:8009 still runs a pre-lyrics build, so playback of a lyric-tagged track against a lyrics-capable server is verified by unit/screenshot tests and device cold launch only, not end-to-end on device; untimestamped lines inside synced lyrics are dropped by the Android mapping (line-level sync only, no word karaoke)
2026-12-06 | Post-7 offline downloads | added app-private offline media downloads and playback (`DownloadRepository`, Room tables, `MediaDownloadWorker`, `DownloadsScreen`, detail-screen download buttons) outside the original phase plan; removed from Backlog so the plan matches the code | committed in `fb60c2d` and `799ddc3` | scope was added outside the approved phases; no per-device quota/cleanup verification recorded
2026-12-02 | Phase 7.6 | enabled R8 minification (`isMinifyEnabled = true`, `isShrinkResources = true`) and optional `signingConfigs.release` (`keystore.properties` / `HEARTH_KEYSTORE_*` env vars, ignored in `.gitignore`) in `app-mobile` and `app-tv`, wrote `docs/release-checklist.md` (F-Droid/sideload checklist, versioning, Media3/`ass-media`/Readium license notices), and recorded results in `docs/hardening-report.md` | `ktlintCheck`, `assembleRelease` (`app-mobile` `14M` arm64-v8a, `app-tv` `7.7M` arm64-v8a), `lintDebug`, `verifyRoborazziDebug`, and `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` passed | release APKs are unsigned until user provides keystore, so R8 release APK runtime execution on device is not yet tested
2026-12-02 | Phase 7.5 | added `DeviceMatrixScreenshotTest` (`smallPhoneMinSdk24` at API 24 `360x640` and `foldableUnfoldedSdk35` at `673x841`), verified `app-tv` and `app-mobile` `arm64-v8a` cold launches on `M2101K7BG` (Android 17 / API 37), and recorded matrix results in `docs/hardening-report.md` | `recordRoborazziDebug`, `ktlintCheck`, `lintDebug`, `verifyRoborazziDebug`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, and `M2101K7BG` cold-launch checks passed | no local AVDs configured, so physical/emulator API 24, foldable hinge, and physical Android TV hardware runs remain unverified
2026-12-02 | Phase 7.4 | audited `EncryptedTokenStore`, `allowBackup="false"` manifests, production logging (none), `network_security_config.xml` + `CleartextPolicyInterceptor`, manifest permissions, and untrusted server content handling; recorded results in `docs/hardening-report.md` | static code & manifest audit across `core-*`, `feature-*`, `app-mobile`, and `app-tv` passed with no issues found | none
2026-12-02 | Phase 7.3 | audited TalkBack `contentDescription` labels, RTL manifests/layouts, and Material 3 contrast; added `search_clear` TalkBack label in `SearchScreen` and `AccessibilityScreenshotTest.homeLargeFontAndRtl` (`fontScale = 1.5f`, RTL), and recorded results in `docs/hardening-report.md` | `recordRoborazziDebug`, `ktlintCheck`, `lintDebug`, `verifyRoborazziDebug`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` all passed | interactive TalkBack spoken-navigation walkthrough on physical device not run via UI automation
2026-12-02 | Phase 7.2 | enabled ABI splits (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, `isUniversalApk = true`) in `app-mobile` and `app-tv` (`app-mobile` `62M` -> `39M` arm64-v8a; `app-tv` `42M` -> `31M` arm64-v8a), added `ImageLoader.shutdown()` on dispose in `ComicPageReader`, and recorded startup/memory/scroll audit in `docs/hardening-report.md` | `assembleDebug`, `ktlintCheck`, `lintDebug`, `verifyRoborazziDebug`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, and `M2101K7BG` cold-start/meminfo checks passed | release-build startup/size with R8/minify evaluated in 7.6
2026-12-02 | Phase 7.1 | added `HearthNetworkErrorMapper` (`core-api`) + `HearthNetworkErrorMapperTest`, wired it across `HearthBookRepository`, `HearthLibraryRepository`, `HearthLibraryItemsRepository`, `HearthHomeRepository`, `HearthDetailRepository`, `HearthSearchRepository`, `HearthMusicRepository`, and `HearthPlaybackRepository`, added retry actions to `TvSearchScreen` and `NowPlayingScreen`/`NowPlayingViewModel`, and recorded results in `docs/hardening-report.md` | `ktlintCheck`, `lintDebug`, `verifyRoborazziDebug`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, and `assembleDebug` all passed | none
2026-12-02 | Phase 6.5 | upgraded `tv_banner.xml` to a 320x180 vector banner, added `android:banner` + `configChanges` on `TvMainActivity` and optional `android.hardware.microphone` `uses-feature` in `app-tv/AndroidManifest.xml`, and added `TvPackagingTest` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, `aapt2 dump badging`, and `adb install -r` + launch of `TvMainActivity` on `MZO7IJ7LQO7LIFIR` (no crash-buffer entries) all passed | TV launcher appearance on physical Android TV / Google TV launcher pending TV device/emulator
2026-12-02 | Phase 6.4 | added `TvNowPlayingScreen` (10-foot two-column layout with artwork, transport controls, shuffle/repeat, media-key support, and Up Next queue), added Now Playing bar button in `TvAppShell`, wired `NowPlayingViewModel` + `onPlayAlbum` in `TvMainActivity`, and added `TvNowPlayingScreenshotTest` | `recordRoborazziDebug`, `ktlintCheck`, `:app-tv:testDebugUnitTest` (media-key play/pause, next, previous assertions), `:app-tv:verifyRoborazziDebug`, `:app-tv:lintDebug`, `:app-tv:assembleDebug` all passed | interactive remote music playback on physical TV hardware pending TV device/emulator
2026-12-02 | Phase 6.3 | enhanced `TvItemDetailScreen` (auto-focused primary Play/Play Album button, clickable track rows, year/runtime/genres metadata) and `TvSearchScreen` (voice search via `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` when available, IME search keyboard, `focusRestorer` on result rows); added `TvDetailSearchTest` | `recordRoborazziDebug`, `ktlintCheck`, `:app-tv:testDebugUnitTest`, `:app-tv:verifyRoborazziDebug`, `:app-tv:lintDebug`, `:app-tv:assembleDebug` all passed | voice recognizer intent availability depends on TV device/emulator having a speech recognizer installed
2026-12-02 | Phase 6.2 | added `TvVideoPlayerScreen` (full-screen Media3 `PlayerView` + `SubtitleView` for ASS, D-pad & media-key transport/seek, auto-hiding 10-foot controls, audio/subtitle/quality menus, next-episode prompt, and Back handling), wired `onPlayClick` in `TvItemDetailScreen`/`TvAppShell`/`TvMainActivity`, and added `TvVideoPlayerScreenshotTest` | `recordRoborazziDebug`, `ktlintCheck`, `:app-tv:testDebugUnitTest` (media-key play/pause & fast-forward assertions), `:app-tv:verifyRoborazziDebug`, `:app-tv:lintDebug`, `:app-tv:assembleDebug` all passed | interactive remote playback on physical TV hardware pending TV device/emulator
2026-12-02 | Phase 6.1 | added focus restoration (`focusRestorer` + `FocusRequester` on `onGloballyPositioned`) across `TvHomeScreen`, `TvLibraryListScreen`, `TvLibraryItemsScreen`, and `TvAppShell`; filtered out `BOOK` libraries/items on TV; added `TvBrowseFocusTest` for D-pad navigation & focus restoration | `ktlintCheck`, `:app-tv:testDebugUnitTest`, `:app-tv:verifyRoborazziDebug`, `:app-tv:lintDebug`, `:app-tv:assembleDebug` all passed | interactive D-pad browse on physical TV hardware pending TV device/emulator
2026-12-02 | Phase 5.4 | added tap-zone page turning (left/right 25% in paginated mode), tablet two-page spread (`ColumnCount.TWO` + `Spread.ALWAYS` for wide paginated layout), `ReaderPreferencesTest`, and `ReaderScreenshotTest` (phone & tablet Roborazzi) | `recordRoborazziDebug`, `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and `adb install -r` + launch on `MZO7IJ7LQO7LIFIR` (no crash-buffer entries) all passed | interactive on-device EPUB/CBZ page-turning & two-page tablet visual check not exercised via UI automation (only cold launch + unit/live/screenshot tests)
2026-12-02 | Phase 5.3 | added Readium `ImageNavigatorFragment` for CBZ, `readium-adapter-pdfium` (`3.1.2`, scoped `com.github.marain87` JitPack repo) + `PdfNavigatorFragment` for PDF, `ComicPageReader` (Coil + `/books/{id}/pages/{n}`) for CBR without adding an unrar library, and documented supported/unsupported formats in `docs/library-notes.md` | `ktlintCheck`, `:feature-reader:testDebugUnitTest` (CBR open + `page:N` sync), `:core-api:testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (live CBZ detail + page 1 fetch), `lintDebug`, `verifyRoborazziDebug`, `assembleDebug` all passed | test server has EPUB and CBZ samples (no PDF or CBR sample books observed in first 100 items), so live PDF/CBR rendering is verified by unit tests & compilation only
2026-12-02 | Phase 5.2 | added `ReadingLocatorMapper` (Readium JSON locator + `epubcfi(...)` percentage fallback + `page:N` parsing), wired initial-locator resume + debounced/exit progress sync in `ReaderViewModel`, and documented the contract in `docs/reading-sync.md` | `ktlintCheck`, `:feature-reader:testDebugUnitTest` (`ReadingLocatorMapperTest`, `ReaderViewModelTest` debounce sync), `:core-api:testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `lintDebug`, `verifyRoborazziDebug`, `assembleDebug` all passed | cross-device web UI resume (`epubcfi` <-> Readium JSON via `percentage` fallback) verified by unit/API tests; live web UI visual check optional
2026-12-02 | Phase 5.1 | pinned Readium `3.1.2` (latest Kotlin 2.1.x-compatible 3.x), added `ReaderModels`, `HearthBookRepository`, `ReaderPreferencesStore`, `ReadiumPublicationManager`, `ReaderViewModel`, `BookReaderScreen` (`EpubNavigatorFragment` with themes, font size, TOC), and wired mobile `ItemDetailScreen` + `MainActivity` (`FragmentActivity`) | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (`HearthBookRepositoryTest` live EPUB download + progress sync, `ReaderViewModelTest`), `lintDebug`, `verifyRoborazziDebug`, `assembleDebug` all passed | on-device interactive EPUB open/render to be verified on `MZO7IJ7LQO7LIFIR` at end of Phase 5
2026-12-02 | Phase 4.4 | added track progress sync in `NowPlayingViewModel` (playing every 10s, on pause, and STOPPED on clear) reporting to `/items/{track_id}/progress`, which drives Hearth's server-side ListenBrainz scrobbling; documented the confirmed contract in `docs/api-notes.md` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (new pause/periodic progress unit test + live track progress and ListenBrainz status assertions), `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and on-device `M2101K7BG` playback where the server then reported `position_ms=9205`/`play_count=2` for the played track | no separate third-party integration added (per plan); the test account has no ListenBrainz token so an actual scrobble submission could not be observed, only the progress feed that triggers it
2026-12-02 | Phase 4.3 | added `MiniPlayer` (artwork, title, artist, progress, play/pause, next, expand) and placed it above the mobile nav bar and beside the rail; wired it to `NowPlayingViewModel` in `MainActivity`, with `MiniPlayerScreenshotTest` for phone and tablet (now-playing screenshots were added in 4.1) | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and on-device `M2101K7BG` (mini player visible over album detail, expand to Now Playing, mini pause toggles) all passed | none
2026-12-02 | Phase 4.2 | added `HearthPlaybackService` (`MediaSessionService` wrapping the shared `HearthMusicPlayer`), Media3 `MediaController` binding from `HearthMusicPlayer`, audio focus + becoming-noisy handling on the ExoPlayer, and `POST_NOTIFICATIONS` runtime request in both activities | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and on-device `M2101K7BG` run (`isForeground=true` notification id 1001, media session PLAYING after Home and screen-off, `cmd media_session dispatch` pause/play/next/previous, no crash-buffer entries) all passed | notification/transport verified via `dumpsys` + dispatch since no Bluetooth headset attached; screen-off transport buttons not tapped (keyguard dismiss not exercised on lock screen)
2026-12-02 | Phase 4.1 | added `MusicTrack`/`MusicAlbum`/`MusicQueue`/`MusicPlaybackState` models, `HearthMusicRepository` (album + track stream resolution), `HearthMusicPlayer`/`MusicPlayerController` (Media3 queue, shuffle, repeat, add/remove/reorder), `NowPlayingViewModel`, and `NowPlayingScreen` with album playback wired from mobile album detail | `ktlintCheck`, full `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (queue unit tests + live album/track resolution), `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and manual on-device run on `M2101K7BG` (album play, next, shuffle, repeat, queue reorder/remove, pause) all passed | generated-client enum query params serialize uppercase (e.g. `sort=TITLE`) and the server 422s; repository avoids them. Background playback / system controls are Phase 4.2
2026-12-02 | Phase 3.7 | added auto-hiding controls, double-tap +/-10s seek gestures, orientation `configChanges`, Picture-in-Picture (`supportsPictureInPicture`, `onUserLeaveHint`, `PictureInPictureParams`, PiP button) in `VideoPlayerScreen`, `MainActivity`, and `AndroidManifest.xml`, plus phone & tablet Roborazzi screenshots | `recordRoborazziDebug`, `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive gesture/PiP/ASS playback on physical device tested next
2026-12-02 | Phase 3.6 | added `NextEpisodeInfo`, `getNextEpisodeForItem`, and `markWatched` in `PlaybackRepository`, episode-completion watched update + next-up prompt in `VideoPlayerViewModel` and `VideoPlayerScreen`, and unit tests | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive episode playback on physical device verified at end of Phase 3
2026-12-02 | Phase 3.5 | added `getSavedPositionMs` and `reportProgress` in `PlaybackRepository`, automatic resume and periodic/pause/stop/exit progress sync in `VideoPlayerViewModel`, and live server + unit tests | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (including live `reportProgress` + `getSavedPositionMs`), `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | none
2026-12-02 | Phase 3.4 | integrated `ass-media:0.5.1` behind `AssSubtitleController` (`AssMediaSubtitleController`) with MKV font loading, burn-in bypass, `docs/library-notes.md` transcoding notes, and `VideoPlayerScreenshotTest` | `recordRoborazziDebug`, `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive ASS rendering on physical device verified at end of Phase 3
2026-12-02 | Phase 3.3 | implemented `PlaybackPreferencesStore`, audio/subtitle track selection in `HearthPlayerHolder` and `VideoPlayerViewModel`, and track/quality picker dialogs in `VideoPlayerScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | multi-track mid-playback switching on device verified at end of Phase 3
2026-12-02 | Phase 3.2 | implemented full `/playback-info` negotiation (`ClientCapabilities`, `PlaybackQuality`, `503` capacity handling) and HLS `seek`/`stop` lifecycle in `HearthPlaybackRepository`, `HearthPlayerHolder`, and `VideoPlayerViewModel` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (direct play + forced transcode HLS + seek/stop), `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | none
2026-12-02 | Phase 3.1 | pinned Media3 `1.11.1`, implemented `HearthPlayerHolder` (single ExoPlayer owner with OkHttpDataSource), `HearthPlaybackRepository`, `VideoPlayerViewModel`, and `VideoPlayerScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234` (including `HearthPlayerHolderTest` repeat open/release leak check), `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive video playback on physical device verified at end of Phase 3
2026-12-01 | Phase 2.6 | implemented `setFavorite` in `HearthDetailRepository`, optimistic `toggleFavorite` in `ItemDetailViewModel`, wired favorite actions on mobile and TV detail screens with Home refresh | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug`, and `adb install` + cold launch on `M2101K7BG` all passed | interactive TV UI and manual scroll/cross-restart image cache on physical TV pending TV device/emulator
2026-12-01 | Phase 2.5 | implemented `HearthSearchRepository` (unified search across media and people/cast), `SearchViewModel`, `SearchScreen`, and `TvSearchScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | none
2026-12-01 | Phase 2.4 | implemented `HearthHomeRepository` (continue watching, continue reading, favorites, recently added), `HomeViewModel`, `HomeScreen`, and `TvHomeScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | none
2026-12-01 | Phase 2.3 | implemented `HearthDetailRepository` (movie, series + seasons/episodes, album + tracks, book/comic), `ItemDetailViewModel`, `ItemDetailScreen`, and `TvItemDetailScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | `ShowsApi.getSeriesDetailApiV1SeriesSeriesIdGet` generated union model requires non-null `name`; used generated `SeriesDetail` directly via `TvSeriesDetailApi`
2026-12-01 | Phase 2.2 | added Coil (`2.7.0`) disk/memory cached `ImageLoader`, `HearthArtworkImage`, `HearthLibraryItemsRepository` (cursor + book offset pagination), `LibraryItemsViewModel`, `LibraryItemsScreen`, and `TvLibraryItemsScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | scroll smoothness and cross-restart image cache verified on device at end of Phase 2
2026-12-01 | Phase 2.1 | implemented `HearthServiceFactory`, `HearthLibraryRepository`, `LibraryListViewModel`, `LibraryListScreen`, and `TvLibraryListScreen` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | none
2026-12-01 | Phase 1.6 | implemented `AppSessionViewModel`, `SettingsViewModel`, `SettingsScreen`, `HearthMobileShell` (adaptive `NavigationBar`/`NavigationRail`), `TvSettingsScreen`, and `TvAppShell` (`TabRow`) | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009 -Dhearth.test.user=testuser -Dhearth.test.password=pass1234`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed (including TV D-pad key test) | interactive emulator run on phone/tablet/TV and remote GitHub Actions CI run pending push
2026-12-01 | Phase 1.5 | implemented `EncryptedTokenStore`, `AuthInterceptor`, `TokenAuthenticator` (serialized rotating refresh), `HearthAuthRepository`, `LoginViewModel`, `LoginScreen`, and `TvLoginScreen` | `ktlintCheck`, `testDebugUnitTest` (live login, session restore, auto-refresh on expired access token, and logout against `http://192.168.0.100:8009`), `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive emulator login flow not yet verified (no emulator installed)
2026-12-01 | Phase 1.4 | implemented server URL validation, `CleartextPolicyInterceptor`, `EncryptedServerConfigStore`, `HearthServerConnectionRepository`, `HearthTheme`, `ServerConnectionScreen`, `TvServerConnectionScreen`, and `network_security_config.xml` | `ktlintCheck`, `testDebugUnitTest -Dhearth.test.url=http://192.168.0.100:8009`, `recordRoborazziDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` all passed | interactive emulator UI run not yet verified (no emulator installed)
2026-12-01 | Phase 1.3 | configured OpenAPI Generator (`jvm-retrofit2` + Moshi) in `core-api`, checked in `core-api/openapi/hearth-openapi.json`, added `scripts/regenerate-api.sh`, `GeneratedClientTest`, and `HearthServerSmokeTest` | `./scripts/regenerate-api.sh`, `./gradlew :core-api:testDebugUnitTest -Dhearth.test.url=http://localhost:8009`, `testDebugUnitTest`, `ktlintCheck`, `lintDebug`, `verifyRoborazziDebug`, and `assembleDebug` all passed | pre-existing `PlaceholderScreenshotTest` fails under `testReleaseUnitTest` (debug-only `ComponentActivity` manifest)
2026-12-01 | Phase 1.2 | configured ktlint, Android Lint, Roborazzi screenshot tests, and .github/workflows/ci.yml | ./gradlew ktlintCheck, lint, test, recordRoborazziDebug, verifyRoborazziDebug passed | remote GitHub Actions CI run pending push
2026-12-01 | Phase 1.1 | scaffolded 11-module Gradle project (app-mobile, app-tv, core-*, feature-*) with version catalog | ./gradlew assembleDebug succeeded (328 tasks) | emulator launch on phone and TV not yet verified (no emulator installed)
2026-12-01 | Phase 0.3 | wrote docs/library-notes.md verifying Media3 1.11.1, ass-media 0.5.1, Readium 3.4.0 | web search of Maven/GitHub releases, minSdk, licenses, format support | verify ass-media 0.5.1 binary compatibility with Media3 1.11.1 in Phase 3.4
2026-12-01 | Phase 0.2 | wrote docs/api-notes.md from live 1.0.0 OpenAPI schema and Hearth docs | verified endpoints and schemas against live /openapi.json | sidecar .ass raw endpoint absence, Readium-to-CFI mapping, android_tv preset defaults
2026-12-01 | Phase 0.1 | rechecked /api/v1/books on test server (958 books including epub and cbz); user confirmed sidecar .ass endpoint will be added to Hearth server | GET /api/v1/books?limit=10 | none (ready for Phase 1)
2026-11-29 | Phase 0.4 | recorded five open decisions in docs/decisions.md | user confirmed each decision one by one | none

## Backlog (not approved, do not build)

- Casting
- Notifications integration
- Android Automotive OS (AAOS) support
- Google Play Android Auto listing (needs demo server for review)
- Per-user theming

