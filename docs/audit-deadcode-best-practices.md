# Code Audit: Dead Code and Best Practices (`docs/audit-deadcode-best-practices.md`)

Date: 2026-12-23
Commit audited: `1f382bc` (branch `main`, clean working tree)

Scope: all eleven modules (`app-mobile`, `app-tv`, `core-api`, `core-model`,
`core-player`, `core-ui`, `feature-library`, `feature-music`, `feature-reader`,
`feature-settings`, `feature-video`), their Gradle configuration and the
documents in `docs/`.

This report is read-only. No source files were changed as part of the audit.
Every finding below was verified against the source at the cited lines.
Runtime behaviour (focus handling, coroutine ordering, race symptoms) was
traced from code and was **not** executed on a device or emulator.

---

## 1. Summary

The codebase is in good shape overall:

- No `!!`, `GlobalScope`, `TODO`/`FIXME`, `println`, or credential logging in
  main sources.
- Tokens are stored with AES-256-GCM under an Android Keystore key; session-only
  tokens never touch disk.
- Repositories rethrow `CancellationException` before mapping failures to
  `Result`.
- `compileDebugKotlin`, `lint` (0 errors), `ktlintCheck` and unit tests pass.

The material problems are:

1. A small set of clearly unused declarations, resources, dependencies and
   duplicated code (section 2).
2. Four races caused by Activity-scoped ViewModels launching loads without a
   job or request guard, plus one broken reader table of contents (section 3).
3. The bearer token is attached to requests for any host when the server
   supplies an absolute URL; server-supplied ids are used as file names
   (section 4).
4. User-facing strings are hard-coded in non-UI layers and in several TV
   screens; navigation is a hand-rolled state machine in `MainActivity`
   (section 5).

---

## 2. Dead Code

### 2.1 Unused declarations (safe to delete)

| Declaration | Location | Evidence |
|---|---|---|
| `data class DirectPlayStream`, `PlaybackRepository.getDirectPlayStream`, `SenjyaPlaybackRepository.getDirectPlayStream` | `core-api/src/main/kotlin/com/senjya/android/core/api/PlaybackRepository.kt:40-49, 106-112` | Only test fakes override/call it (`VideoPlayerViewModelTest` ×11, `MusicProgressReporterTest` ×1). No production caller. |
| `SenjyaPlayerHolder.playUrl()`, `play()`, `pause()` | `core-player/src/main/kotlin/com/senjya/android/core/player/SenjyaPlayerHolder.kt:241-266` | `playUrl` is called only from `SenjyaPlayerHolderTest.kt:82`. `play()`/`pause()` have no callers; the UI uses `togglePlayPause()`. |
| `NowPlayingViewModel.addNext()`, `addToEnd()` | `feature-music/src/main/kotlin/com/senjya/android/feature/music/NowPlayingViewModel.kt:237-239` | No screen calls them; only test fakes use `MusicPlayerController.addNext/addToEnd`. |
| `ItemDetailViewModel.deleteOrCancelDownload()`, `retryDownload()` | `feature-library/src/main/kotlin/com/senjya/android/feature/library/ItemDetailViewModel.kt:288-298` | No callers anywhere; the UI uses `DownloadsViewModel::delete` / `::retry`. |
| `private fun FavoritesEmptyState()` | `feature-library/src/main/kotlin/com/senjya/android/feature/library/FavoritesScreen.kt:152-161` | No callers. |
| `SenjyaSpacing.CardItemGap` | `core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaSpacing.kt:12` | No callers. |
| `onAdjustFontSize` parameter chain and `ReaderViewModel.adjustFontSize()` | `feature-reader/.../BookReaderScreen.kt:146, 338, 1041`; `ReaderViewModel.kt:558-560` | The sheet only calls `onFontSizePercentSelected` (line 1114). `adjustFontSize` is called only from `ReaderViewModelTest.kt:85-89`. |
| Dead Activity-level `BackHandler` | `app-tv/.../TvMainActivity.kt:186-197` | Composed before `TvVideoPlayerScreen`'s own `BackHandler` (`TvVideoPlayerScreen.kt:120-126`), which is added later and therefore always wins. |
| `artworkBytesFor()` pass-through | `core-player/.../SenjyaLibrarySessionCallback.kt:1002` | One-line wrapper around `artworkCache.getOrFetch`. |

### 2.2 Unused string resources

| Resource | Module |
|---|---|
| `nav_favorites`, `nav_search` | `app-mobile/src/main/res/values/strings.xml:5,7` (also reported by lint `UnusedResources`) |
| `settings_back` | `feature-settings/src/main/res/values/strings.xml` |
| `home_profile` | `feature-library/src/main/res/values/strings.xml` |
| `music_library_back` | `feature-music/src/main/res/values/strings.xml` |

All other drawable, mipmap, string and plural resources are referenced.

### 2.3 Write-only model fields

These properties are populated from server responses or copied into rows but
are never read by any production code (and in most cases not by tests either):

| Field | Location | Notes |
|---|---|---|
| `MusicTrack.artistId` | `core-model/.../MusicModels.kt:11` | Set by `MusicRepository.toMusicTrack` and `PlaylistRepository.toMusicTrack`. |
| `MusicTrack.discNumber` | `core-model/.../MusicModels.kt:13` | Same. |
| `MusicTrack.sampleRate` | `core-model/.../MusicModels.kt:28` | Same. |
| `AppUpdateInfo.tagName`, `releaseNotes`, `htmlUrl` | `core-api/.../AppUpdateModels.kt:11,13,18` | Parsed from the GitHub release; `tagName` is used as a local during parsing only. |
| `UserSession.userId` | `core-model/.../AuthModels.kt:22` | Assigned from `/auth/me`; never read. |
| `Book.seriesName` | `core-model/.../DetailModels.kt:132` | Assigned by `BookRepository` and `DetailRepository`; never read. |

Either surface these fields (e.g. release notes in the update dialog, artist id
for navigation) or drop them from the models and mappers.

### 2.4 Dead or redundant conditions

| Location | Problem |
|---|---|
| `feature-library/.../ItemDetailScreen.kt:618, 628, 649, 663` | `&& onX != null` is always true: `showRestart`, `showWatched`, `showFavorite`, `showDownload` already fold in the null check. Compiler warning "Condition is always 'true'". |
| `feature-video/.../VideoPlayerScreen.kt:534` | `nextEpisode != null` is always true (same reason). |
| `core-player/.../SenjyaPlayerHolder.kt:405` | `player.trackSelectionParameters ?: return` — the property is non-nullable; the elvis always returns the left operand. |
| `app-tv/.../TvItemDetailScreen.kt:421-423` | Redundant `else` in an exhaustive `when`; unnecessary safe calls at 423 and 444. |
| `core-api/.../ServerUrlValidator.kt:38` | Inside the branch where `indexOf("://") < 0`, `trimmed.contains("://")` is always false. |
| `feature-settings/.../AppSessionViewModel.kt:50` | `else -> AppEntryState.NeedsAuth` is unreachable; `AuthState` has exactly `Loading`, `Unauthenticated`, `Authenticated`. |
| `feature-library/.../ItemDetailViewModel.kt:263` | `is MediaDetail.Series -> Unit` in `downloadDetail()` is unreachable: the screen hides the download button for series (`ItemDetailScreen.kt:562`). |
| `feature-music/.../MusicBrowseViewModel.kt:541-617` | Three `try { … } catch (ce: CancellationException) { throw ce }` blocks around `Result`-returning calls with no other handler (no-ops). |
| `feature-reader/.../ReaderViewModel.kt:235` | `coroutineScope { async { bookRepository.getReadingProgress(bookId) } }` awaited immediately; not parallel, just sequential. |
| `feature-video/.../VideoPlayerViewModel.kt:220-227, 458-466` | "Credits chapter at current position" is implemented three times (`activeCreditsChapter()` at 79, inline in the state collector and in `skipCredits()`). |

### 2.5 Unused Gradle dependencies

Module-level declarations whose packages are never imported in that module
(confirmed by import scan; runtime-only dependencies such as
`kotlinx-coroutines-android`, `media3-exoplayer-hls` and the generated-client
converters are **not** listed because they are needed at runtime without
imports):

| Module | Unused declarations |
|---|---|
| `feature-library`, `feature-video`, `feature-music`, `feature-reader`, `feature-settings` | `androidx.lifecycle:lifecycle-runtime-compose`, `androidx.lifecycle:lifecycle-viewmodel-compose`, `androidx.hilt:hilt-navigation-compose` (3 × 5 = 15 declarations) |
| `core-api` | `androidx.core:core-ktx`, `com.squareup.okhttp3:logging-interceptor` |
| `feature-reader` | `androidx.core:core-ktx` |
| `core-model` | `org.jetbrains.kotlinx:kotlinx-coroutines-core` (module contains no coroutine usage) |
| `app-mobile`, `app-tv` | `androidx.navigation:navigation-compose` (no `NavHost`/navigation usage; `hiltViewModel()` only needs `LocalViewModelStoreOwner`), explicit `androidx.lifecycle:lifecycle-runtime-ktx` (available transitively) |

Every alias in `gradle/libs.versions.toml` is referenced by at least one module.

