# Changelog

All notable changes to Senjya Android are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased] - 1.4.0

### Added
- Added cast avatar image support on Android TV detail pages (`TvCastAvatarItem`): synced `core-api/openapi/senjya-openapi.json` from Senjya `1.2.0` (`PersonCreditResponse.id`/`image` and `SearchPersonResult.image`), added `id` and `avatarUrl` to `CastMember`, mapped profile artwork (`width = 185`) in `DetailRepository`, and rendered `AsyncImage` with initials fallback when missing or loading.
- Added a `120.dp` 16:9 episode still thumbnail (`SenjyaArtworkImage`) on the left of `EpisodeRow` in the mobile series detail page, capping episode overviews at 2 lines with ellipsis.
- Added per-episode favorite and watched toggle buttons left of the download button in `EpisodeRow` on the mobile series detail page (adding `EpisodeInfo.isFavorite`, mapping `ep.watchState.favorite` in `DetailRepository.getSeasonEpisodes`, and adding optimistic `toggleEpisodeFavorite` / `toggleEpisodeWatched` in `ItemDetailViewModel`).

### Changed
- Changed the mobile series detail season selector (`ItemDetailScreen`) from a horizontal `FilterChip` row to a Material 3 `ExposedDropdownMenuBox` dropdown (`SeasonDropdown`), updating the `tabletSeriesDetail` Roborazzi baseline.
- Clipped Android TV detail hero descriptions (`TvOverviewText` in `TvItemDetailScreen`) to 3 lines with ellipsis and made overflowing text D-pad-focusable/clickable (with `focusedScale = 1f` to prevent border clipping) to open a scrollable full-description `Dialog`; anchored the play/watched/favorite/audio/subtitle controls to the bottom edge of the hero poster (`Arrangement.SpaceBetween` + `heightIn(min = 264.dp)`, `176.dp` for albums) and updated the `TvItemDetailScreenshotTest` baselines.

### Fixed
- Fixed the Android TV detail header breadcrumb (`TvAppShell`) to show `Home > Libraries > <Library>` whenever the item's library name is resolved instead of showing the originating tab (e.g. `Home > Search > Anime Movies`).
- Fixed the full-width `Dismiss` button in the Android TV video player info/menu overlay (`TvPlayerOverlays`) clipping past the dialog edges on focus by setting `OutlinedButtonDefaults.scale(focusedScale = 1f)`.

## [1.3.0] - 2027-01-02

### Added
- Added a horizontal `Episodes` carousel above `Cast` on Android TV episode detail pages (`TvItemDetailScreen`, `TvAppShell`, `ItemDetailViewModel`), using homepage-style `StandardCardContainer` cards (title without episode number, `S01E02 · 1h 24m`-style subtitle, overlaid watched icon, progress bar, current-episode border, and auto-scroll to the active episode).

### Changed
- Redesigned the Android TV movie and series detail screen (`TvItemDetailScreen`, `TvAppShell`): added a header breadcrumb (`Home > Tab > Library`) on detail screens and a live 12-hour `TextClock` (with AM/PM) across all `TvAppShell` pages; updated the hero to a rounded, soft-feathered card using vertical and horizontal edge gradients with higher-resolution (`width = 1920`) backdrops (falling back to `posterUrl` when no backdrop is present); showed the season poster (fallback to series poster) on the left and the episode image behind the text on episode detail pages; added inline video tech badges (`4K`/`1080p`/`720p`, codec, HDR); moved audio and subtitle selection into equal-height (`40.dp`) inline pills below the action buttons showing short language names (full track details in the dropdown menu); made the restart, watched, and favorite action buttons expand on focus to reveal their labels; and replaced the comma-separated cast text with a horizontal row of circular initials avatars and character names (filtering out crew without a `character`).
- Added `CastMember`, `castMembers`, `SeasonInfo.posterUrl`, and `MediaStreamSummary.videoBadges` to `core-model`, mapped them in `DetailRepository`, and added `ItemDetailUiState.parentSeasonPosterUrl` (keeping existing `cast` strings for compatibility).
- Moved **Sign out** and **Change server** into the Account & Server section alongside **Edit addresses** in TV Settings (`TvSettingsScreen`).
- Focused the active destination tab (`Home` by default) on initial launch of `TvAppShell`.

### Fixed
- Enabled Media3 decoder fallback (`setEnableDecoderFallback(true)`) in `SenjyaExoPlayerFactory` and `SenjyaMusicPlayer` so playback can fall back to another decoder if the preferred one fails.
- Updated `probeHdrDisplaySupported` in `DevicePlaybackCapabilities` to use `display.mode.supportedHdrTypes` on API 34+ and require `HDR10`, `HDR10+`, or `HLG` (instead of claiming HDR for Dolby Vision-only displays).
- Fixed TV header `TabRow` pill indicator (`TvAppShell`) so focusing a main tab (`Home`, `Libraries`, `Favorites`) while `Search` or `Settings` is selected renders the `primary` focus pill behind the focused tab instead of dark text on a dark background.

## [1.2.0] - 2027-01-01

### Added
- Added configurable smart-download limits in mobile Settings (next episodes per show, shows to keep, movies to keep), persisted in `SharedPrefsDownloadPreferencesStore`, with existing defaults (`3` / `5` / `2`).
- Added dependency verification metadata (`gradle/verification-metadata.xml`) and pinned the Gradle wrapper distribution SHA-256 checksum.

