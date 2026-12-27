# Shared Mobile UI Conventions

Reusable mobile Compose primitives live in `core-ui` so feature modules stay visually consistent without duplicating boilerplate.

## Spacing (`HearthSpacing`)

Defined in `core-ui/src/main/kotlin/com/hearth/android/core/ui/theme/HearthSpacing.kt`:

- `ScreenHorizontal` (`20.dp`): standard horizontal margin for lists, grids, and header text edges.
- `HeaderVertical` (`12.dp`) & `HeaderMinHeight` (`48.dp`): ensures every page header has a consistent `72.dp` minimum height.
- `HeaderIconEdge` (`8.dp`): edge padding on header sides that contain an `IconButton` (accounts for the button's internal touch-target padding).
- `StatePadding` (`24.dp`): padding around centered empty and error states.
- `CardTextPadding` (`8.dp`) & `CardItemGap` (`12.dp`): default spacing for media poster cards.

## Components (`core-ui/components`)

- **`HearthPageHeader`**: standard screen header with `headlineMedium` title, optional `subtitle`, optional back button, optional `trailingActions`, and optional `onProfileClick` (`AccountCircle`). Used by `HomeScreen`, `DownloadsScreen`, `LibraryListScreen`, `FavoritesScreen`, `LibraryItemsScreen`, `SearchScreen`, `MusicLibraryScreen`, and `SettingsScreen`.
- **`HearthLoadingState`**, **`HearthEmptyState`**, **`HearthErrorState`**: centered full-area loading spinner, muted empty message, and error message with retry button (plus optional `secondaryAction`).
- **`HearthMediaItemCard`**: `ElevatedCard` poster/artwork tile with optional progress bar, title (`titleMaxLines` configurable for shelves vs grids), and single-line subtitle.

## Track preselection on detail views

- `MediaStreamSummary` exposes `audioTracks` and `subtitleTracks` alongside display strings.
- On mobile (`ItemDetailScreen`) and TV (`TvItemDetailScreen`), when a movie or episode has more than one audio or subtitle track, the static stream row is replaced with a dropdown selector (with an **Off** option for subtitles).
- Selections are stored in `ItemDetailUiState.trackSelection` (`PlaybackTrackSelection`) and forwarded into `VideoPlayerViewModel.openItem(..., initialTrackSelection = ...)`.

## Movie and episode detail hero

- On mobile (`ItemDetailScreen`), movies and episodes (`MediaDetail.Movie`) render an edge-to-edge hero image (`backdropUrl ?: posterUrl`) with a vertical gradient fading into `background`, a translucent circular floating back button at the top-left, and text overlaid at the bottom.
- Episodes show the show title (`seriesTitle`) above `Season X Episode Y` (or `Episode Y` when season is missing), followed by the episode title and metadata.
- Action buttons stack with a full-width primary Play/Resume button in compact portrait width (`< 600.dp`) and lay out inline in landscape/wide width (`>= 600.dp`).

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

## Theme & launcher icon

- Mobile supports **System**, **Light**, and **Dark** theme modes via `SettingsScreen` (`onThemeModeChanged`), persisted in `ThemePreferencesStore` (`SharedPreferences`) and applied to `HearthTheme` in `MainActivity`. System status/navigation bar icon appearance updates to match the active theme.
- Mobile adaptive launcher icons (`ic_launcher.xml`, `ic_launcher_round.xml`) declare a `<monochrome>` layer (`ic_launcher_monochrome.xml`) using `evenOdd` fill type so the inner flame renders as negative space on Android 13+ themed launchers.