### 2.6 Duplicated code (consolidation candidates)

| Duplication | Locations |
|---|---|
| `ApkInstaller.kt` and `AppUpdateCheckWorker.kt` are byte-identical between apps (only package name, `AppUpdateVariant` and work name differ) | `app-mobile/.../updates/*.kt` vs `app-tv/.../tv/updates/*.kt` |
| Release signing + `android {}` configuration (~80 identical lines) | `app-mobile/build.gradle.kts` vs `app-tv/build.gradle.kts` |
| Authenticated/unauthenticated OkHttp stacks (with different timeouts 15 s vs 10 s) | `core-api/.../SenjyaServiceFactory.kt:98-113` vs `AuthRepository.kt:271-309` |
| "Finished playback / exit player" block (compute `finishedId`, `removeFromContinueWatching`, `releasePlayer`, reset id, refresh) repeated 3× | `app-mobile/.../MainActivity.kt:275-313` (and `app-tv/.../TvMainActivity.kt:176-211`) |
| Offline `DownloadedItem → MusicTrack` mapping (including the `file:/` → `file:///` fix-up) | `app-mobile/.../MainActivity.kt:554-588` duplicates `core-api/.../DownloadRepository.kt:480-507` (`getCompletedMusicTracks` exists for this purpose) |
| Hand-built API paths that the generated client already provides (`StreamApi`, `BooksApi`) | `core-api/.../DownloadRepository.kt:224, 321, 348`; `MusicRepository.kt:576`; `BookRepository.kt:241, 260`; `ImageUrlResolver.kt:25` |
| `isAudioDecoderError` / `isVideoDecoderError` (same cause-chain walk, different class-name substring) | `core-player/.../SenjyaMusicPlayer.kt:542-551` vs `SenjyaPlayerHolder.kt:475-484` |
| Shelf row composables (identical except 2 dp spacing and parameter name) | `app-tv/.../TvHomeScreen.kt:203-283` vs `TvFavoritesScreen.kt:128-211`; a third variant in `TvLibraryItemsScreen.kt:145-184` |
| Dropdown row composables | `app-tv/.../TvSettingsScreen.kt:477-522` vs `TvItemDetailScreen.kt:670-717` |
| `FilterChip(..., leadingIcon = Check)` block repeated 6× | `feature-reader/.../BookReaderScreen.kt:1076, 1138, 1166, 1183, 1216, 1257` |
| Settings switch row repeated 4× (without merged semantics) | `feature-settings/.../SettingsScreen.kt:159-183, 275-298, 324-347, 435-458` |
| Duration formatters ×3 | `feature-music/.../NowPlayingScreen.kt:776` (`formatDuration`), `MusicLibraryScreen.kt:555` (`formatTrackDuration`), `feature-video/.../VideoPlayerScreen.kt:1309` (`formatDurationMs`) |
| `fetchFavorites`/`refresh` implementations | `feature-library/.../HomeViewModel.kt:61-106` vs `LibraryListViewModel.kt:43-88` |
| Music slider progress sections (`ProgressSection` / `InlineProgressSection`) | `feature-music/.../NowPlayingScreen.kt:464-516` |
| `"subtitle • subtitle"` building repeated ~20× | Several screens and `DetailRepository.kt:300-371` |
| `downloadStatus` → button mapping repeated 3× | `feature-library/.../ItemDetailScreen.kt:757-789, 862-894`, `DownloadsScreen.kt:323-374` |
| Cleartext auto-selection helper duplicated | `feature-settings/.../ServerConnectionViewModel.kt:88-98` vs `SettingsViewModel.kt:301-311` |
| `updatedAllowCleartext` logic | same two files |
| `SettingsScreen` 19 nullable callbacks whose null branches are only reachable from the preview | `feature-settings/.../SettingsScreen.kt:49-74`; production caller passes all of them (`SenjyaMobileAppShell.kt:573-597`) |

---

## 3. Bugs and Correctness Risks (traced from code, not run on device)

### 3.1 High

**H1. EPUB/PDF table of contents is a no-op.**
`feature-reader/.../BookReaderScreen.kt`

- `activeNavigator` state: line 184.
- `LaunchedEffect(publication, format, fragmentActivity)` sets
  `navigatorFragment = fragment` and calls `onNavigatorReady(fragment as? Navigator)`
  (line 417).
- The state change re-keys `DisposableEffect(navigatorFragment, preferences.pageTurnMode)`
  (line 420); its `onDispose` calls `onNavigatorReady(null)` (line 457), which
  runs after the announcement and leaves `activeNavigator == null`.
- TOC click handler at line 324 (`activeNavigator?.go(...)`) is therefore a
  silent no-op, and the same happens on every page-turn-mode change.

Fix: remove `onNavigatorReady(null)` from the keyed effect's `onDispose` (or
re-announce the fragment from the new effect) and clear the navigator only when
the host leaves composition.

**H2. Stale load results overwrite newer state.**
All ViewModels are Activity-scoped (`hiltViewModel()` in
`app-mobile/.../MainActivity.kt:171-249`, `app-tv/.../TvMainActivity.kt`).

- `feature-library/.../ItemDetailViewModel.kt:65-92` — `load()` launches into
  `viewModelScope` with no `Job` and no `lastItemId` check in `onSuccess`.
  Opening A, backing out and opening B while A loads shows A's detail on B.
- `feature-library/.../ItemDetailViewModel.kt:305-321` — `loadEpisodes()` is
  never cancelled and writes `episodes` unconditionally; a slow Season 1
  response can replace Season 2's list. Also the fresh detail always resets
  `selectedSeasonId = firstSeasonId` (line 86).
- `feature-video/.../VideoPlayerViewModel.kt:595` — `resolveAndPlay()` starts
  `viewModelScope.launch { … startResolvedSession }` with no job and no
  `activeItemId == itemId` check; `releasePlayer()` does not cancel it. A slow
  negotiation for the previous item can start it after the user moved on or
  changed quality.
- `feature-music/.../MusicBrowseViewModel.kt:628` — only `applyAlbums()` writes
  `selectedTab = tab`; a late Albums response undoes a tab switch to Songs and
  clears the shared `isLoading`/`errorMessage`. `selectTab()` does not cancel
  in-flight loads.

Fix: keep a `Job` per loader, cancel it before relaunching, and ignore results
unless the requested id/tab still matches. Prefer per-destination ViewModel
scopes (see 5.1).

### 3.2 Medium

**M1. Lazy-list key bugs in the queues.**
- `feature-music/.../NowPlayingScreen.kt:279` — `itemsIndexed(queue.items, key = { _, track -> track.id })`.
  `MusicQueue.addNext`/`addToEnd` (`core-model/.../MusicModels.kt:66-78`) do not
  dedupe, and Android Auto can call `addToEnd`
  (`core-player/.../SenjyaLibrarySessionCallback.kt:217`). Duplicate ids throw
  "Key was already used". Fix: key by `"$index:$id"` or dedupe in `MusicQueue`.
- `app-tv/.../TvNowPlayingScreen.kt:361` — `itemsIndexed(playback.queue.items)`
  without `key`; callbacks pass the index, so after a move/remove the focused
  row's buttons act on a different track. Fix: key by track identity.

**M2. Failed lyrics request is cached as "no lyrics".**
`feature-music/.../NowPlayingViewModel.kt:214-231` — `getLyrics(...).getOrNull()`
yields null on network failure and the null is stored in `fetchedLyrics`;
`if (track.id in fetchedLyrics.value) return` then blocks retries for the life
of the Activity-scoped ViewModel. Fix: cache only successful lookups.

**M3. Seek gestures issue a seek per frame.**
- `feature-music/.../NowPlayingScreen.kt:474, 506` — `onValueChange = { onSeekTo(it.toLong()) }`.
- `feature-video/.../VideoPlayerScreen.kt:662-668` — same pattern for the video
  slider.
- For HLS/transcode each seek is a server round trip
  (`core-player/.../SenjyaPlayerHolder.kt:279-288`) and seeks are not
  serialised; last response wins, not last requested position.

Fix: track drag state locally and call `onSeekTo` from `onValueChangeFinished`.

**M4. Music progress reports misstate playback state.**
`core-player/.../MusicProgressReporter.kt:79-83, 100-105`
- A newly current track is always reported as
  `reportProgress(track, 0L, PLAYING)` regardless of `playback.isPlaying`.
- `!playback.isPlaying && wasPlaying` sends `PAUSED` on every rebuffer because
  `isPlaying` mirrors `onIsPlayingChanged`.
Fix: derive state from `playback.isPlaying` at track change and report `PAUSED`
only when `playWhenReady` becomes false.

**M5. Video playback ignores audio focus and app lifecycle.**
- `core-player/.../SenjyaPlayerHolder.kt:73-76` builds the video `ExoPlayer`
  without `setAudioAttributes(..., handleAudioFocus = true)` or
  `setHandleAudioBecomingNoisy(true)`, unlike `SenjyaMusicPlayer.kt:230-241`.
  Music and video can play at the same time.
- No `ON_PAUSE`/`ON_STOP` lifecycle observer exists anywhere in the repo
  (grep across `app-*`, `feature-video`, `core-player`). Leaving the app while
  a video plays keeps audio playing (on phones only when PiP is unavailable;
  on TV always).