### Changed
- Changed `artworkAspectRatio(MediaItemType.EPISODE)` from `16:9` to `2:3` portrait so Continue watching, Next up, and Search episode cards match their `seriesPoster` artwork (keeping `1:1` for music covers).
- Updated `SenjyaTheme` colour tokens, derived M3 container tones, `senjya_logo_mark.xml`, mobile/TV adaptive launcher icons, TV banner, and design docs to the updated flat dusty-mauve `senjya-design` palette (keeping body typography and M3 shape scales unchanged).
- Grouped mobile and TV shell state/actions into focused data classes, replaced nullable `SettingsScreen` callbacks with non-null `SettingsActions`, and split oversized screen files into companion component files.
- Moved test doubles from `core-api` main sources into `testFixtures`, removed default fake dependencies from `SettingsViewModel`, and injected IO dispatchers and a `DeviceInfoProvider` through Hilt.
- Shared app-update APK installation and update-check worker logic in `core-api`, and moved duplicated Android application build configuration into the root build script.
- Replaced hard-coded user-facing error/fallback strings with Android string resources resolved through `UiStrings` / `UiMessage`, including network errors, ViewModel error fallbacks, playback track labels, reader errors, and video retry text.
- Shared video finish handling in `core-player`, encapsulated mobile navigation state, and deduplicated mobile now-playing/lyrics overlays.
- Updated OpenAPI Generator to `7.29.0` and Roborazzi to `1.85.0`; refreshed dependency lockfiles. Kotlin remains pinned at `2.4.21` for Hilt `2.61` metadata compatibility.
- Documented intentional lint suppressions for project-fixed target SDK, cleartext LAN server support, exported media playback service, and large launcher/banner vectors.

### Fixed
- Kept `SenjyaMediaItemCard` heights uniform across rows (`titleMinLines = titleMaxLines`, always reserving 1 subtitle line); matched `MiniPlayer`, `NavigationRail`, and `NavigationBar` to `MaterialTheme.colorScheme.surfaceContainer` with flat elevation and bottom inset padding inside `MiniPlayer`'s `Surface`; scoped the top refresh/reconnecting `LinearProgressIndicator` to the content pane clear of the rail; and added the missing `groovy-bom-4.0.29.pom` SHA-256 entry to `gradle/verification-metadata.xml`.
- Moved tablet `NavigationRail` outside the content `Scaffold` with `WindowInsets.safeDrawing` vertical/start insets so its background extends edge-to-edge behind the status and gesture bars while `MiniPlayer` spans the content pane cleanly (`SenjyaMobileAppShell`).
- Fixed TV server connection layout so the Connect button stays visible beside status messages, aligned focus borders/success text with theme tokens, added per-field error flags, `supportingText`, `ImeAction.Next`, and TalkBack semantics (`TvServerConnectionScreen`); wrapped TV Home refresh errors and added empty-state icons (`TvHomeScreen`).
- Added `imePadding()` on mobile server-connection and login forms, switched cleartext/remember-me rows to `Modifier.toggleable`, applied semantic success colour on the mobile connected banner, reused `SenjyaEmptyState` for empty loaded Home shelves, and replaced the middle dot in `home_refresh_error_format`.
- Smart-download worker now retries only network failures and fails permanently on local/parsing errors; app startup only ensures periodic work instead of reconciling immediately on every process start.
- Removed redundant URL validation check, unreachable auth-state branch, and unnecessary reader coroutine scope wrapper.
- Fixed remaining Compose `ModifierParameter`, plural-resource, and `Configuration.screenWidthDp` lint warnings.

## [1.1.0] - 2027-01-01

### Added
- Opt-in **Use wallpaper colors** (`dynamicColor`) toggle in mobile Settings (Android 12+, off by default), persisted in `ThemePreferencesStore` and applied to `SenjyaTheme` on mobile while keeping Android TV on the static dusk dark scheme.

### Changed
- Adopted the `material-you` refinement on top of the Dusk Horizon brand: Outfit (`400`/`500`/`600`) for `display`/`headline` and the `senjya` wordmark, Roboto (`FontFamily.Default`) for `title`/`body`/`label`, strict Material 3 type (`57/45/36`, `32/28/24`, `22/16/14`, `16/14/12`, `14/12/11`) and shape (`4`/`8`/`12`/`16`/`28dp`) scales, and `MinTouchTarget = 48.dp`.
- Enabled predictive Back (`android:enableOnBackInvokedCallback="true"`) on `app-mobile`, deduplicated TalkBack labelling + added `maxLines = 1` on `SenjyaLogo`, added stable `LazyColumn` keys in `LyricsView.PlainLyrics` and `TvVideoPlayerScreen`'s quality picker, and replaced hardcoded `: ` toggle labels in `TvSettingsScreen` with `settings_toggle_label_format`.
- Adopted the `senjya-design` brand and design system across mobile and TV: dusk indigo/warm-sun colour tokens (dark default + light theme), semantic colours (`focus`, `success`, `warning`, `danger`) via `SenjyaThemeTokens`, self-hosted Outfit font (`400`/`500`/`600`, SIL OFL 1.1 in `core-ui/FONT_LICENSE_OUTFIT.txt`), updated radii (`8`/`12`/`20dp`), `4dp` progress bar height, `#FFD166` TV focus ring and reusable `Modifier.senjyaFocusRing` for mobile cards, `16:9` episode artwork aspect ratio, new adaptive launcher icons and vector `tv_banner.xml`, dark-only mobile video player wrapper, dusk-aligned `BookReaderScreen` light/dark themes, and `SenjyaLogo` on splash/login/server-connection screens and mobile/TV headers. Artwork placeholders and empty/error states use Material vector icons (`Movie`, `Tv`, `Album`, `MenuBook`, `Person`, `VideoLibrary`, `SearchOff`, `CloudOff`).

### Fixed
- Keep TV Settings open and focused when editing server URLs by guarding `Tab.onFocus` to main destinations and chaining D-pad focus between `edit_server` and URL fields (`TvAppShell`, `TvSettingsScreen`).
- Preserve the selected tab when focus re-enters `TvMusicLibraryScreen`'s `TabRow` (e.g. after clearing an artist/genre filter).

## [1.0.0] - 2026-12-31

### Changed
- Renamed project from Hearth Android to Senjya Android (`com.senjya.android` / `com.senjya.android.tv`), aligned minimum server version check to `1.0.0`, and refreshed Roborazzi goldens.

