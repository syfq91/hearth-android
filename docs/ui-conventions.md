# Shared Mobile UI Conventions

Reusable mobile Compose primitives live in `core-ui` so feature modules stay visually consistent without duplicating boilerplate.

## Spacing (`SenjyaSpacing`)

Defined in `core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaSpacing.kt`:

- Scale tokens: `Xs` (`4.dp`), `Sm` (`8.dp`), `Md` (`12.dp`), `Lg` (`16.dp`), `Xl` (`24.dp`), `Xxl` (`32.dp`), `Xxxl` (`48.dp`).
- `MinTouchTarget` (`48.dp`) and `ProgressBarHeight` (`4.dp`).
- `ScreenHorizontal` (`16.dp`) & `ScreenHorizontalExpanded` (`24.dp`): standard horizontal margin for lists, grids, and header text edges.
- `HeaderVertical` (`12.dp`) & `HeaderMinHeight` (`48.dp`): ensures every page header has a consistent `72.dp` minimum height.
- `HeaderIconEdge` (`8.dp`): edge padding on header sides that contain an `IconButton` (accounts for the button's internal touch-target padding).
- `StatePadding` (`24.dp`): padding around centered empty and error states.
- `CardTextPadding` (`8.dp`): default padding for media card text.

## Components (`core-ui/components`)

- **`SenjyaLogo`**: brand mark (`senjya_logo_mark.xml`) and lowercase Outfit SemiBold `senjya` wordmark in `HORIZONTAL` (TV shell header, mobile Home mark) and `STACKED` (splash, login, server connection) layouts.
- **`SenjyaPageHeader`**: standard screen header with `headlineMedium` title, optional `subtitle`, optional back button or `leadingContent`, optional `trailingActions`, and optional `onProfileClick` (`AccountCircle`). Used by `HomeScreen`, `DownloadsScreen`, `LibraryListScreen`, `FavoritesScreen`, `LibraryItemsScreen`, `SearchScreen`, `MusicLibraryScreen`, and `SettingsScreen`.
- **`SenjyaArtworkImage`**: artwork loader with Material icon placeholders (`Movie`, `Tv`, `Album`, `MenuBook`, `Person` at `36.dp` tinted `onSurfaceVariant` inside a `surfaceVariant` box). `artworkAspectRatio` uses `1:1` for music (`ALBUM`, `TRACK`) and `2:3` portrait otherwise.
- **`SenjyaLoadingState`**, **`SenjyaEmptyState`**, **`SenjyaErrorState`**: centered full-area loading spinner, empty message with optional Material `icon` (default `Icons.Outlined.VideoLibrary`; search uses `Icons.Filled.SearchOff`), and error message with optional Material `icon` (default `Icons.Filled.CloudOff`), retry button, and optional `secondaryAction`.
- **`SenjyaMediaItemCard`**: `Card` (`12.dp` shape) with `Modifier.senjyaFocusRing`, `4.dp` progress bar (`SenjyaSpacing.ProgressBarHeight`), title (`titleMaxLines` configurable for shelves vs grids), and single-line subtitle.

## Track preselection on detail views

- `MediaStreamSummary` exposes `audioTracks` and `subtitleTracks` alongside display strings.
- On mobile (`ItemDetailScreen`), when a movie or episode has more than one audio or subtitle track, the static stream row is replaced with a dropdown selector (with an **Off** option for subtitles).
- On TV (`TvItemDetailScreen`), audio and subtitle selectors render inline below the action buttons as equal-height (`40.dp`) pills showing short language names (`Audio: Japanese`, `Subtitles: English`). Single tracks render as a non-interactive pill; multiple tracks open a dropdown showing full track details (`displayLabel()`, with **Off** for subtitles).
- Selections are stored in `ItemDetailUiState.trackSelection` (`PlaybackTrackSelection`) and forwarded into `VideoPlayerViewModel.openItem(..., initialTrackSelection = ...)`.

## Movie and episode detail hero

- On mobile (`ItemDetailScreen`), movies and episodes (`MediaDetail.Movie`) render an edge-to-edge hero image (`backdropUrl ?: posterUrl`) with a vertical gradient fading into `background`, a translucent circular floating back button at the top-left, and text overlaid at the bottom.
- Episodes show the show title (`seriesTitle`) above `Season X Episode Y` (or `Episode Y` when season is missing), followed by the episode title and metadata.
- Action buttons stack with a full-width primary Play/Resume button in compact portrait width (`< 600.dp`) and lay out inline in landscape/wide width (`>= 600.dp`).
- On TV (`TvItemDetailScreen`, `TvAppShell`), all shell pages show a live 12-hour `TextClock` (`h:mm a` with AM/PM) in the top-right header, and detail screens replace the header tabs with a breadcrumb (`Home > Libraries > <Library>`, falling back to the originating tab when no library name is available). Movies and series use a rounded, soft-feathered hero card (vertical + horizontal fade gradients over a `width = 1920` backdrop, falling back to `posterUrl` when no backdrop is present; on episode details, the season poster appears on the left with the episode image behind the text), inline video tech badges (`4K`/`1080p`/`720p`, codec, HDR), expandable restart/watched/favorite action buttons (`TvExpandableActionButton`: `40.dp` icon buttons that expand on focus to reveal labels), 3-line clipped descriptions (`TvOverviewText`, opening a scrollable full-description `Dialog` on click when overflowing, with `focusedScale = 1f` so the focus border stays inside the hero card) with hero action/track controls anchored to the bottom edge of the poster, and a horizontal `Cast` row of circular avatars (loading `CastMember.avatarUrl` via `AsyncImage` at `width = 185` with initials fallback) and character names (filtering out crew without a `character`). On episode detail pages, a horizontal `Episodes` carousel (`StandardCardContainer` matching the home shelves, title without episode number, `S01E02 · 1h 24m` subtitle, auto-scrolled to the current episode) renders above `Cast`.

## Home shelves & artwork

- Continue watching (`ItemSummary.toMediaItemSummary(..., preferSeriesPoster = true)`) and Next up (`NextUpEpisode.toMediaItemSummary`) prefer `seriesPoster` over the episode `poster`/`still` so portrait cards are not cropped from landscape thumbnails.
- The **Next up** shelf renders immediately below Continue watching / Continue reading on mobile (`HomeScreen`) and below Continue watching on TV (`TvHomeScreen`).

## Video player overlays

- The standalone filled Skip segment button (`Skip intro`, `Skip outro`, etc.) renders without an outer dark pill/rounded-rect wrapper on both mobile (`VideoPlayerScreen`) and TV (`TvVideoPlayerScreen`). The dark container is kept on mobile Skip credits because it groups both Skip credits and Dismiss.
- On both mobile and TV (`4_000L`), Skip segment and Skip credits buttons auto-hide after the controls hide delay when controls are hidden (reappearing when controls are shown or a new segment/credits chapter begins) and are hidden while a playback or resolve error is displayed.
- The seekbar floats directly over the video on both mobile and TV; only the current and remaining time labels sit inside translucent dark pills.
- Both mobile and TV display the current chapter title pill above the seekbar and the centered **End at** pill in the bottom control bar (mobile wide layout).
- On TV (`TvVideoPlayerScreen`), the left playback button row and right secondary button row sit directly in the bottom control bar without `TvPlayerPill` background wrappers; pills remain on text labels only.
- Skip segment, Skip credits, and the Next episode prompt share `controlsBottomOffset` (`176.dp` / `24.dp` on mobile, `180.dp` / `48.dp` on TV). The Next episode prompt appears when `hasEnded || activeCredits != null` and there is no error; Skip credits stacks above it on both mobile (`+ 156.dp`) and TV (`+ 180.dp`) when both are visible.

## Theme, Typography & Launcher Icons

- `SenjyaTheme` (`core-ui`) implements the `senjya-design` flat dusty-mauve dusk palette: dark default (`#2A2430` background, `#342D3B` surface, `#403748` raised, `#FFF4EA` text, `#FFB3A7` accent) and light (`#FFF8F1` background, `#FFFFFF` surface, `#F6EAF0` raised, `#5B4668` text, `#7A5E86` accent).
- Semantic colours (`focus`, `success`, `warning`, `danger`, `border`, `borderStrong`, `surfaceRaised`) are exposed via `SenjyaThemeTokens.colors`. Focus rings use `2.dp` `#FFE0A3` (dark) / `#5B4668` (light) with `2.dp` offset via `Modifier.senjyaFocusRing` (mobile cards) and `senjyaCardBorder()` (TV cards).
- Typography uses self-hosted static **Outfit** `.ttf` weights (`400`, `500`, `600`) in `core-ui/src/main/res/font/` under SIL OFL 1.1 (`core-ui/FONT_LICENSE_OUTFIT.txt`) for `display`/`headline` and the `senjya` wordmark, and **Roboto** (`FontFamily.Default`) for `title`, `body`, and `label` on the Material 3 type scale (`57/45/36`, `32/28/24`, `22/16/14`, `16/14/12`, `14/12/11`). Shapes follow the Material 3 scale (`4.dp`, `8.dp`, `12.dp`, `16.dp`, `28.dp`).
- Mobile supports **System**, **Light**, and **Dark** theme modes plus an opt-in **Use wallpaper colors** toggle (Android 12+, off by default) via `SettingsScreen` (`onThemeModeChanged`, `onDynamicColorEnabledChanged`), persisted in `ThemePreferencesStore` (`SharedPreferences`) and applied to `SenjyaTheme` in `MainActivity`. TV stays on the static dusk dark scheme. System status/navigation bar icon appearance updates to match the active theme. The video player is always wrapped in `SenjyaTheme(darkTheme = true)`, and `BookReaderScreen` light/dark EPUB themes align to dusk tokens.
- Adaptive launcher icons (`ic_launcher.xml`, `ic_launcher_round.xml`, `ic_launcher_monochrome.xml`) and the vector TV banner (`app-tv/src/main/res/drawable/tv_banner.xml`) are copied directly from `senjya-design`.