Fix: use the same audio attributes/focus handling as the music player, pause
the music controller when a video session starts, and pause the video on
`ON_STOP` when not in PiP.

**M6. Long-lived work is not cancelled.**
- `core-player/.../SenjyaPlayerHolder.kt:205-210, 283-287` — font loading and
  the HLS seek are launched into the holder's scope without storing the jobs;
  neither `playSession()` nor `release()` cancels them. A font load completing
  after `release()` can call `addFont` on a released handler.
- `feature-video/.../VideoPlayerViewModel.kt:524` — `onCleared()` launches the
  final report with a fresh `CoroutineScope(SupervisorJob() + Dispatchers.IO)`
  and no exception handler; the unguarded Room calls in
  `reportProgressSnapshot` (557-581) can crash on exit. `releasePlayer()` uses
  a different mechanism (`launch(NonCancellable)`, lines 331/499).
- `feature-reader/.../ReaderViewModel.kt:89, 590-613` — `syncScope` is never
  cancelled; its final progress flush calls the completion callback
  (`homeVm.refresh()`) on an IO thread and has no exception handler.
- `core-api/.../AuthRepository.kt:89-95` — process-wide collection scope in
  `init` (acceptable for a singleton, but undocumented as such).

**M7. Navigation state after process death points at empty ViewModels.**
`app-mobile/.../MainActivity.kt:253-258` and
`app-tv/.../TvMainActivity.kt:169-172` save `selectedItemId`, `playingItemId`,
`readingBookId`, `showNowPlaying` etc. with `rememberSaveable`, but the
Activity-scoped ViewModels start empty after process death. Restoring
`selectedItemId` shows a blank detail screen (`detail == null`,
`isLoading == false`, `errorMessage == null` falls through every branch of
`feature-library/.../ItemDetailScreen.kt:123-131`), and a restored
`playingItemId` opens a player with no media.

Fix: reset these flags when `entryState` leaves `Ready`/on first composition
when the owning ViewModel has no state, or re-run `load()`/`openItem()` on
restore.

**M8. TV focus handling gaps.**
- `app-tv/.../TvVideoPlayerScreen.kt:136-140` — focus is restored only when
  `controlsVisible` changes; closing the menu (`activeMenu = null`), showing
  the error card, or skip/next-episode buttons appearing leaves focus on a
  disposed node.
- `app-tv/.../TvAppShell.kt:134-151` — L1/R1/X switch `selectedDestination`
  without requesting focus (ButtonSelect at 173 does).
- `app-tv/.../TvVideoPlayerScreen.kt:741-748` — the menu overlay is not a focus
  group, so D-pad focus can move to dimmed controls underneath.
- `app-tv/.../TvItemDetailScreen.kt:318-320` — `LaunchedEffect(detail.id)`
  requests focus on the Play button before Series episodes arrive (button exists
  only inside `uiState.episodes.firstOrNull()?.let`, line 369-374); the request
  throws, is swallowed by `runCatching`, and never re-runs.
- `app-tv/.../TvNowPlayingScreen.kt:340-350` — pressing ButtonY swaps the queue
  for `LyricsView(onSeekToLine = null)`, which has no focusable content, so the
  media-key shortcuts on the Row stop receiving events.

**M9. Errors swallowed with no user feedback.**
- `feature-library/.../ItemDetailViewModel.kt:241-285` — `enqueueVideoDownload`,
  `enqueueAlbumDownload`, `enqueueBookDownload` return `Result` but
  `downloadDetail()` and `downloadEpisode()` discard it; a failed download start
  looks like a button that does nothing.
- `feature-library/.../ItemDetailViewModel.kt:317-319` — episode load failure
  only clears `isLoadingEpisodes`; the Episodes section stays empty with no
  retry.
- `feature-library/.../LibraryItemsViewModel.kt:152-159` —
  `LibraryItemsScreen.kt:85` shows `errorMessage` only when there is no
  content, so a failed "load more" stalls pagination silently; the error is also
  never cleared by a later successful page.
- `feature-music/.../NowPlayingViewModel.kt:179-189` — failed favorite toggle
  silently flips the icon back.
- `feature-music/.../MusicBrowseViewModel.kt:356-358` — fallback artist track
  lookup has no `onFailure`; reports "No downloadable tracks found." instead.
- `feature-music/.../MusicBrowseViewModel.kt:393` — `firstError` collects only
  the first failure of a bulk download.
- `feature-reader/.../ReadiumPublicationManager.kt:88` — `positions()` failure
  returns an empty list, so the book silently reopens at the start.
- `feature-reader/.../ReaderViewModel.kt:377` — CBZ prefetch result ignored.

**M10. Download UI work on every database write.**
`feature-library/.../DownloadsViewModel.kt:72-73` calls
`downloadRepository.totalBytesUsed()`, which walks the whole downloads tree
(`core-api/.../DownloadRepository.kt:417-421`), on every emission of
`observeAllDownloads()`. The download worker writes progress every 500 ms
(`app-mobile/.../MediaDownloadWorker.kt:343`), so the tree walk runs about twice
a second during downloads. Fix: sum stored rows or recompute only when the set
of items changes.

### 3.3 Low

| Item | Location |
|---|---|
| `ServerConnectionScreen` decides which field has the cleartext error by re-parsing raw input (`startsWith("http://")`), inconsistent with `ServerUrlValidator`; scheme-less local addresses never set `isError` | `feature-settings/.../ServerConnectionScreen.kt:69-80` |
| `TvSearchScreen` shows the "Search" title string as the loading state; placeholder mentions books on TV | `app-tv/.../TvSearchScreen.kt:128-132, 103, 124` |
| `NowPlayingViewModel.playAlbum` keeps no job and does not check `lastAlbumId` on success | `feature-music/.../NowPlayingViewModel.kt:109-135` |
| `playAll(shuffle, onPlaybackStarted)` calls a navigation callback from a coroutine after resolving up to 50 albums | `feature-music/.../MusicBrowseViewModel.kt:240-274` |
| Home/LibraryList `refresh()` share one implementation and cancel nothing | `feature-library/.../HomeViewModel.kt:61-106`, `LibraryListViewModel.kt:43-88` |
| `mergeDiscoveredSubtitles` ignores `subtitleMode` (selects first track when no preferred language) | `feature-video/.../VideoPlayerViewModel.kt:247-253, 735-754` |
| `selectAudioTrack` updates the selection even when the holder only cleared preferred languages (track has no language) | `feature-video/.../VideoPlayerViewModel.kt:378-394` |
| `find` credits chapter duplicated (see 2.4) | `feature-video/.../VideoPlayerViewModel.kt` |
| Brightness swipe starts from 0.5 instead of current system brightness | `feature-video/.../VideoPlayerScreen.kt:149-152, 334-350` |
| `playerProvider()` (which may create an ExoPlayer) is called from `AndroidView.factory`/`update` in composition | `feature-video/.../VideoPlayerScreen.kt:402, 407`; `core-player/.../SenjyaPlayerHolder.kt:171-179` |
| `NowPlayingScreen` error state replaces the player UI (no transport controls) for a failed album load | `feature-music/.../NowPlayingScreen.kt:181-204` |
| `is Streamed comic` TOC rebuilt in composition (one `stringResource` per page), synthetic `page:N` href parsed back in click handler | `feature-reader/.../BookReaderScreen.kt:294-308, 314-318` |
| `cbzCacheKey` has no file-version component; stale page images after a CBZ is replaced on the server | `feature-reader/.../CbzArchiveReader.kt:92`; `core-api/.../BookRepository.kt:108-113` |
| `SettingsViewModel` constructor has defaults for 4 dependencies (`InMemory*`, `NoOp*`) that are dead under Hilt and would silently disable features if a binding were missed | `feature-settings/.../SettingsViewModel.kt:77-83` |
| `lastFocusedItemId` restore logic re-arms on every D-pad move | `app-tv/.../TvHomeScreen.kt:212, 226-240` (same in `TvFavoritesScreen.kt:137`, `TvLibraryListScreen.kt:101`, `TvLibraryItemsScreen.kt:109-111`) |
| `PlaybackQuality.displayLabel()` shows enum names on TV while mobile uses `player_quality_*` strings | `app-tv/.../TvVideoPlayerScreen.kt:969-973` |
| `File(path).exists()` in composition per download card | `feature-library/.../DownloadsScreen.kt:270-279` |
| `FavoritesScreen` doc comment says library-less favorites form a trailing shelf, but `groupBy` keeps first-appearance order | `feature-library/.../FavoritesScreen.kt:40-44` |
| `AssistChip(onClick = {}, ...)` genre chips are clickable but do nothing | `feature-library/.../ItemDetailScreen.kt:742` |
| Album tracks composed in a single `item { Column { forEach } }` (no lazy loading, no keys) | `feature-library/.../ItemDetailScreen.kt:321-349` |
| Toast/error strings: `"Could not queue downloads."`, `"This album has no playable tracks."`, `"Could not load album."`, `"No playable tracks found."`, `"Unsupported book format: …"`, `"Queued N tracks for download."`, `"Failed to check updates"` | See section 4.4 |
| `setForeground` unguarded in download worker (can throw `ForegroundServiceStartNotAllowedException` on API 31+) | `app-mobile/.../MediaDownloadWorker.kt:64` |
| Notification id from `itemId.hashCode()` (collides across downloads) | `app-mobile/.../MediaDownloadWorker.kt:62` |
| `installUpdateApk` returns silently when file missing; `startActivity` without `resolveActivity` | `app-mobile/.../updates/ApkInstaller.kt:16, 23, 31` |
| `MediaDownloadWorker` blocking `execute()` in `downloadSubtitles`/`downloadArtwork` inside `suspend` function on `Dispatchers.Default` | `app-mobile/.../MediaDownloadWorker.kt:244, 264` |
| `SenjyaMusicPlayer.release()` name contradicts behaviour (keeps player alive) and stale KDoc | `core-player/.../SenjyaMusicPlayer.kt:49-51, 356-368` |
| `MusicProgressReporter` reports are sent through unordered `scope.launch` calls | `core-player/.../MusicProgressReporter.kt:93-95, 161-167` |
| `AutoArtworkCache.getOrFetch` swallows `CancellationException` inside `withContext` | `core-player/.../AutoArtworkCache.kt:70` |
| `SenjyaLibrarySessionCallback.childrenResult`/`itemResult` catch `Exception` including `CancellationException` | `core-player/.../SenjyaLibrarySessionCallback.kt:422, 567` |
| `AssSubtitleController.loadFonts` marks a font as loaded before downloading; no size cap | `core-player/.../AssSubtitleController.kt:176-187` |
| Bare track ids collide with Android Auto node names (`downloads`, `favorites`, …) | `core-player/.../SenjyaLibrarySessionCallback.kt:260-272`; `SenjyaMusicPlayer.kt:511` |
| `TvSettingsScreen` borrows `settings_updates_on/off` for the cleartext switch | `app-tv/.../TvSettingsScreen.kt:164-171` |
| `TvServerConnectionScreen`/`TvLoginScreen`/`TvAppShell` use differing overscan insets (16/27/32/48 dp) | `app-tv/.../TvAppShell.kt:130`, `TvLoginScreen.kt:49`, `TvServerConnectionScreen.kt:61`, `TvVideoPlayerScreen.kt:500`, `TvNowPlayingScreen.kt:95` |
| Small 10-foot labels/cards on TV (120–128 dp posters, `bodySmall`) | `app-tv/.../TvHomeScreen.kt:224, 265-272` and others |