## [0.1.18] - 2026-12-31

### Added
- Support controller/D-pad left and right page turning in `BookReaderScreen` for EPUB/PDF (via Readium `OverflowableNavigator`) and comics (honoring RTL and vertical reading direction) while overlays are closed.

### Changed
- Bumped minimum supported Hearth server version to `1.1.0` (`ServerVersionWarning`), persisted/displayed `build` and `commit` metadata from `/api/v1/version` (and `/api/v1/health`) in Settings (mobile & TV), mapped structured `BookProgressResponse` fields (`locatorType`, `page`, `totalPages`) in `BookRepository` and `ReadingLocatorMapper`, and removed the legacy `BookFormatSniffer` fallback in `feature-reader` now that the server sniffs magic bytes on scan.
- Adopted Hearth server `1.1.0` OpenAPI schema updates in `core-api`: removed the `prepareOpenApiSpec` regex patch (byte counts now emit `format: "int64"`), read `libraryName` directly from `/api/v1/home/favorites` (dropping the parallel `/api/v1/libraries` request), unified book library browsing onto `GET /api/v1/libraries/{id}/items` cursor pagination, checked `track.codec` proactively against device audio decoders before playback, and preferred normalized `language_code` when mapping audio/subtitle tracks.
- Consistently cap Android Auto multi-item **Play all** / **Shuffle all** queue requests at 50 tracks (`MAX_LEVEL_ITEMS`) in `HearthLibrarySessionCallback`: artist and genre nodes now query `MusicRepository.getTracks(limit = 50, ...)` directly in one request, and all-albums, all-playlists, and recent nodes stop expanding containers once 50 tracks are collected.

### Fixed
- Show the in-app update dialog whenever a newer version is available (fixing reversed `isNewerAppVersion` arguments in `SettingsViewModel.onAppStartedCheckForUpdate`, observing background `AppUpdateCheckWorker` results while the app is open, and re-checking on `ON_START` when stale), while deferring the dialog until video playback or book reading ends.
- Replaced the read-only `OutlinedTextField` anchor in mobile `SettingsDropdown` with a focusable `Surface` so controller/D-pad directional navigation no longer gets trapped on dropdown fields.
- Gated `HomeScreen`'s collapsible top bar on `listState.interactionSource.collectIsDraggedAsState()` so controller/D-pad `BringIntoView` scrolls (which also use `NestedScrollSource.UserInput`) do not oscillate the header height.

## [0.1.17] - 2026-12-30

### Added
- Display album cover art when browsing Songs and Genres on mobile and TV, using the server's `poster` field on `TrackSummary`, `TrackDetail`, and `GenreSummary` (plus `PlaylistRepository` track mapping).
- Added opt-in **Smart downloads** on mobile (Settings → Downloads, off by default): a Wi-Fi-only `WorkManager` job (`SmartDownloadsWorker` + `SmartDownloadsReconciler`) flushes pending offline progress first, keeps the next unwatched episodes of started shows and up to 2 in-progress/favorite movies downloaded, removes smart downloads after watching, and leaves manual downloads untouched.
- Added automatic offline fallback for `HomeViewModel` and `ItemDetailViewModel` when the server is unreachable and `CatalogCache` misses: Home shows completed local downloads with the refresh error/retry banner, and ItemDetail opens downloaded movies, episodes, series, albums, and books directly from local records.

### Changed
- Restored the top-edge `LinearProgressIndicator` during Home refresh in `app-mobile` and hid `PullToRefreshBox`'s circular indicator while `isRefreshing` is true in `HomeScreen` (keeping drag feedback during pull).
- Bumped `DownloadDatabase` from version 3 to 4 (`MIGRATION_3_4`) to add `isSmartDownload` on `downloads`.

## [0.1.16] - 2026-12-29

### Added
- Auto-set CBZ/CBR reading direction (`rtl`/`ltr`) from the server's `BookDetail.reading_direction` as a per-book override without overwriting global reader preferences.

### Changed
- Added `applicationIdSuffix = ".debug"` and debug app names (`Hearth Debug`, `Hearth TV Debug`) to `app-mobile` and `app-tv` debug builds so debug and release APKs can be installed side by side.
- Applied Material 3 (`material-you`) tokens around the Hearth ember seed: explicit `HearthTypography` and `HearthShapes` scales, warm-olive `tertiary` color roles, warm charcoal dark surfaces/containers, `16dp` compact / `24dp` expanded horizontal spacing, and shadow-free tonal `Card` surfaces (`surfaceContainerLow`) in `HearthMediaItemCard`.
- Added confirmation dialogs for `Sign out` and `Change server` on `SettingsScreen`, pull-to-refresh (`PullToRefreshBox`) and expandable refresh error banners on `HomeScreen`, and TalkBack progress semantics plus `titleMinLines`/`titleMaxLines` separation on `HearthMediaItemCard`.
- Switched `VideoPlayerScreen`'s `TrackSelectionDialog` from `Column` + `verticalScroll` to `LazyColumn`.

### Fixed
- Prevented home header oscillation on controller navigation in `HomeScreen`.
- Kept lyrics open across track changes or returned to the player in `app-mobile` / `feature-music`.
- Stream book and comic downloads directly via OkHttp in `HearthBookRepository.downloadBookFile` instead of buffering the full response body in memory through Retrofit, fixing `OutOfMemoryError` crashes when opening large CBZ files.
- Fixed `ServerConnectionScreen` "Server address" field using `ImeAction.Done` instead of `ImeAction.Next`.
- Fixed `SettingsScreen` `.fillMaxWidth()` preceding `.widthIn(max = 640.dp)` on tablet and removed `mergeDescendants = true` on the playback language override row (adding `Modifier.weight(1f)` to the status label).
- Removed duplicate top-edge `LinearProgressIndicator` during Home pull-to-refresh in `app-mobile` so only the `PullToRefreshBox` spinner is shown (keeping the top bar for `isReconnecting`).