---

## 4. Security and Untrusted Input

### 4.1 High: bearer token sent to arbitrary hosts

- `core-api/.../AuthInterceptor.kt:15-23` attaches `Authorization: Bearer <token>`
  to every request that is not on the public-path list and has no header yet,
  regardless of destination host.
- `core-api/.../ImageUrlResolver.kt:36-39` and
  `core-api/.../PlaybackRepository.kt:552-560` pass any absolute `http(s)://`
  URL from the server through unchanged.
- The authenticated client is used for API calls, Coil image loading
  (`core-api/.../ImageUrlResolver.kt:67`), Media3 data sources
  (`core-player/.../SenjyaPlayerHolder.kt:60`,
  `SenjyaPlaybackService.kt:59`), artwork, subtitles and fonts
  (`core-player/.../AutoArtworkCache.kt:64-67`,
  `AssSubtitleController.kt:173-179`, `SenjyaMusicPlayer.kt:224-232`).

A hostile or compromised server (or an on-path attacker on an opted-in
cleartext LAN server) can name `https://attacker.example/x` as artwork, font,
subtitle or stream URL and receive the user's access token.

Fix: in `AuthInterceptor`, attach the token only when the request origin matches
the configured primary/local server origin. Optionally reject absolute URLs to
foreign hosts for artwork/subtitle/font/stream fields.

### 4.2 Medium: server-supplied ids used as path segments

Locations:
- `core-api/.../DownloadRepository.kt:130` (`subtitles/${sub.id}.$ext`),
  `:226` (`videos/$itemId`), `:227` (`${session.fileId}.bin`),
  `:277` (`${track.id}.audio`), `:347` (`${book.id}.$normalizedFormat`)
- `app-mobile/.../MediaDownloadWorker.kt:261` (`$itemId.jpg`),
  `:284` (same)
- `core-player/.../SenjyaMusicPlayer.kt:465` (`$trackId.jpg`)
- `feature-reader/.../ReadiumPublicationManager.kt:75` (`$bookId.$format`)

An id containing `/` or `..` escapes the intended subdirectory within the app
sandbox; `deleteLocalFilesFor()` (`DownloadRepository.kt:579`) then calls
`deleteRecursively()` on the parent directory, and `BookRepository.kt:127` calls
`mkdirs()` on the resolved parent. `AppUpdateRepository.kt:112-115` and
`sanitizeApkFileName` (203-209) already implement the safe pattern.

Fix: sanitize each id (`[A-Za-z0-9._-]+` or a hash) and verify the canonical
path stays under the expected root.

### 4.3 Medium: exported media service accepts all controllers

- `core-player/.../SenjyaLibrarySessionCallback.kt` never overrides
  `onConnect`/`onConnectAsync`; Media3's default accepts every controller.
- `core-player/src/main/AndroidManifest.xml:9-22` and
  `app-mobile/src/main/AndroidManifest.xml:26-35` declare the service
  `android:exported="true"` with `MediaLibraryService`/`MediaBrowserService`
  intent filters. `SenjyaPlaybackService.onGetSession` (lines 67-68) returns the
  session unconditionally.

Any installed app can browse the library, read metadata and control playback.

Fix: override `onConnect` to accept only `controllerInfo.isTrusted` (system,
Android Auto, own package) and reject the rest.

### 4.4 Medium: APK update integrity

- `app-mobile/.../updates/ApkInstaller.kt:11-32` and its TV twin launch the
  installer for whatever file is at `apkPath` without checking the APK's
  package name or signer via `PackageManager.getPackageArchiveInfo`. Android
  enforces same-signer for updating an existing package, but an APK with a
  different package from a compromised release would install as a new app.
- `core-api/.../AppUpdateRepository.kt:110, 168-180` — if
  `SHA256SUMS.txt` is absent, cannot be fetched, or has no matching line, the
  checksum check is skipped silently (fail-open).
- Positive: hard-coded GitHub API URL, HTTPS host allow-list
  (`ALLOWED_HOSTS`), sanitized filename, app-private `cacheDir/updates`,
  FileProvider scoped to `updates/`, `allowBackup="false"`.

Fix: require a checksum when the info carries a checksum URL, fail closed on
fetch/parse errors, and verify package name (and signer) before prompting
install.

### 4.5 Low: unbounded downloads and caches

| Item | Location |
|---|---|
| Artwork body read whole with no size cap | `core-player/.../AutoArtworkCache.kt:65-66, 92` |
| Font body read whole with no size cap | `core-player/.../AssSubtitleController.kt:179-181` |
| CBZ entries: `readBytes()` with no decompressed-size guard | `feature-reader/.../CbzArchiveReader.kt:132-136, 160` |
| `searchResults` map never evicted; shared across controllers | `core-player/.../SenjyaLibrarySessionCallback.kt:100, 132, 145` |
| `cacheDir/embedded_artwork/` never pruned | `core-player/.../SenjyaMusicPlayer.kt:465-472` |
| `TotalBytesUsed` walks the whole downloads directory on every DB emission (also a perf issue, see M10) | `core-api/.../DownloadRepository.kt:417-421` |

### 4.6 Low: cleartext configuration

Both apps set `<base-config cleartextTrafficPermitted="true">` in
`res/xml/network_security_config.xml` and rely on
`CleartextPolicyInterceptor` (`core-api/.../CleartextPolicyInterceptor.kt`) to
restrict cleartext to explicitly opted-in hosts. This is documented in the XML
comment and is currently effective because every OkHttp/Coil/Media3/font/update
client goes through the interceptor (the update client only talks to HTTPS
GitHub hosts). Keep this invariant when adding new clients.

---

## 5. Best Practices

### 5.1 Architecture and state

- **Navigation is a hand-rolled state machine in the Activity composable.**
  `app-mobile/.../MainActivity.kt:147-653` is one `setContent` block of about
  500 lines that creates 13 Activity-scoped ViewModels eagerly (all live for the
  whole process) and holds navigation as 7 `rememberSaveable` flags.
  `app-tv/.../TvMainActivity.kt` repeats the pattern (11 `hiltViewModel()`).
  Consequences: no per-screen ViewModel cleanup, memory held for all screens,
  and process-death inconsistency (M7).
- **`SenjyaMobileAppShell` takes ~68 parameters** (lines 78-147) and
  `MobileDestinationContent` is invoked twice (rail and bottom-bar layouts) with
  the same argument list copied (lines 219-297 and 328+).
- **Business logic in composables** (violates AGENTS.md):
  - `MainActivity.kt:471-490` decides which Continue shelf to prune per media
    type; `:445` decides `browseByFolder = library.type == LibraryType.BOOK`;
    `:554-588` builds offline `MusicTrack`s (duplicating
    `DownloadRepository.getCompletedMusicTracks`).
  - `feature-library/.../ItemDetailScreen.kt:664-697` computes album download
    status/progress in composition.
  - `feature-settings/.../ServerConnectionScreen.kt:69-80` re-parses URL input
    to decide which field is in error.
- **Long composables/functions.** `VideoPlayerScreen` (~810 lines),
  `ItemDetailScreen` + `DetailActionButtons` (~500 lines), `TvItemDetailScreen`
  (743), `TvVideoPlayerScreen` (998), `TvMainActivity.onCreate` (~280 lines of
  wiring), `ReaderSettingsSheet` (~245 lines), `MusicBrowseViewModel.downloadAll`
  (~138 lines).
- **Unused/nullable callback parameters** create dead branches and no-op
  buttons: `SettingsScreen` 19 nullable callbacks; `NowPlayingScreen` default
  no-op `onTrackClick`, `onRetryClick`, `onToggleLyrics`, `onToggleFavorite`,
  `onDownloadAllClick` (`NowPlayingScreen.kt:94-97`, `MusicLibraryScreen.kt:75`).

### 5.2 User-facing strings outside string resources

AGENTS.md requires all user-facing strings to be in string resources. Current
violations:

- `core-api/.../SenjyaNetworkErrorMapper.kt:15-21, 43` — English `const val`
  messages returned as error text and interpolated into `*_error_format`
  resources.
- `core-model/.../PlaybackModels.kt:55-66` — `displayLabel()` fallbacks
  `"Track N"`, `"Subtitle"`, `"ch"`.
- ViewModel literals:
  - `"Unknown error"` fallbacks in `HomeViewModel.kt:93`,
    `LibraryListViewModel.kt:75`, `ItemDetailViewModel.kt:99`,
    `LibraryItemsViewModel.kt:156, 202, 244`, `SearchViewModel.kt:97`,
    `MusicBrowseViewModel.kt:686`, `ReaderViewModel.kt`.
  - `MusicBrowseViewModel.kt:269, 393, 408` (`"Could not start playback."`,
    `"Could not queue downloads."`), `:398` (`"No downloadable tracks found."`).
  - `NowPlayingViewModel.kt:123, 131` (`"This album has no playable tracks."`,
    `"Could not load album."`).
  - `SettingsViewModel.kt:200, 223` (`"Failed to check updates"`).
  - `ReaderViewModel.kt:136, 246, 275, 337, 351` (`"No playable tracks found."`,
    `"Queued N tracks for download."`, `"Unsupported book format: …"`).
  - `core-api/.../AuthRepository.kt:171, 176, 199, 219` and
    `DownloadRepository.kt:215, 309, 202, 307`.
  - `feature-video/.../VideoPlayerViewModel.kt:648`
    (`"Server transcoding is busy. Retry in Ns."`).
- Raw exception messages rendered: `BookReaderScreen.kt:787`,
  `NowPlayingScreen.kt:195`, `MusicLibraryScreen.kt:178-198`,
  `SettingsScreen.kt:550`, `DownloadsScreen.kt:328` (`item.errorMessage` from
  `MediaDownloadWorker.kt:105, 114`).
- TV literals: `TvItemDetailScreen.kt:132, 273, 370, 529`,
  `TvVideoPlayerScreen.kt:969-973, 676`, `TvSettingsScreen.kt:172, 404`
  (`"N seasons"`, `"Nm"`, `"Title - E1 title"`, `"Track N (codec)"`, quality
  enum names).
- Mobile literals: `VideoPlayerScreen.kt:388, 392, 556, 829-830, 951, 967-968,
  980, 987` (`"-10s"`, `"+10s"`, `"S…E… • "`, `"ch"`, `" fps"`, `" kbps"`,
  `"WxH"`); `ItemDetailScreen.kt:175, 199, 301, 335, 341, 499, 505, 515, 810`.
- `feature-settings/.../SettingsScreen.kt:642-654` `PLAYBACK_LANGUAGE_CODES`
  hard-codes English names; TV duplicates the mapping
  (`TvSettingsScreen.kt:458`).
- `AudioTrackOption.displayLabel` / `SubtitleTrackOption.displayLabel` are the
  same formatting in a model layer; `formatMediaDisplayTitle` exists in
  core-model but episode-title strings are rebuilt in screens.

Fix pattern: expose typed error/status results from ViewModels and repositories
(as `LoginResultMessage.kt` / `ServerConnectionResultMessage.kt` already do)
and map them with `stringResource` in composables.

### 5.3 Networking and persistence

| Finding | Location |
|---|---|
| A new `OkHttpClient.newBuilder()`, `ApiClient` (Retrofit) and `TokenAuthenticator` are created on every repository call | `core-api/.../SenjyaServiceFactory.kt:89-96` |
| The same client/interceptor stack is duplicated in the auth repository with different timeouts (10 s vs 15 s) | `core-api/.../AuthRepository.kt:271-309` vs `SenjyaServiceFactory.kt:67-113` |
| Persisted tokens are decrypted from the Keystore (3 AES-GCM decrypts + Keystore load) on every API request when `memoryTokens` is null (i.e. after every process start) | `core-api/.../TokenStore.kt:35-45` |
| `deviceName = Build.MODEL` used instead of `DeviceIdentityStore.deviceName` (inconsistent device identity, untruncated) | `core-api/.../DownloadRepository.kt:547`; `feature-reader/.../ReaderViewModel.kt:483, 597` |
| Room DAO providers not `@Singleton` (new DAO per injection) | `core-api/.../CoreApiModule.kt:148, 164` |
| `EncryptedServerConfigStore` decrypts 5 values synchronously in `init` (on whichever thread first injects it, typically main at startup) | `core-api/.../ServerConfigStore.kt:38-40` |
| `SessionExpiryBus` is a `SharedFlow` with no replay; an expiry emitted before the collector starts is dropped (recovery still occurs through `restoreSession()`) | `core-api/.../SenjyaServiceFactory.kt:16-26`; `AuthRepository.kt:89-95` |

### 5.4 Coroutines and concurrency

- `Dispatchers.IO` hard-coded as a field in 15 repositories
  (`AuthRepository.kt:74`, `ServerConnectionRepository.kt:48`,
  `BookRepository.kt:61`, `SearchRepository.kt:30`, `DownloadRepository.kt:163`,
  `UserPreferencesRepository.kt:30`, `HomeRepository.kt:38`,
  `DetailRepository.kt:73`, `PlaybackRepository.kt:104`, `MusicRepository.kt:97`,
  `LibraryRepository.kt:31`, `PlaylistRepository.kt:32`,
  `AppUpdateRepository.kt:56`, `LibraryItemsRepository.kt:62`,
  `DownloadNetworkPolicy.kt:42`) — fine for production, but makes dispatcher
  replacement in tests impossible without real threads.
- `catch (e: Exception)` in suspend code without rethrowing
  `CancellationException`: `SenjyaLibrarySessionCallback.kt:422, 567`,
  `AutoArtworkCache.kt:70`, `SenjyaMusicPlayer.kt:417`,
  `ReadiumPublicationManager.kt:108`, `MediaDownloadWorker.kt:110`,
  `MusicBrowseViewModel.kt:265, 404`, `NowPlayingViewModel.kt:224` (last three
  have explicit CancellationException handling in some paths — verify
  individually).
- `runCatching` in suspend blocks catches `CancellationException`:
  `AutoArtworkCache.kt:70`, `VideoPlayerViewModel.kt:558`,
  `SenjyaMusicPlayer.kt:464`, `ReadiumPublicationManager.kt:88, 135`,
  `BookRepository.kt:138`, `ServerEndpointSelector.kt:48`,
  `MediaDownloadWorker.kt:242, 262, 290`, `CbzArchiveReader.kt:31`,
  `BookFormatSniffer.kt:30, 37`.
- Unmanaged coroutine scopes without exception handlers: see M6.

### 5.5 Compose and performance

| Finding | Location |
|---|---|
| `SubcomposeAsyncImage` used for every artwork cell (Coil recommends `AsyncImage` in lists) | `core-ui/.../SenjyaArtworkImage.kt:37` (22 call sites) |
| Missing `key` in lazy lists | `app-tv/.../TvNowPlayingScreen.kt:361`; `TvVideoPlayerScreen.kt:774, 811, 849`; `feature-music/.../LyricsView.kt:101`; `feature-reader/.../BookReaderScreen.kt:542, 1003` |
| `collectAsState()` (not lifecycle-aware) — single instance | `app-mobile/.../SenjyaMobileAppShell.kt:653` (27 other places use `collectAsStateWithLifecycle`) |
| Recomputing derived values in composition without `remember` | `feature-music/.../LyricsView.kt:50` (`remember(lyrics, positionMs)`); `feature-library/.../FavoritesScreen.kt:109`; `feature-library/.../DownloadsScreen.kt:73-75`; `feature-reader/.../BookReaderScreen.kt:294-308`; `feature-library/.../ItemDetailScreen.kt:664-697` |
| `animateScrollToItem(scrollOffset = -80)` raw pixels | `feature-music/.../LyricsView.kt:55` |
| Auto-hide timer not restarted by control interactions | `feature-video/.../VideoPlayerScreen.kt:171-179` |
| `buildMobilePlaybackInfoRows` is `@Composable` and reads `player.videoSize`/`currentTracks` during composition | `feature-video/.../VideoPlayerScreen.kt:926-1003` |
| `remember` (not `rememberSaveable`) for UI state that resets on unlisted config changes (dark mode, locale, font scale) | `feature-library/.../HomeScreen.kt:68`; `feature-video/.../VideoPlayerScreen.kt:142-154`; `feature-library/.../DownloadsScreen.kt:70-71` |
| `Text` literals: no plain literal `Text("...")` found (good) | — |