## [0.1.15] - 2026-12-28

### Added
- Added Android 13+ themed icon support (`ic_launcher_monochrome.xml`) to `app-tv` adaptive launcher icons.
- Show music `MiniPlayer` in the mobile book reader overlay alongside the header bar when a track is loaded, with Now Playing and Lyrics opening over the reader without resetting book position.
- Shared `CenterRowBringIntoViewSpec` (`core-ui/.../HearthFocusSpecs.kt`) across mobile and TV scrollable lists and grids.

### Changed
- Aligned mobile and TV adaptive launcher icons (`ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`) to center the Hearth flame at `(54, 54)` and fit inside the `66dp` safe zone (`60dp` tall, max radius `30dp`).
- Applied Material 2 product-icon treatments (upper-left matte lighting, ambient radial hearth glow, drop shadows, outer/inner flame gradients) across mobile and TV adaptive icons, legacy mipmap PNGs, and the TV banner.
- Regenerated legacy `mipmap-*` `ic_launcher.png` (rounded square) and `ic_launcher_round.png` (circle) at `83.3%` of the `44dp` icon body to match the adaptive `72dp` visible mask fill.
- Replaced `app-tv/src/main/res/drawable/tv_banner.xml` with `app-tv/src/main/res/drawable-xhdpi/tv_banner.png` (`320×180px`) featuring the Hearth flame and `Hearth` wordmark, resolving the `VectorRaster` lint warning.

### Fixed
- Restricted `TokenAuthenticator` retries, refreshes, and session-expiry notifications to configured Hearth server origins (`internal HttpUrl.isConfiguredServer`) so bearer tokens are never sent to third-party hosts on a `401`.
- Aligned cards, player controls, copy, and spacing tokens across mobile and TV screens (with updated Roborazzi screenshot goldens).

## [0.1.14] - 2026-12-27

### Added
- Added a **System / Light / Dark** theme selector under Appearance in mobile Settings, backed by `ThemePreferencesStore` (`SharedPreferences`) and applied in `MainActivity` (including status/navigation bar icon appearance).
- Added Android 13+ themed icon support (`ic_launcher_monochrome.xml` with `evenOdd` inner-flame cutout) to the mobile adaptive launcher icons.

### Removed
- **Breaking**: removed legacy Hearth server shims (`resolveAssSubtitleUrl` / `.vtt?raw=true` ASS sidecar fallback and the `"music"` → `ALBUM` item type alias).
- **Breaking**: removed legacy `cacheDir/books` migration (`ReadiumPublicationManager.migrateLegacyCache`) and `libraryId == null` fallback grouping for offline downloads (`DownloadedLibraryGroup.fallbackMediaType`).

### Changed
- Replaced the reader **Sepia** theme with a **System** theme that follows the app's light/dark theme.
- Swapped the **Favorites** and **Libraries** tabs in the TV app tab bar.
- Upgraded Gradle wrapper (`9.7.0` → `9.9.4`), AGP (`9.3.3` → `9.5.3`), KSP (`2.3.15` → `2.3.16`), Compose BOM (`2025.04.01` → `2026.12.00`), TV Material (`1.0.0` → `1.1.0`), Media3 (`1.11.1` → `1.11.2`), OkHttp (`4.12.0` → `5.5.1`), Retrofit (`2.11.0` → `3.0.0`), Coil (`3.2.0` → `3.7.0`), Room (`2.7.1` → `2.8.5`), WorkManager (`2.10.1` → `2.12.0`), Lifecycle (`2.9.0` → `2.11.1`), Activity Compose (`1.10.1` → `1.13.1`), Navigation Compose (`2.9.0` → `2.10.2`), Hilt Navigation Compose (`1.2.0` → `1.4.0`), Core KTX (`1.16.0` → `1.20.0`), Fragment KTX (`1.8.6` → `1.9.2`), Coroutines (`1.10.2` → `1.11.0`), Kotlinx Serialization (`1.8.1` → `1.13.0`), ktlint plugin (`14.2.0` → `15.0.1`), Roborazzi (`1.81.0` → `1.84.0`), Mockito (`5.18.0` → `5.25.0`), Turbine (`1.2.0` → `1.2.1`), and OpenAPI Generator (`7.14.0` → `7.28.0`), and regenerated all `gradle.lockfile` files. Kotlin remains pinned at `2.4.21` because Hilt `2.61` supports Kotlin metadata up to `2.4.0`.
- Migrated `PlaybackRepository.mapChapters` to accept `List<Map<String, Any>?>?` for OpenAPI Generator `7.28.0` output.
- Migrated `SettingsScreen` and `ItemDetailScreen` from `MenuAnchorType` to `ExposedDropdownMenuAnchorType` with explicit `ExposedDropdownMenu` imports, and `VideoPlayerScreen` from the deprecated `Slider(value, ...)` overload to `SliderState` / `coercedValueAsFraction` for Material 3 `1.5.0`.
- Replaced `LocalContext.current.getString(...)` calls in `VideoPlayerScreen` with `LocalResources.current.getString(...)` to satisfy the `LocalContextGetResourceValueCall` lint check.

## [0.1.13] - 2026-12-27

### Added
- Added gamepad/controller shortcuts (`L1`/`R1` tab cycling, `X` search, `Y` now playing, `Select` home, `L2`/`R2` focus step, and `B` back) to `HearthMobileShell` (covered by `MobileGamepadTest`), matching `TvAppShell`.
- Added `FinalPlaybackPositionWriter` in `core-player` (application-owned coalescing queue with bounded retry and re-queue on failure/cancellation), wired into `VideoPlayerViewModel` `stop()` and `onCleared()`.
- Added bottom `LinearProgressIndicator` overlay (`3.dp`) on TV shelf cards in `TvMediaShelfRow` for unwatched non-music items with `progressFraction > 0f`.
- Enabled Gradle dependency locking (`lockAllConfigurations()`) with committed `gradle.lockfile` files and a `resolveAndLockAll` helper task.