### 5.6 Accessibility

- Sign-in / connect / settings error messages are plain `Text` with no
  `liveRegion` semantics and are not tied to their fields via `supportingText`
  (`feature-settings/.../LoginScreen.kt:125-137`,
  `ServerConnectionScreen.kt:143-167`, `SettingsScreen.kt:184-190, 548-553`).
- Settings switch rows are not merged into one TalkBack node (unlike
  `ServerConnectionScreen.kt:117-141` which uses `mergeDescendants = true`)
  (`SettingsScreen.kt:275-298, 324-347, 435-458, 159-183`).
- Tappable lyric lines have ~36 dp touch targets (`LyricsView.kt:63-72`).
- Artwork `contentDescription` duplicates adjacent title text
  (`SenjyaMediaItemCard.kt`, `NowPlayingScreen.kt:322, 375`,
  `MusicLibraryScreen.kt:323, 384, 444`); the queue overflow button announces
  the track title instead of "more options" (`NowPlayingScreen.kt:737`).
- TV overscan insets inconsistent (16/27/32 dp vs 48 dp horizontal); small
  labels (`bodySmall`) and 120–128 dp cards for 10-foot viewing.
- Long-press handling absent in `app-tv`; key handlers only handle `KeyDown`.

---

## 6. Build, Lint, Compiler and Docs

### 6.1 Baseline checks run

| Check | Result |
|---|---|
| `:app-mobile` / `:app-tv` / modules `compileDebugKotlin` (`--rerun`) | Success, 41 warnings |
| `./gradlew lint` | Success, 0 errors, 131 warnings |
| `./gradlew ktlintCheck` | Success |
| `./gradlew testDebugUnitTest :core-model:test` | Success |

### 6.2 Lint warnings (131)

| Issue | Count | Notes |
|---|---|---|
| `UseKtx` | 26 | `SharedPreferences.edit {}`, `String.toUri`, `createBitmap` |
| `ModifierParameter` | 10 | Modifier should be first optional parameter / have default (`SenjyaMobileAppShell.kt:508`, `TvNowPlayingScreen.kt:78`, `TvVideoPlayerScreen.kt:113, 472`, `MiniPlayer.kt:51`, `NowPlayingScreen.kt:98, 528`, `BookReaderScreen.kt:164`, `VideoPlayerScreen.kt:1221`) |
| `IconLauncherShape`, `IconDuplicates`, `MonochromeLauncherIcon` | 20, 10, 4 | Launcher icon hygiene |
| `NewerVersionAvailable`, `GradleDependency`, `AndroidGradlePluginVersion` | 24, 19, 3 | Dependency update notices |
| `OldTargetApi` | 2 | `targetSdk 36` vs latest 37 |
| `UnusedResources` | 2 | `nav_favorites`, `nav_search` (app-mobile) |
| `ExportedService` | 2 | `SenjyaPlaybackService` (see 4.3) |
| `InsecureBaseConfiguration` | 2 | Cleartext base config (see 4.6) |
| `DataExtractionRules` | 2 | `allowBackup="false"` without `dataExtractionRules` |
| `PictureInPictureIssue` | 1 | No `setAutoEnterEnabled` / `setSourceRectHint`; fixed 16:9 aspect (`MainActivity.kt:96-105`) |
| `QueryPermissionsNeeded` | 1 | TV voice-search `RecognizerIntent` lacks `<queries>` (`TvSearchScreen.kt:69`) |
| `InlinedApi` | 1 | `COLOR_FormatYUVP010` (API 33) referenced below minSdk without guard (`DevicePlaybackCapabilities.kt:263`) |
| `ConfigurationScreenWidthHeight` | 1 | `BookReaderScreen.kt:361` |
| `VectorRaster` | 1 | `tv_banner.xml` |

### 6.3 Compiler warnings (41)

- 28 × Readium `ExperimentalReadiumApi` opt-in warnings in
  `feature-reader/.../BookReaderScreen.kt:382-700` — add a file-level
  `@file:OptIn(ExperimentalReadiumApi::class)` (only this file uses the
  navigator API) with a comment to re-audit on Readium upgrades.
- `core-player/.../SenjyaLibrarySessionCallback.kt:148` — overriding deprecated
  member without `@Deprecated`; the two-argument `onPlaybackResumption` is also
  only called from tests (`SenjyaLibrarySessionCallbackTest.kt:457, 466`) and
  can be removed.
- `core-player/.../SenjyaMusicPlayer.kt:503` — deprecated
  `isTypeSupportedOrEmpty`.
- `core-player/.../SenjyaLibrarySessionCallback.kt:1013, 1015` — unchecked
  casts.
- `core-player/.../SenjyaPlayerHolder.kt:405` — elvis always returns left.
- Conditions always true / unnecessary safe calls: see 2.4.

### 6.4 Gradle and supply chain

- `gradle/wrapper/gradle-wrapper.properties` has no `distributionSha256Sum`.
- No `gradle/verification-metadata.xml` (dependency verification).
- `core-model/build.gradle.kts` uses `jvmToolchain(17)` while every other module
  uses `compileOptions { source/targetCompatibility = 17 }` without a toolchain.
- `.gitignore` lists `scripts/install-build-deps.sh`, which does not exist.

### 6.5 Documentation drift

| Document | Problem |
|---|---|
| `docs/release-checklist.md:47` | Lists Readium `3.1.2`; `gradle/libs.versions.toml` has `3.4.0` |
| `docs/library-notes.md` | Same stale Readium/Kotlin version note (`kotlin = "2.4.21"` in catalog) |
| `AGENTS.md` "Open items" | App id/name, min/target SDK, DI framework (Hilt is used), server version and distribution (GitHub Releases only) are already decided in code and `README.md` |

---

## 7. Not Verified

- Runtime symptoms of the TV focus findings (M8), the process-death restore
  (M7) and the reader TOC bug (H1) were traced from Compose/effect ordering and
  code paths only.
- `PlayerGestures.kt:46-64`: whether the second finger landing produces a
  one-off zoom jump depends on Compose's `calculateZoom()` implementation; no
  sources jar was available locally to confirm.
- Whether Media3's `PlayerView` embedded in `AndroidView`
  (`TvVideoPlayerScreen.kt:282-302`) takes D-pad focus was not checked against
  the library.
- Server-side behaviour (e.g. effect of a spurious `PAUSED` report at position
  0) cannot be checked from this repository.
- Instrumented tests (`connectedDebugAndroidTest`) and Roborazzi screenshot
  verification (`verifyRoborazziDebug`) were not run for this audit.

---

## 8. Suggested Remediation Order

1. **Dead code and unused resources/dependencies** (section 2.1, 2.2, 2.5) —
   low risk, mostly deletions plus test-fake cleanup.
2. **Fix H1** (reader TOC) and **4.1** (scope the bearer token to the
   configured server origin) — both small, high impact.
3. **Fix H2** (request guards/jobs in `ItemDetailViewModel`,
   `VideoPlayerViewModel`, `MusicBrowseViewModel`) and the queue key bugs (M1).
4. **Security follow-ups:** server id sanitisation (4.2), `onConnect` on the
   media session (4.3), fail-closed update checksum and package check (4.4).
5. **Correctness/UX:** M2–M7, M9, M10.
6. **Architecture work** (5.1): move navigation state into per-destination
   scopes, extract business logic from composables, consolidate the duplicated
   update/download and HTTP-stack code.
7. **Strings and a11y** (5.2, 5.6); **lint/compiler/docs hygiene** (section 6).

---

## 9. Remediation Status (2026-12-23)

Sections 3, 4, 5 and 6 were addressed in a series of focused commits; section
2 (dead code) was intentionally left untouched as requested.

### Fixed

- **Section 3:** reader table-of-contents navigator announce/cleanup (H1);
  stale-result guards in item detail/episodes, video negotiation and music
  browse tabs (H2); duplicate-safe queue lazy keys on mobile and TV (M1);
  failed lyrics retries (M2); sliders seek on drag end (M3); music progress
  state/order (M4); video audio focus, music hand-off and background pause
  (M5); cancelled seek/font/report scopes with exception safety (M6);
  process-death route restore/reset (M7); TV focus restore/trap fixes (M8);
  download, episode and pagination error surfacing (M9); downloads disk-usage
  recalculation (M10). Most 3.3 low items (bulk-download failures, favorite
  failure message, shared offline track mapper, `file:///` helper,
  `SettingsViewModel` dialog/memo fixes, favorite ordering comment, stale
  KDoc, `file:///` URIs in downloads).
- **Section 4:** bearer token origin scoping (4.1), path-segment sanitisation
  and safe recursive delete (4.2), trusted-controller check on the media
  session (4.3), fail-closed update checksum and APK package verification
  (4.4), bounded payloads and cache eviction (4.5).
- **Section 5:** composable business logic moved into models/ViewModels
  (watched-shelf pruning, offline track mapping, download status/progress,
  folder browsing, connection error fields), shared close helpers, caching of
  tokens/services and singleton DAOs, cancellation rethrows, Coil `AsyncImage`,
  lazy-list keys, lifecycle-aware collection, live-region/merged semantics,
  decorative artwork descriptions, `rememberSaveable` for simple state,
  memoised favorites, KTX replacements.
- **Section 6:** Readium file-level opt-in, deprecated Media3 override and
  track-support call, unchecked casts and always-true condition warnings;
  Readium/Kotlin versions and `AGENTS.md` settings refreshed.

### Remaining / intentionally deferred

- **Section 2 (dead code / duplication):** unused declarations, unused
  dependencies, write-only model fields, and the remaining duplication in 2.6
  (`ApkInstaller` / `AppUpdateCheckWorker` copies and build-script config)
  remain deferred (avoiding unapproved module/build-structure changes).
  Status update (2026-12-27):
  - `settings_back`, `home_profile`, and `music_library_back` are already
    removed from resources; `nav_favorites` and `nav_search` are actively used
    in `TvAppShell.kt`.
  - Consolidated duration formatters into `core-model/.../DurationFormatter.kt`.
  - Consolidated `TvSettingsDropdownRow` / `TvTrackDropdownRow` into
    `TvDropdownRow` and `TvHomeShelfRow` / `TvFavoritesShelfRow` into
    `TvMediaShelfRow` in `app-tv/.../TvFocusSpecs.kt`.
  - Consolidated cleartext auto-selection logic into
    `shouldAutoAllowCleartext` in `feature-settings`.
- **5.1 architecture:** the Activity-level navigation state machine, the
  ~68-parameter `SenjyaMobileShell`, `SettingsScreen`'s nullable callbacks and
  the largest composables were not restructured; only logic extraction and
  duplication removal inside them were done.
- **5.2 strings:** existing user-facing literals in `SenjyaNetworkErrorMapper`,
  ViewModel error fallbacks, `displayLabel()` fallbacks and several TV/player
  format strings are still English literals rather than string resources.
  Migrating them needs typed UI errors/state and is left as a follow-up.
- **5.3/5.4:** dispatchers are still hard-coded `Dispatchers.IO` in the
  repositories, `deviceName` still uses `Build.MODEL`, and a few non-suspend
  `runCatching` blocks remain.
- **5.5/5.6:** reader lyrics scroll offset/touch-target sizing and TV overscan
  insets/card sizes/long-press keys were not changed (visual and product
  decisions that also require re-recording screenshot baselines), the TOC for
  streamed comics is still rebuilt in composition, and the video auto-hide
  timer still restarts only on visibility changes.
- **6.4:** Gradle wrapper checksum pinning and dependency verification metadata
  were not added.
- **Lint:** reduced from 133 to 102 warnings; remaining are dependency/target
  version notices, launcher icon assets, `ModifierParameter` ordering (12),
  exported media service, cleartext base config (intentional, see 4.6),
  `UnusedResources` (dead code, section 2), and two informational items.
- **Not verified on device:** TV focus and lifecycle behaviour, process-death
  restore and race fixes were reasoned from code and covered by unit tests
  where practical; they were not exercised on a device/emulator.

---

## 10. Re-audit (2027-01-01)

Scope: `HEAD 286404e` on `main`, clean working tree. This was a read-only
audit; no source files were changed. Prior findings were re-checked against
current code instead of being copied forward.

Checks run (with `ANDROID_HOME=/home/syafiq/Android/Sdk`):

- `./gradlew lint --console=plain -q` — 0 errors, 34 warnings:
  14 `ModifierParameter`, 8 `NewerVersionAvailable`, 2 each `OldTargetApi`,
  `UnusedAttribute`, `InsecureBaseConfiguration`, `ExportedService`, and 1 each
  `VectorPath`, `VectorRaster`, `PluralsCandidate`
  (`feature-library/.../strings.xml:89`) and
  `ConfigurationScreenWidthHeight` (`BookReaderScreen.kt:427`).
  The older "102 warnings" count in section 9 is stale.
- `./gradlew test ktlintCheck --console=plain -q` — passed (exit 0).
- Static reference scans across `src/main` and `src/test` (excluding
  `build/` and generated code), plus targeted file/diff review.

Not run: `assembleDebug`, `verifyRoborazziDebug`,
`connectedDebugAndroidTest`, or any device/emulator checks.

### 10.1 Current dead code, unused resources and dependency hygiene

| Item | Location | Evidence / action |
|---|---|---|
| Unused spacing constants `Xs`, `Xl`, `Xxl`, `Xxxl`, `MinTouchTarget`, `ScreenHorizontalExpanded` | `core-ui/.../theme/SenjyaSpacing.kt:6,10-13,16` | Zero references across main and test sources. Other constants are used. Delete or consume them. |
| Unused string resources `downloads_section_videos`, `downloads_section_music`, `downloads_section_books` | `feature-library/src/main/res/values/strings.xml:78-80` | No `R.string.*` or `@string/*` references anywhere. |
| `NowPlayingViewModel.dismissActionError()` | `feature-music/.../NowPlayingViewModel.kt:223` | Only called by `NowPlayingViewModelTest.kt:261`; the UI clears errors through state updates instead. Mark `@VisibleForTesting`, test via controller, or remove. |
| `AuthRepository.awaitPendingLogout()` | `core-api/.../AuthRepository.kt:289` | `internal`, only called by `SenjyaAuthRepositoryTest.kt:100,166`. Test seam rather than production API; mark or keep intentionally. |
| Unused catalog aliases `androidx-navigation-compose` and `androidx-lifecycle-viewmodel-compose` | `gradle/libs.versions.toml:41,56` (version `navigationCompose` at `:11`) | No build script references either alias and no source imports `androidx.navigation.*` or `androidx.lifecycle.viewmodel.compose.*`. App modules only use `androidx.hilt.navigation.compose.hiltViewModel`. |
| `okhttp-logging` is required (corrected during remediation) | `core-api/build.gradle.kts:109` (alias `gradle/libs.versions.toml:67`) | Hand-written sources do not reference it, but the generated `ApiClient` imports `okhttp3.logging.HttpLoggingInterceptor` (`core-api/build/generated/openapi/.../ApiClient.kt:9,54`). Keep the dependency. |
| Coil artifact mismatch | `app-mobile/build.gradle.kts:122`, `app-tv/build.gradle.kts:122`, `feature-reader/build.gradle.kts:40` | App modules import only `coil3.ImageLoader` / `SingletonImageLoader` (`SenjyaMobileApp.kt:5-6`, `SenjyaTvApp.kt:5-6`), not `coil3.compose`. `feature-reader` imports `coil3.*` core/network classes and `me.saket.telephoto...ZoomableAsyncImage`, with no `coil3.compose` import. `coil-compose` is already exposed by `core-ui` (`core-ui/build.gradle.kts:34`, `api`). Use the core `libs.coil` artifact for these direct core-API uses, or drop the redundant declarations. |

No unused private production functions were found (all one-reference private
functions are `@Preview` wrappers). Prior section 2.3 write-only model fields
are now resolved: `MusicTrack.artistId` is read in `NowPlayingScreen.kt:457`,
`discNumber` is read in `NowPlayingScreen.kt:454` and
`ItemDetailScreen.kt:468`, `AppUpdateInfo.releaseNotes`/`htmlUrl` are rendered
in `SettingsScreen.kt:675,691` and `AppUpdateDialog.kt:78`, and
`Book.seriesName` is rendered in `ItemDetailScreen.kt:798`.
`MusicTrack.sampleRate`, `AppUpdateInfo.tagName` and `UserSession.userId` are
gone.

### 10.2 Remaining small dead/redundant code

These old section 2.4 items are still present:

- `core-api/.../ServerUrlValidator.kt:38`: `trimmed.contains("://")` is inside
  the branch where `indexOf("://") < 0`, so that check is always false.
- `feature-settings/.../AppSessionViewModel.kt:64`: the final `else` branch is
  unreachable for the sealed `AuthState` hierarchy handled above.
- `feature-reader/.../ReaderViewModel.kt:239`: `coroutineScope { async { ... } }`
  wraps a single call that is immediately awaited; it adds no parallelism or
  structured scope benefit.

### 10.3 Remaining best-practice and architecture debt

- **Activity/state-machine and large parameter surfaces:**
  `MainActivity.kt` still owns the six `rememberSaveable` navigation flags
  (`app-mobile/.../MainActivity.kt:315-321`), the `finishVideo()` block is
  repeated in `MainActivity.kt:450` and `TvMainActivity.kt:312`, and the full
  now-playing/lyrics overlay block is duplicated at
  `MainActivity.kt:554-622` and `:626-680`. `SenjyaMobileShell` has 76
  parameters, 32 of them nullable defaults (`SenjyaMobileAppShell.kt:85`);
  `TvAppShell` has 49 parameters (`TvAppShell.kt:83`).