### Changed
- Hardened `.github/workflows/ci.yml` and `.github/workflows/release.yml` with least-privilege `permissions`, `timeout-minutes`, `persist-credentials: false`, and SHA-pinned GitHub Actions (`checkout`, `setup-java`, `setup-gradle`).
- Reverted light theme `HearthAmber` back to `#E07A38` to match `DESIGN.md`.
- Updated `DESIGN.md` to reflect `HearthTvTheme`, warm neutral surface/container tokens, TV `StandardCardContainer` cards, inline music library header controls, and removal of the legacy `Color.Red` exception.
- Extracted shared `DurationFormatter` helpers (`formatMediaDurationMs`, `formatMinutesSecondsMs`, `formatCardDurationSeconds`) into `core-model`, consolidating duplicated duration formatters across `TvNowPlayingScreen`, `TvVideoPlayerScreen`, `TvFocusSpecs`, `MusicLibraryScreen`, `NowPlayingScreen`, and `VideoPlayerScreen`.
- Extracted shared `TvDropdownRow` and `TvMediaShelfRow` composables into `app-tv/.../TvFocusSpecs.kt` (reused by `TvSettingsScreen`, `TvItemDetailScreen`, `TvHomeScreen`, and `TvFavoritesScreen`).
- Extracted shared `shouldAutoAllowCleartext` helper in `feature-settings` for `ServerConnectionViewModel` and `SettingsViewModel`.

### Fixed
- Added `core-player/consumer-rules.pro` with R8 keep rules for `ass-media` (`MatroskaExtractor` reflective fields and `AssMatroskaExtractor`) plus readable Media3/OkHttp exception names.
- Hardened MKV ASS font extraction with `SafeAssMatroskaExtractor` and `AssFontSession` in `core-player` (handles reordered `AttachedFile` EBML elements, enforces 16 MiB per-font / 64 MiB session byte budgets, rejects negative `contentSize`, deduplicates fonts by CRC32 fingerprint, fences stale generations, and propagates `IOException`/`ParserException` unwrapped).
- Tightened `DevicePlaybackCapabilities` to scope video/audio ceilings to claimed codecs and re-probe `hdrDisplaySupported` dynamically.
- TV Settings now scrolls back to the top when pressing D-pad Up from the topmost focusable control before allowing focus to move to the tab bar (covered by `TvSettingsFocusTest`).

## [0.1.12] - 2026-12-26

### Added
- `runtimeSeconds` on `MediaItemSummary` (forwarded from `ItemSummary` and `NextUpEpisode`), displayed as a centered `subtitle · duration` line (`1h 34m`, `2h`, `45m`) on TV movie and episode cards.

### Changed
- Switched TV media artwork cards (Home, Library Items, Favorites, Search, and Music Albums) from classic `Card` to `StandardCardContainer` with `14dp` title top padding so focused scaled borders clear the text below, and added `contentDescription = title` on inner focusable cards.
- Replaced bare watched check marks on TV image cards and episode rows with filled `Icons.Filled.CheckCircle` badges (solid `onPrimary` circle backing behind artwork badges).
- Applied the Hearth amber/orange accent (`MaterialTheme.colorScheme.primary`) to all focused TV card borders (`hearthCardBorder()`), `TabRow` / `Tab` indicators (`hearthTabColors()`), and `HearthTvDarkColorScheme` (`inverseSurface`/`inverseOnSurface`, `border`/`borderVariant`, and `tertiary*` mapped to `secondary*`).
- Moved TV music library `Play all` and icon-only `Shuffle all` controls inline into the header row alongside the Music title; the artist/genre filter row now renders only when a filter is active.

### Fixed
- Added `paddedBringIntoViewSpec` with `16dp` horizontal margin and shelf padding on TV Home, Favorites, and Search `LazyRow` shelves (and `PaddingValues(horizontal = 8.dp, vertical = 6.dp)` on the season chip row) so focused scaled cards and chips do not clip on viewport edges while scrolling.
- Updated light theme `HearthAmber` (`#B54B0D`) for WCAG AA contrast (`5.13:1` on light background, `5.28:1` with white text) and raised dark `outlineVariant` (`#73655D`) for better border visibility.
- Added `tvCardContentDescription(item)` (title, subtitle, duration, and played state) on TV media cards, artist names on album card descriptions, `TvCardSubtitle` and filled `CheckCircle` watched badges on TV Search cards, and `Role.Button` semantics on the mobile track row click target.
- Updated TV focus/search test selectors (`onNodeWithContentDescription`) and both `:app-tv` and `:app-mobile` Roborazzi screenshot goldens for the standard card layout, shelf padding, and contrast theme update.

## [0.1.11] - 2026-12-26

### Added
- Global top loading bar overlay above the tab bar in the TV app across all non-video screens during refresh and server reconnect.
- TV music library screen with `Albums`, `Artists`, `Songs`, and `Genres` tabs, artist/genre drill-down, pagination, and `Play all` / `Shuffle all` buttons (reusing `MusicBrowseViewModel`).
- TV show detail episode cards now display the 16:9 episode still thumbnail, episode number/title, and 2-line overview description.