- **`SettingsScreen` parameter surface:**
  `feature-settings/.../SettingsScreen.kt:66-93` has 22 nullable callback/state
  parameters out of 26; the null checks around lines 401-470 exist to support
  previews/partial callers rather than a real screen mode.
- **Component size:** the largest screens remain `BookReaderScreen.kt`
  (1417 lines), `ItemDetailScreen.kt` (1360), `VideoPlayerScreen.kt` (1330),
  `TvVideoPlayerScreen.kt` (1019), `SettingsScreen.kt` (916),
  `NowPlayingScreen.kt` (914) and `SenjyaMobileAppShell.kt` (856).
- **Duplicated app-module code/config:** `ApkInstaller.kt` is identical
  between mobile and TV except the package declaration;
  `AppUpdateCheckWorker.kt` differs only in package, `MOBILE`/`TV` variant and
  work name. Both `app-mobile/build.gradle.kts` and `app-tv/build.gradle.kts`
  are 134 lines with duplicated signing/SDK/version/build-type configuration;
  only namespace, application ID, module dependencies and a few flags differ.
- **Hard-coded dependencies instead of DI:** repositories still default to
  `Dispatchers.IO` (22 occurrences, including 16 `core-api` repositories and
  `SmartDownloadsReconciler.kt:75`), and device names still use
  `Build.MODEL` (`DownloadRepository.kt:546`, `ReaderViewModel.kt:478,594`,
  `DeviceIdentityStore.kt:70`) rather than a capability/device model provider.
- **Strings:** user-facing English remains hard-coded in
  `SenjyaNetworkErrorMapper.kt:15-61` (`MSG_*` constants and the HTTP fallback),
  ViewModel error fallbacks (e.g. `SearchViewModel.kt:97`,
  `ItemDetailViewModel.kt:190,388,418,472`, `MusicBrowseViewModel.kt:305,431,436,451,754`,
  `NowPlayingViewModel.kt:155,218`, `SettingsViewModel.kt:337,360`),
  `PlaybackModels.kt:55-66` (`displayLabel()` fallbacks),
  `VideoPlayerViewModel` retry text and `ReaderViewModel.kt:146,250,263,328,342`.
- **Build/supply chain:** `gradle/wrapper/gradle-wrapper.properties` still has
  no `distributionSha256Sum`, and `gradle/verification-metadata.xml` does not
  exist. `app-mobile`/`app-tv` manifests still trigger `ExportedService`
  (`SenjyaPlaybackService`), and `network_security_config.xml` still has a
  cleartext base config (intentional for local HTTP servers; see section 4.6).
- **Lint/Compose hygiene:** 14 `ModifierParameter` warnings remain, including
  `TvSettingsScreen.kt:600` (parameter not named `modifier`) and
  `NowPlayingScreen.kt:626` (`Modifier.fillMaxWidth()` as an optional default
  instead of `Modifier`). `BookReaderScreen.kt:427` still reads
  `Configuration.screenWidthDp` instead of window/container size.
- **Test doubles in main sources:** `InMemoryDownloadPreferencesStore`,
  `InMemoryPlaybackPreferencesStore`, `InMemoryThemePreferencesStore` and
  `NoOpSmartDownloadsPolicy` live under `core-api/src/main` and are used as
  default parameters in `SettingsViewModel` (`SettingsViewModel.kt:88-96`).
  This is runtime-visible API surface used to make ViewModels testable;
  moving fakes to test fixtures would tighten the production module.

### 10.4 Recent download/update feature notes

- `SmartDownloadsWorker.doWork()` (`SmartDownloadsWorker.kt:22-29`) maps every
  `reconcile()` failure to
  `Result.retry()`. Permanent failures (local DB/filesystem errors or
  non-retryable server errors) will keep retrying with WorkManager backoff;
  distinguishing retryable network failures from permanent failures would
  avoid futile retries.
- `scheduleSmartDownloads()` (`WorkManagerDownloadScheduler.kt:91-118`) uses
  `ExistingWorkPolicy.REPLACE` for the immediate reconcile and is called from
  `SenjyaMobileApp.onCreate()` on every process start while smart downloads
  are enabled (`SenjyaMobileApp.kt:26-30`), which re-runs reconciliation each
  cold start; confirm this frequency is intended.
- Smart-download limits are modeled in `DownloadPreferences`
  (`DownloadPreferencesStore.kt:15-22`) and consumed by
  `SmartDownloadsReconciler.kt:106,125,146,154`, but only `wifiOnly` and
  `smartDownloadsEnabled` are persisted in `SharedPrefsDownloadPreferencesStore`
  (`DownloadPreferencesStore.kt:79-93`). The limits are compile-time defaults
  with no UI/setter path; expose them if user-configurable limits are intended.
- `SmartDownloadsReconciler` deletes only `isSmartDownload` videos no longer
  in targets (`SmartDownloadsReconciler.kt:176-185`) and skips existing IDs
  when enqueueing targets (`:188-206`); manual downloads are preserved as
  documented.

### 10.5 Prior findings re-verified as resolved

- Old section 2.1 dead declarations are removed (`DirectPlayStream`,
  `FavoritesEmptyState`, `CardItemGap`, `adjustFontSize`/`onAdjustFontSize`,
  `artworkBytesFor`, `deleteOrCancelDownload`, `retryDownload`,
  `SenjyaPlayerHolder.playUrl/play`; `SenjyaPlayerHolder.pause()` now has a
  live caller in `VideoPlayerViewModel.pause()` at `VideoPlayerViewModel.kt:474-476`).
- Old section 2.2 strings are resolved: `settings_back`, `home_profile` and
  `music_library_back` are gone; `nav_favorites`/`nav_search` remain only in
  `app-tv` where `TvAppShell.kt:76-77` uses them.
- Old section 2.5 unused module deps are resolved at module level (feature
  modules no longer declare the unused lifecycle/hilt compose artifacts and
  app modules no longer declare `navigation-compose`); only the catalog alias
  and a few dependency-hygiene items in 10.1 remain.
- Consolidated duplication: TV shelf/dropdown rows moved into
  `TvFocusSpecs.kt` (`TvMediaShelfRow` at `:189`); duration formatters live in
  `core-model/.../DurationFormatter.kt`; cleartext auto-selection is shared via
  `shouldAutoAllowCleartext` (`ServerConnectionViewModel.kt:116`).
- Documentation versions match the catalog: `docs/release-checklist.md:47`
  and `docs/library-notes.md:13` list Readium `3.4.0` / Kotlin `2.4.21`;
  `AGENTS.md` no longer carries the stale "Open items" section.

### 10.6 Not verified

- Runtime/UI behavior: TV focus traversal, process-death restore, offline
  download transfers, smart-download worker timing, and background update
  installation were not exercised on a device or emulator.
- Screenshot tests (`verifyRoborazziDebug`) and instrumented tests
  (`connectedDebugAndroidTest`) were not run.
- Server-side API behavior and runtime effects of retry policies were not
  tested against a live Senjya server.

## 11. Remediation Status (2027-01-01)

All actionable section 10 findings were addressed on `chore/audit-fixes`:

- Dead code/resources/dependencies: removed unused spacing constants, strings,
  catalog aliases, and test-only ViewModel/API hooks; kept `okhttp-logging`
  because the generated client requires it; switched unused Compose-Coil
  dependencies to the core Coil artifact.
- Small redundancy: fixed URL scheme check, removed unreachable auth branch
  and redundant reader coroutine scope.
- Architecture/duplication: encapsulated mobile navigation state, extracted
  shared video-finish handling, deduplicated now-playing/lyrics overlays,
  grouped shell state/actions, replaced nullable `SettingsScreen` callbacks
  with `SettingsActions`, and split oversized screen files into companion
  component files.
- Shared/DI: moved test doubles out of production sources, removed default
  fake ViewModel dependencies, injected `@IoDispatcher` and
  `DeviceInfoProvider`, and moved shared app update installer/worker logic and
  duplicated Android application build configuration into shared locations.
- Strings: moved network, ViewModel fallback, playback label, reader, and
  video retry messages into Android string resources via `UiStrings` /
  `UiMessage`.
- Smart downloads: classified retryable network failures, avoided immediate
  reconciliation on every cold start, and persisted/exposed smart-download
  limits in mobile Settings.
- Build/lint: added wrapper SHA-256 and dependency verification metadata,
  fixed all actionable lint warnings, and suppressed only intentional
  warnings with explanations (`OldTargetApi`, `ExportedService`,
  `InsecureBaseConfiguration`, `UnusedAttribute`, `VectorRaster`,
  `VectorPath`). OpenAPI Generator and Roborazzi versions were refreshed; Kotlin remains
  pinned at `2.4.21` for Hilt `2.61` metadata compatibility, leaving only
  informational Kotlin-plugin `NewerVersionAvailable` lint notices.

Not verified in this environment: runtime TV focus traversal, process-death
restore, offline transfers, smart-download worker timing, background update
installation, `connectedDebugAndroidTest`, and live Senjya server behavior.