### Changed
- TV app now enables edge-to-edge and hides OS system bars with transient swipe reveal (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`) for fullscreen display on mobile devices.
- Vertically centered focused rows via `LocalBringIntoViewSpec` on TV Home, Favorites, and Library Items screens (with extra bottom padding) so focused cards do not clip.

### Fixed
- Prevented left/right clipping on focused TV episode cards (`focusedScale = 1.02f` with `20dp` horizontal padding) and TV library grid cards (`16dp` grid padding).
- Fixed tab bar navigation in the TV app so moving left/right across tabs keeps focus on the tab bar instead of auto-restoring focus into the page while still restoring focus when returning from detail views.
- Extracted shared `CenterRowBringIntoViewSpec` for TV browse screens and aligned `TvSearchScreen` row padding and vertical focus centering.
- Added `imePadding()` and `verticalScroll` to TV login and server connection forms and responsive `widthIn` constraints to TV player menu panels.
- Reused `HearthDarkColorScheme` from `core-ui` in `HearthTvDarkColorScheme` (removing duplicated hex literals).
- Memoized filtered/grouped shelf lists on TV Home and Favorites screens.
- Enabled predictive Back (`android:enableOnBackInvokedCallback="true"`) in `app-tv` manifest and cleared duplicate `contentDescription` labels on decorative card artwork.
- Bound all TV `CircularProgressIndicator` and `LinearProgressIndicator` widgets explicitly to `androidx.tv.material3.MaterialTheme.colorScheme` (`primary` / `surfaceVariant`), named video player overlay color constants, and harmonized progress bar style (`gapSize = 0.dp`, `drawStopIndicator = {}`) across TV player and episode cards.
- Aligned TV search result card width to `128dp` (matching Home and Favorites).
- Added `displayCutoutPadding()` to the TV app shell and top loading bar overlay and `imePadding()` to TV Settings for mobile sideloading.
- Updated `:app-tv` Roborazzi screenshot goldens for the TV UI updates.

## [0.1.10] - 2026-12-26

### Added
- Global top loading bar on mobile during refresh and server reconnect.

### Changed
- Mobile movie and episode detail pages now render an edge-to-edge hero image (`backdropUrl ?: posterUrl`) with a vertical fade gradient, text overlay, translucent circular floating back button, and responsive Play action layout (full-width stacked in portrait, inline in landscape).
- Episode detail pages display `Season X Episode Y` (or `Episode Y` when season is unavailable) on its own line below the show title instead of `SXXEYY`.
- Removed the `TvPlayerPill` background wrappers around the left and right button rows in the TV video player control bar.
- Doubled the reader progress bar thickness to `4dp`.

### Fixed
- Updated stale `ReaderScreenshotTest` golden screenshots for the `4dp` reader progress bar.

## [0.1.9] - 2026-12-25

### Added
- In-app update dialog on mobile and TV, surfacing available updates on launch.
- Favorites and search buttons in the Downloads and Libraries headers on mobile.

### Changed
- Grouped downloads by Hearth server library.
- TV back navigation now follows item > header bar > home > exit.
- Dismissing the next episode prompt now closes the video player.

### Fixed
- Fixed a deadlock where concurrent authenticated requests (such as 5 image loads) filled OkHttp's shared `Dispatcher` (`maxRequestsPerHost = 5`) and blocked token refresh, logout, and server connection probes. Unauthenticated auth, logout, and server probe clients now use isolated `Dispatcher` instances, and `callTimeout` limits are enforced across Hearth API OkHttp clients (including `HearthServiceFactory.createAuthenticatedOkHttpClient()`).
- Editing and saving a server URL now invalidates `ServerEndpointSelector`, evicts pooled OkHttp connections on `Dispatchers.IO` (avoiding `NetworkOnMainThreadException`), and triggers an immediate background endpoint refresh.
- Sign out now clears local tokens and returns to the login screen immediately instead of waiting on token refresh or server logout; server-side token revocation runs best-effort in the background with fallback to the primary endpoint on local IO failure.
- Restored the `activity-compose` dependency in `feature-library` and updated the download group order unit test.

## [0.1.8] - 2026-12-23

### Added
- Downloads screen shows a library grid before listing downloaded items.
- App update dialog shows release notes and a release link.
- Book detail metadata shows the series name (`Book.seriesName`).
- Music library supports **Play next** and **Add to queue** actions.
- Multi-disc albums and playback surface disc numbers (`discNumber`).
- Now Playing supports navigating to the track's artist (`MusicTrack.artistId`).

### Changed
- Faster server reconnection on app reopen and network switches: cached Keystore master key in memory, non-blocking stale-while-revalidate local endpoint probing with exponential backoff and LAN-network checks, proactive token refresh before 401 expiry, reused `AuthApi` clients, shorter connect timeouts, `POST` fallback on local `ConnectException`/`UnknownHostException`, and stale socket eviction plus endpoint warm-up and Home refresh on foreground resume after 30 s idle.
- Distribution updated to GitHub Releases only (F-Droid references removed).

### Fixed
- EPUB and PDF table-of-contents entries in the reader now jump to the selected chapter, and switching page-turn mode no longer detaches the page.
- A failed lyrics lookup is no longer cached as "no lyrics" for the session, a slow album load is cancelled when another album is picked, and a failed album load no longer replaces the currently playing screen.
- Detail pages ignore late responses from a previously opened item or season, and keep the season selected from cached detail when fresh data arrives.
- Small UI state fixes: top-bar visibility, video player controls, the clear-all confirmation, favorites grouping and the stale README comment on favourites order are preserved across configuration changes/recompositions, and the music player's stale KDoc is updated.
- Lint and platform hardening: SharedPreferences use KTX `edit`, URIs use KTX `toUri`, icons use KTX `createBitmap`, the P010 codec constant is API-guarded, picture-in-picture sets auto-enter and a source rect hint, TV declares the speech-recognition query, backup rules are explicitly ignored with `allowBackup=false`, and the Readium/Kotlin versions and decided project settings are documented.
- Compose and accessibility: artwork uses Coil `AsyncImage` instead of `SubcomposeAsyncImage`, reader and TV player lazy lists are keyed, the mobile shell collects state lifecycle-aware, error banners announce via live regions, settings switch rows merge their label for TalkBack, decorative artwork is hidden from TalkBack, the queue overflow button has its own label, and the reader opts into Readium's experimental API at file level.
- Performance and robustness: decrypted tokens and authenticated Retrofit services are cached instead of rebuilt per request, DAOs are singletons, cancellation is rethrown when opening publications and fetching Auto library results, the deprecated Media3 track-support check is replaced, and redundant null checks that produced compiler warnings are removed.
- Moved shelf-pruning on watched toggles, offline track mapping, download status/progress aggregation, book-library folder browsing and connection error-field selection out of composables into shared model and ViewModel helpers; the two players' close paths are now single helpers.
- Security: bounded reads for artwork, fonts, subtitles and comic pages guard against oversized server payloads, Android Auto search results are capped per controller, and the embedded artwork cache is pruned by age and size.
- Security: app updates now require a verifiable SHA-256 checksum before download (missing or unfetchable checksums fail instead of being skipped), and the installer verifies the downloaded APK belongs to this app before prompting to install.
- Security: the exported media playback service rejects media controllers that are neither trusted by the system nor the app itself.
- Security: server-supplied ids are sanitized before use as download, artwork and reader cache file or directory names, and deleting a video download only removes directories inside the downloads folder.
- Security: the bearer token is now only attached to requests whose origin matches the configured Hearth server, so server-supplied artwork, subtitle, font or stream URLs on other hosts never receive credentials.
- The downloads screen no longer walks the downloads folder on every progress update or checks artwork files on every recomposition, and a shared helper builds `file:///` URIs.
- Bulk music downloads report a failure even when some tracks were queued, a rejected favorite toggle shows an inline message instead of silently reverting, and reader position calculation no longer swallows cancellation.
- Library pagination failures now show an inline error with a retry action and clear on the next successful page; detail screens report failed download starts and episode load failures with a retry button.
- TV focus handling: focus returns to play/pause after closing a player menu, moves to Retry on playback errors, follows L1/R1/X tab switches, lands on Play for series once episodes load, and the now playing screen keeps its media-key shortcuts working while lyrics are shown.
- After process death, the detail screen reloads itself instead of opening blank, and player, reader, library and now-playing routes whose ViewModel state was lost are closed.
- HLS seeks cancel a previous in-flight seek, embedded font loads are cancelled when the session changes or the player is released, and the reader's final progress sync is exception-safe and runs its completion callback on the main thread.
- Video playback now requests audio focus and pauses on headphone unplug, so music pauses when a video starts, and video pauses when the app goes to the background without picture-in-picture.
- Music progress reports now match playback state: switching to a paused track is reported as paused, a rebuffer is no longer reported as a pause, and reports are sent in order.
- Seeking with the music and video progress sliders now happens once when the drag ends instead of a seek per frame, which avoids flooding transcoded sessions.
- Music queue rows use stable duplicate-aware keys: queueing the same track twice no longer crashes the now playing screen, and TV queue actions stay on the intended row after moving or removing items.
- Music library tab loads are cancelled when switching tabs, artists, genres or filters, so a late response from a previous tab no longer jumps back or overwrites the current tab's loading and error state.
- Video stream negotiation is cancelled when the item, quality or player changes, so a slow response for a previous item no longer starts playback; going to the previous episode resumes from its saved position; switching episodes no longer reports a spurious pause for the new episode; and final progress reports after the ViewModel is cleared cannot crash the app.

## [0.1.7] - 2026-12-22

### Changed
- Expanded mobile music library tabs (Albums, Artists, Songs, Genres) to full width using `TabRow` with single-line ellipsis labels.
- Replaced TV Settings preferred audio and subtitle language button rows with `DropdownMenu` selectors (`TvSettingsDropdownRow`), matching subtitle mode and mobile settings.
- Moved tablet music player actions beside the track title and dimmed the lyrics button when lyrics are unavailable.
- Reordered TV music player actions, dimmed the lyrics button when lyrics are unavailable, and switched the back button to icon-only.

### Fixed
- Always fetched lyrics when downloading music tracks for offline playback.

## [0.1.6] - 2026-12-22

### Added
- Current chapter title pill above the seekbar and centered **End at** pill in the bottom control bar on the TV video player, matching mobile.
- Refresh progress bar (`isRefreshing`) and inline refresh error banner with retry button on TV Home, matching mobile.
- **Play all** and **Shuffle all** rows on Android Auto browse screens.
- Chapter page count in the EPUB reader status bar.
- Design system documentation (`DESIGN.md`).

### Changed
- Aligned the TV video player seekbar with mobile: removed the outer dark pill around the full seekbar row and placed individual `TvPlayerPill` wrappers around the current and remaining time labels only.
- Unified TV player controls and skip auto-hide delay to `4_000L` (4s) to match mobile.
- Replaced the TV Settings subtitle mode button row with a `DropdownMenu` selector (`TvSettingsDropdownRow`), matching mobile.
- Defined warm neutral Material 3 surface tokens, replaced raw `Color.Red` active tints with the theme primary token, and wrapped the TV app and screenshot tests in `HearthTvTheme` for M3 parity.
- Collapsed compact music queue row actions into an overflow menu, merged TV favorite and lyrics actions into the transport row, and refined music tab selection colors and 20dp gutters.
- Added check leading icons on selected reader filter chips, removed tick dots on the reader font size slider, and updated server connection labels to plain language.
- Required a confirmation dialog before deleting downloads.
- Updated Roborazzi baselines for warm theme, TV controls, chips, and UX fixes.

### Fixed
- Immediately removed watched videos and finished books from **Continue watching** / **Continue reading** on mobile and TV when completing playback, closing a finished book, or marking an item watched/read from detail (and deferred `homeVm.refresh()` until `ReaderViewModel.closeBook()` finishes syncing progress).
- Auto-hid mobile and TV Skip segment / Skip credits buttons after 4s when player controls are hidden (reappearing when controls are shown or a new segment starts), removed the TV dismiss action, and hid them during playback errors.
- Positioned the **Next episode** prompt above the bottom control bar on mobile and TV when controls are visible, and stacked TV's **Skip credits** button above the control bar and Next episode card when both are shown.
- Showed the mobile **Next episode** prompt during credits (`hasEnded || activeCredits != null`) with an `errorText == null` guard, stacked mobile **Skip credits** above it, and switched **Skip segment** on both mobile and TV to the shared dynamic `controlsBottomOffset`.
- Shown cover art for downloaded music tracks in the app and queue, hid the watched mark on TV album and track cards, and removed the card stop indicator.
- Shown URL field error states in settings only for validation or cleartext failures (and on the optional local URL only when non-blank).
- Fixed TV now-playing progress bar and title wrap, nullable `playback.itemId` handling, cross-module smart cast in `TvHomeScreen`, and ktlint formatting violations.

## [0.1.5] - 2026-12-22

### Added
- In-place server editing and audio/subtitle language preferences synced with server defaults on mobile and TV settings.
- Library tab in Android Auto with Albums, Artists, Songs, and Genres browsing.
- Direct genre filtering on `GET /api/v1/tracks` (`MusicRepository.getTracks(genre = ...)`), displaying tracks directly when selecting a genre in the music library.
- Download action for artist and genre detail views in the mobile music library.

### Changed
- Replaced chip rows in mobile Profile > Playback settings with Material 3 dropdowns for audio language, subtitle language, and subtitle mode.
- Kept artist and genre detail views in place within their respective tabs on mobile music browse, with Back returning to the list before leaving the library.
- Kept mobile item detail action buttons on a single row, switching to a compact play icon on narrow screens (refreshed `phoneMovieDetail` Roborazzi baseline).
- Synced `core-api/openapi/hearth-openapi.json` from Hearth server (adds `genre` filter on `/api/v1/tracks`, `genres` on track models, and `start` query parameter on transcode endpoints).
- Shared endpoint selector across API calls, parallelized primary/local server probes, and moved encrypted token reads off the main thread.

### Fixed
- Embedded streaming album art for Android Auto dashboard cards.
- Hid stale cached app update banners in settings when already up to date.

## [0.1.4] - 2026-12-20

### Added
- **Next up** shelf below Continue watching / Continue reading on mobile and TV, mapped from `/api/v1/home` (`next_up`) with `seriesPoster` artwork.
- Local server endpoint fallback for switching automatically between primary and local LAN server URLs.
- Audio and subtitle track selection dropdowns on mobile and TV movie/episode detail views when multiple tracks are available, passing selections into playback via `PlaybackTrackSelection`.
- Shared `HearthPageHeader`, `HearthSpacing`, `HearthLoadingState`, `HearthEmptyState`, `HearthErrorState`, and `HearthMediaItemCard` components in `core-ui`.
- Profile icon button in the header on all top-level mobile pages (Home, Downloads, Libraries) and Favorites.

### Changed
- Preferred `seriesPoster` (with fallback to `poster`) on Continue watching cards for both mobile and TV.
- Removed the redundant dark wrapper behind the standalone filled Skip segment button on mobile and TV video players (kept the container on Skip credits since it also holds Dismiss).
- Updated `README.md` tablet screenshots with real device captures and refreshed `app-mobile` Roborazzi baselines.
- Unified mobile page headers (`Home`, `Downloads`, `Libraries`, `Favorites`, `LibraryItems`, `Search`, `MusicLibrary`, `Settings`) onto `HearthPageHeader`.
- Replaced duplicated loading, empty, and error states across `feature-library` with the shared `core-ui` state views.
- Replaced duplicated poster cards in `HomeScreen`, `FavoritesScreen`, and `LibraryItemsScreen` with `HearthMediaItemCard` and aligned library grid horizontal padding to `HearthSpacing.ScreenHorizontal` (`20.dp`).

## [0.1.3] - 2026-12-20

### Added
- Playback info button and overlay in both the mobile and TV video players.
- Video, audio, and subtitle stream details on the TV item detail page, plus backdrop hero, rating, cast, loading spinner, and episode watched state.
- Media stream card and backdrop hero on the mobile item detail page.
- Queue jump, reorder, and remove controls on the TV Now Playing screen.
- Loading spinners and watched badges on TV browse cards.
- Folder-first browsing for book libraries on mobile.
- Screenshot tests for TV Favorites, Settings, and movie detail screens, and phone/tablet/TV screenshots in `README.md`.

### Changed
- Removed the on-screen Back button from the TV library items screen and focused the first grid item instead, relying on remote Back / gamepad `B`.
- Replaced the Now Playing text label in the TV top bar with album art and reduced the top bar vertical margin.
- Matched the TV item detail action bar layout to the web UI.
- Made the TV settings page vertically scrollable.
- Mapped `*_bytes` OpenAPI integer fields to `Long` in `core-api`.

### Fixed
- Kept the Libraries tab selected when opening a library on TV.
- Padded the TV Favorites shelf row to prevent leftmost poster clipping.

## [0.1.2] - 2026-12-20

### Added
- GitHub Releases self-update with a daily auto-check toggle and documentation.
- Series title and season/episode code display on the mobile episode detail and downloads pages, with locale-safe episode formatters and `seriesId`/`parentId` propagation.
- Automatic enabling of "allow insecure HTTP" when entering local IP addresses in settings.

### Changed
- Show remaining countdown instead of total duration in the mobile video player.

### Fixed
- Dispatch Android Auto queue mutations on the main thread.
- Reapply the Wi-Fi-only policy to active and queued downloads.
- Guard null next-episode codes and deduplicate `remainingMs` formatting.
- Fix import ordering in `LibraryItemsRepository`.

## [0.1.1] - 2026-12-19

### Changed
- Removed video player button borders and switched TV video player secondary controls to icons with a remaining duration countdown.
- Moved TV detail play/favorite buttons under the description and removed the detail screen Back button.
- Moved the TV Now Playing lyrics button below transport controls and added a favorite button.
- Reduced TV browse poster sizes by 20%.

### Fixed
- Added `LazyRow` content padding on TV shelves to prevent focused card clipping.

## [0.1.0] - 2026-12-19

### Added
- Initial release with signed APK GitHub Release workflow.
- Mobile and Android TV apps for browsing and playing Hearth movies, TV shows, and music, plus mobile book reading.
