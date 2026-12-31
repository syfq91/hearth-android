---
name: Senjya Android
description: A warm, quiet, content-first Android client for the user's own Senjya media server.
colors:
  ember: "#E07A38"
  ember-glow: "#F49A5E"
  ember-onyx: "#3E1800"
  ember-deep: "#5D2900"
  ember-blush: "#FFDCC5"
  ember-ink: "#331200"
  clay: "#6B5B51"
  clay-mist: "#D7C2B8"
  olive: "#5D6234"
  olive-glow: "#C6CB94"
  olive-onyx: "#2F330A"
  olive-deep: "#454A1E"
  olive-blush: "#E2E7AE"
  olive-ink: "#1A1D00"
  charcoal: "#171311"
  smoke: "#1E1916"
  parchment: "#FFFBF8"
  cream: "#FFF8F4"
  ink: "#1E1B18"
  pure-white: "#FFFFFF"
  pure-black: "#000000"
  soft-mist: "#F4EAE2"
  warm-surface-dark: "#352F2C"
  warm-on-surface-dark: "#D0C4BC"
  warm-container-dark: "#52443C"
  warm-container-on-dark: "#F3DDD2"
  warm-outline-dark: "#998E86"
  warm-outline-variant-dark: "#73655D"
  warm-surface-light: "#F0E6DE"
  warm-on-surface-light: "#52453D"
  warm-container-light: "#F3DDD2"
  warm-container-on-light: "#251912"
  warm-outline-light: "#83756C"
  warm-outline-variant-light: "#D5C6BC"
  crimson: "#B3261E"
  crimson-glow: "#F2B8B5"
  crimson-veil: "#F9DEDC"
  crimson-deep: "#8C1D18"
  sepia-paper: "#FAF4E8"
  sepia-ink: "#3E3022"
  reader-black: "#121212"
  reader-ash: "#E6E1E5"
typography:
  headline-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "32sp"
    fontWeight: 400
    lineHeight: "40sp"
    letterSpacing: "0sp"
  headline-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "28sp"
    fontWeight: 400
    lineHeight: "36sp"
    letterSpacing: "0sp"
  headline-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "24sp"
    fontWeight: 400
    lineHeight: "32sp"
    letterSpacing: "0sp"
  title-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 400
    lineHeight: "28sp"
    letterSpacing: "0sp"
  title-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: "24sp"
    letterSpacing: "0.15sp"
  title-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
  body-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
    letterSpacing: "0.5sp"
  body-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
    letterSpacing: "0.25sp"
  body-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "12sp"
    fontWeight: 400
    lineHeight: "16sp"
    letterSpacing: "0.4sp"
  label-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
  label-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.5sp"
  label-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "11sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.5sp"
rounded:
  extra-small: "4dp"
  small: "8dp"
  medium: "12dp"
  large: "16dp"
  extra-large: "28dp"
  pill: "999dp"
spacing:
  screen-horizontal: "16dp"
  screen-horizontal-expanded: "24dp"
  header-vertical: "12dp"
  header-min-height: "48dp"
  header-icon-edge: "8dp"
  state-padding: "24dp"
  card-text-padding: "8dp"
  card-item-gap: "12dp"
components:
  button-primary:
    backgroundColor: "{colors.ember}"
    textColor: "{colors.pure-white}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  button-primary-dark:
    backgroundColor: "{colors.ember-glow}"
    textColor: "{colors.ember-onyx}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  button-outlined:
    backgroundColor: "transparent"
    textColor: "{colors.ember}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  button-text:
    backgroundColor: "transparent"
    textColor: "{colors.ember}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 12dp"
    height: "40dp"
  chip-filter:
    backgroundColor: "{colors.lavender-haze}"
    textColor: "{colors.ink}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
    padding: "0 16dp"
    height: "32dp"
  chip-filter-selected:
    backgroundColor: "{colors.plum-veil}"
    textColor: "{colors.plum-ink}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
    padding: "0 16dp"
    height: "32dp"
  input-outlined:
    backgroundColor: "{colors.cream}"
    textColor: "{colors.ink}"
    typography: "{typography.body-large}"
    rounded: "{rounded.extra-small}"
    padding: "16dp"
    height: "56dp"
  card-media:
    backgroundColor: "{colors.cream}"
    textColor: "{colors.ink}"
    typography: "{typography.title-small}"
    rounded: "{rounded.medium}"
    padding: "8dp"
  card-tonal:
    backgroundColor: "{colors.mist-violet}"
    textColor: "{colors.ink}"
    typography: "{typography.body-medium}"
    rounded: "{rounded.medium}"
    padding: "16dp"
  page-header:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    typography: "{typography.headline-medium}"
    padding: "12dp 20dp"
    height: "48dp"
  nav-bar:
    backgroundColor: "{colors.soft-mist}"
    textColor: "{colors.ink}"
    typography: "{typography.label-medium}"
    height: "80dp"
  state-error-message:
    textColor: "{colors.crimson}"
    typography: "{typography.body-large}"
    padding: "24dp"
  overlay-pill:
    backgroundColor: "rgba(0, 0, 0, 0.75)"
    textColor: "{colors.pure-white}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.medium}"
    padding: "8dp 12dp"
  now-playing-artwork:
    rounded: "{rounded.large}"
    width: "220dp"
  now-playing-play-button:
    backgroundColor: "{colors.ember}"
    textColor: "{colors.pure-white}"
    rounded: "{rounded.extra-large}"
    size: "64dp"
---

# Design System: Senjya Android

## Overview
**Creative North Star: "The Senjyaside Shelf"**

Senjya Android is a quiet room lined with the user's own shelves. Posters, album covers, book jackets and video frames are the objects on those shelves, and the interface is the warm, low-glare light that lets them be seen. Everything structural sits in charcoal or parchment neutrals, with a single ember accent reserved for action and live playback so the user always knows where the warmth is coming from.

The visual voice is warm, quiet and content-first: calm, self-assured, and unhurried, with no need to compete with the media. It deliberately rejects neon streaming-service bling, glassmorphism, badge clutter, and generic purple Material defaults. Both mobile and TV wrap in `SenjyaTheme` with Ember on Charcoal & Parchment and warm neutral surface/container tokens, rounded media artwork, and generous breathing room—not decoration.

Across phone, tablet and TV, the same primitives repeat: a 20dp gutter and a compact page header on touch devices, a 48dp-safe 10-foot shell on TV, poster cards that lift gently off the surface, centered state views, and translucent player chrome that dissolves over media. Motion is left to Compose's defaults (ripple, standard fades, animated visibility, animated scrolling); there is no custom motion or shadow vocabulary to learn. The result should feel like a trusted piece of furniture in the home rather than an app demanding attention.

**Key Characteristics:**
- Warm amber accent (Ember) on charcoal dark surfaces and parchment light surfaces; media artwork supplies the rest of the color.
- Material 3 defaults for typography (Roboto), shapes (8/12/16/28dp) and elevation, with no custom typeface, shape provider or shadow tokens.
- Quiet utility components—standard buttons, outlined fields, chips, sheets and dialogs—paired with tactile media surfaces: poster cards, rounded album art, and pill player controls.
- Content-first layouts: 20dp gutters, 48dp minimum page headers, adaptive grids and rails on tablet, and a 48dp-inset D-pad-first shell on TV.
- Tonal layering before shadow, and translucent dark chrome over video, comic and playback content.

## Colors
A warm two-tone palette: Ember on Charcoal & Parchment, with a supporting Clay warm-neutral and M3 baseline status and selection containers.

### Primary
- **Ember** (#E07A38): The light-theme primary. Filled primary buttons, the Now Playing play surface, active shuffle/repeat and favorite tints, progress bars, and selection/focus accents on Senjya-themed screens. In dark theme the primary role switches to the lighter **Ember Glow** (#F49A5E) so it remains legible on charcoal.
- **Ember Glow** (#F49A5E): Dark-theme primary for the same actions.
- **Ember Onyx** (#3E1800): Foreground text and icons on Ember Glow in dark theme; **Ember Ink** (#331200) fills the equivalent role on Ember Blush (#FFDCC5).
- **Ember Deep** (#5D2900): Dark-theme primary container, paired with **Ember Blush** (#FFDCC5) as its on-container text; in light theme Ember Blush is the primary container.

### Secondary
- **Clay** (#6B5B51): Light-theme secondary—a warm taupe for low-emphasis Material secondary roles; **Clay Mist** (#D7C2B8) is its dark-theme counterpart. Largely inherited from M3 secondary rather than used for custom brand surfaces.

### Neutral
- **Charcoal** (#141218): Dark-theme background and the backdrop behind the app's own light.
- **Smoke** (#1E1B24): Dark-theme surface one tonal step above Charcoal; cards and sheets sit here.
- **Parchment** (#FFFBF8): Light-theme background. **Cream** (#FFF8F4) is the light-theme surface one step warmer and lighter, used for cards and input fields.
- **Ink** (#1E1B18): Light-theme onBackground/onSurface text.
- **Soft Mist** (#F3EDF7): Dark-theme onBackground/onSurface text.
- **Warm Neutral Surface Tokens**: Dark theme uses `surfaceVariant` (#352F2C), `onSurfaceVariant` (#D0C4BC), `secondaryContainer` (#52443C), `onSecondaryContainer` (#F3DDD2), `surfaceContainerLowest`..`Highest` (#100E13–#363034), `outline` (#998E86), and `outlineVariant` (#73655D). Light theme uses `surfaceVariant` (#F0E6DE), `onSurfaceVariant` (#52453D), `secondaryContainer` (#F3DDD2), `onSecondaryContainer` (#251912), `surfaceContainerLowest`..`Highest` (#FFFFFF–#E8E0D9), `outline` (#83756C), and `outlineVariant` (#D5C6BC).
- **TV Theme (`SenjyaTvTheme`)**: `TvMainActivity` wraps in `SenjyaTheme(darkTheme = true)` and `androidx.tv.material3.MaterialTheme(colorScheme = SenjyaTvDarkColorScheme)`, mapping `primary`, `secondary`, `background`, `surface`, `surfaceVariant`, `border` (`outline`), `borderVariant` (`outlineVariant`), `tertiary*` (`secondary*`), and `inverseSurface`/`inverseOnSurface` (`primary`/`onPrimary`) from `SenjyaDarkColorScheme`.

### Status and Reader Surfaces
- **Crimson** (#B3261E): Light-theme error text and error state messages; **Crimson Veil** (#F9DEDC) and **Crimson Deep** (#8C1D18) form the light/dark errorContainer pair used by the cleartext warning and error notices. **Crimson Glow** (#F2B8B5) is the dark-theme error text role.
- **Sepia Paper** (#FAF4E8) with **Sepia Ink** (#3E3022): Reader sepia theme. Reader also offers pure white on Ink (#1E1B18) for light, and **Reader Black** (#121212) on **Reader Ash** (#E6E1E5) for dark; streamed comic pages render on pure black with white chrome.
- **Pure White** (#FFFFFF) and **Pure Black** (#000000): Reserved for video-player controls on black, reader light pages and comic backgrounds, and the translucent overlay pills (black at 65–85% alpha).

### Named Rules
**The Artwork Is the Color Rule.** The user's posters, album covers and book jackets supply the chroma. App chrome stays within Ember on Charcoal & Parchment neutrals; if a screen feels flat, add or enlarge media, not saturated UI surfaces. Audit test: any colored area that is not artwork, status, or a selection/action role is suspect.

**The Ember Means Action Rule.** On Senjya-themed screens Ember appears only where the user can act or where playback is live—primary buttons, the central play control, active shuffle/repeat/favorite, progress, or focus borders. It never fills backgrounds or decorates static headings. Audit test: if removing an Ember tint would not change what the user can do or what is currently active, remove it.

## Typography
**Display / Body / Label Fonts:** Roboto (Material 3 default via `FontFamily.Default`; `SenjyaTheme` supplies no custom `Typography`). One family carries every role on phone, tablet and TV, with hierarchy expressed through the M3 type scale, weight and muted `onSurfaceVariant` color rather than a second typeface. The voice is plain, legible and calm at both pocket and 10-foot distance.

### Hierarchy
- **Headline** (w400; `headlineLarge` 32sp/40sp, `headlineMedium` 28sp/36sp, `headlineSmall` 24sp/32sp): `headlineMedium` is the page-title role in `SenjyaPageHeader` (single line, ellipsized); `headlineSmall` carries the Now Playing track title and TV now-playing title; `headlineLarge` appears only occasionally on large headings and TV surfaces.
- **Title** (`titleLarge` 22sp/28sp w400; `titleMedium` 16sp/24sp w500, 0.15sp tracking; `titleSmall` 14sp/20sp w500, 0.1sp tracking): `titleLarge` for sheet, queue and section-level headers; `titleMedium` for shelf headings, settings card titles and TV item titles; `titleSmall` for poster-card titles, episode-row titles, dialog list labels and overlay titles.
- **Body** (`bodyLarge` 16sp/24sp, 0.5sp; `bodyMedium` 14sp/20sp, 0.25sp; `bodySmall` 12sp/16sp, 0.4sp): `bodyLarge` for list rows, empty and error state messages, dialog options and reader/preview body copy; `bodyMedium` for detail overviews, auth subtitles, settings values, Now Playing artist/album lines and MiniPlayer metadata; `bodySmall` for poster subtitles, header subtitles, episode overviews and captions.
- **Label** (`labelLarge` 14sp/20sp w500, 0.1sp; `labelMedium` 12sp/16sp w500, 0.5sp; `labelSmall` 11sp/16sp w500, 0.5sp): `labelLarge` for button labels (via Material defaults) and reader setting labels; `labelMedium` for video overlay labels, player status and reader chrome; `labelSmall` for seek times, durations and compact status text.

### Named Rule
**The Single Voice Rule.** One system family carries every hierarchy level; do not introduce display or brand fonts. When a title needs more emphasis, step up the type scale or weight before reaching for color; secondary text uses `onSurfaceVariant` (Mauve Gray / Dusk Gray), never a second accent color.

## Layout
Touch layouts use a compact, repeatable rhythm defined in `SenjyaSpacing`: a **20dp** horizontal gutter for lists, grids and header text; page headers with **12dp** vertical padding over a **48dp** minimum height (a 72dp minimum band), pulling to **8dp** on an edge occupied by a 48dp `IconButton`; **24dp** padding around centered empty/error states; **8dp** text padding inside media cards with a **12dp** gap between cards. Grids are adaptive with 20dp content padding and 12dp horizontal/vertical spacing (library and media grids use adaptive cells down to 160dp; home shelves scroll horizontally with 12dp gaps).

Content stays centered and bounded on larger screens: settings columns cap at **640dp**, auth (server connection/login) at **480dp** on mobile and **560dp** on TV, TV settings at **680dp**, and Now Playing at **1200dp**. Observed adaptive thresholds in feature layouts: detail screens switch to side-by-side poster/actions at **>= 480dp** (with a narrow sub-380dp treatment); Now Playing switches to a wide hero at **>= 600dp** and shows inline queue artist text at **>= 840dp** (wide artwork clamps 136–260dp); the video player switches to side-by-side controls at **>= 600dp**.

Phone uses `WindowWidthSizeClass.Compact` for a bottom `NavigationBar` (Home, Downloads, Libraries) and switches to a `NavigationRail` at larger widths; the MiniPlayer stacks in the same column and respects safe-drawing insets. Android TV uses a 10-foot composition: the shell pads **48dp** start/end, **16dp** top and **27dp** bottom with **12dp** spacing, TV Now Playing adds 48dp horizontal / 32dp vertical padding, and the TV player uses 48dp horizontal padding. Every TV interactive element is D-pad focusable with visible focus, Back/Select/media keys and L1/R1 tab switching supported.

### Named Rules
**The 20dp Gutter Rule.** On phone and tablet, lists, grids and header text share a 20dp horizontal gutter; only an edge occupied by a 48dp IconButton may pull back to 8dp. New screens inherit the gutter and header rhythm rather than choosing a new number.

**The 48dp Remote Rule.** On Android TV, keep every focusable control reachable and visibly focused with a D-pad, hold 48dp horizontal safe insets (16dp top, 27dp bottom in the shell), and size text for 10-foot viewing. No interaction may depend on hover or touch-only gestures.

## Elevation & Depth
Depth is **tonal first, restrained lift**. There are no custom shadow tokens: Material 3's default `ElevatedCard`/`Card` elevation is the only shadow, and it exists mainly to lift poster and library cards a step off the background. Most layering comes from tonal surface steps—light Parchment (#FFFBF8) background to Cream (#FFF8F4) surface, dark Charcoal (#141218) background to Smoke (#1E1B24) surface—and from M3 tonal containers such as surfaceContainerHighest for settings and download cards.

Two floating cases break the flat grid deliberately. The MiniPlayer is a full-width `Surface` colored `surfaceVariant` (Lavender Haze light / Mauve Gray dark) with **3dp tonalElevation**, a top `LinearProgressIndicator`, 44dp rounded artwork and horizontal safe-drawing insets. Player and reader chrome float over content: video renders on pure black with white controls, labels and button groups sit in translucent black pills (**70%, 75%, 80%, 85% alpha**) usually shaped with `shapes.medium`, and the detail hero uses a gradient scrim from `background` at 55% to 92% alpha. The reader top bar uses the surface color at **94% alpha**, while streamed comics sit on pure black.

**Shadow Vocabulary:** No custom `box-shadow` tokens exist. Use Material 3 `ElevatedCard`/`Card` default elevation for interactive cards and library tiles; use tonal surface steps for everything else, and translucent black/surface scrims for chrome over media.

### Named Rules
**The Tonal First Rule.** Try background/surface steps and M3 tonal containers before adding shadow or border. Elevation is earned by interactive cards and floating media chrome, not by static text blocks; never invent a custom drop shadow.

**The Chrome Dissolves Rule.** Player and reader chrome floats over content in translucent black or surface pills, and video keeps its background pure black with pure white controls, so artwork and video remain the brightest thing on screen. Opaque control bars belong on lists and settings, not over media.

## Shapes
Rounding is **Material-native**: `SenjyaTheme` does not override `Shapes`, so the M3 defaults apply—extraSmall **4dp**, small **8dp**, medium **12dp**, large **16dp**, extraLarge **28dp**. Inputs (OutlinedTextField) use the 4dp extraSmall corner; FilterChips, album/queue thumbnails, MiniPlayer artwork and small artwork tiles use 8dp small; `ElevatedCard`/`Card` surfaces and most overlay pills use 12dp medium; Now Playing artwork is clipped to 16dp large; the 64dp Now Playing primary play surface uses 28dp extraLarge. M3 buttons take their default full-pill shape, FilterChips use 8dp small, and a handful of round video overlay buttons use `RoundedCornerShape(50)` (full pill). The scrubber thumb and circular icon controls are fully round.

### Named Rule
**The Material-Native Corner Rule.** Corners follow M3 defaults—4dp inputs, 8dp chips and thumbnails, 12dp cards and overlay pills, 16dp large artwork, 28dp only for the large Now Playing play surface—and full pills are reserved for controls (buttons and round overlay buttons). Do not invent intermediate radii or wrap whole content surfaces in extra-large rounded frames.

## Components
**Buttons** are quiet, predictable Material 3 controls. The filled `Button` is the single primary action on a screen (Play, Retry, Connect, Sign in) with Ember as its container in light theme (Ember Glow with Ember Onyx content in dark) and a pill shape; `OutlinedButton` carries secondary actions such as Shuffle all, Download all, Change server and Sign out; `TextButton` handles low-emphasis actions such as Clear filter, Skip credits Dismiss, Back, or dialog confirmation. `IconButton` (48dp touch target, 85 usages across the app) is the default for back, search, favorite, profile and player controls; `FilledIconButton`/`FilledTonalIconButton` appear in episode download and player rows. Disabled states use M3 default content alpha; pressed states use the default ripple; TV buttons and icon buttons show a focus border/scale from `androidx.tv.material3` with `onSurfaceVariant` unfocused borders and `primary` focused borders on fields.

**Chips and Tabs** are compact and stateful. `FilterChip` selects seasons, music tabs, reader options and TV filters; unselected chips sit on Lavender Haze with Ink text, selected chips use the M3 secondaryContainer pair (Plum Veil/Plum Ink light) with a check icon; shapes are 8dp small with 32dp height. `AssistChip` lists genres on detail screens as non-selecting metadata. Music libraries use a `ScrollableTabRow`; the TV shell uses a top `TabRow` (Home, Favorites, Libraries, Search, Settings) switched with the D-pad or L1/R1.

**Media cards (`SenjyaMediaItemCard`)** are the signature shelf object: an `ElevatedCard` with 12dp medium corners, 2:3 portrait artwork for movies/series/books and 1:1 square artwork for albums/tracks, an optional `LinearProgressIndicator` strip directly under the artwork, and an 8dp text block holding a single- or two-line `titleSmall` title over a single-line `bodySmall` onSurfaceVariant subtitle with 2dp between them. Artwork loads through `SenjyaArtworkImage` (Coil `ContentScale.Crop`) with a surfaceVariant placeholder and a 36dp item-type icon tinted onSurfaceVariant while loading, missing or errored. Grids use 12dp gaps; home shelves scroll horizontally and prefer series posters for Continue watching/Next up.

**Page header (`SenjyaPageHeader`)** is the consistent top band: a single-line `headlineMedium` title with optional `bodySmall` onSurfaceVariant subtitle, optional back `IconButton`, optional trailing actions spaced 4dp apart, and an optional profile `AccountCircle` IconButton. Padding is 12dp top/bottom with 48dp minimum height; the start/end edge is 8dp when an icon button sits there and 20dp otherwise.

**State views (`SenjyaLoadingState`, `SenjyaEmptyState`, `SenjyaErrorState`)** are centered and minimal. Loading shows only a `CircularProgressIndicator`; empty shows a single `bodyLarge` message in onSurfaceVariant with 24dp state padding; error shows a `bodyLarge` message in the error color above a filled `Button` retry (plus optional secondary action) with 12dp vertical spacing.

**Inputs and settings** use standard M3 fields and controls. `OutlinedTextField` (4dp corners, Cream field on light) carries labels, placeholders, supporting/error text and keyboard options for server URL, credentials, search and edit-server forms; track/subtitle/language pickers use `ExposedDropdownMenuBox` with `DropdownMenu` items and `RadioButton` selection in the video track dialog. `Switch`, `Checkbox`, `RadioButton`, `Slider` (seek bars, progress, font size) and `HorizontalDivider` keep default M3 styling. Settings are grouped in filled tonal `Card` sections (16dp padding, `titleMedium` section titles, `bodyMedium` rows) with labels and supporting text; error/cleartext warnings use error and error-container colors. Auth and empty/settings forms respect the 480/640dp max widths above.

**Navigation and Mini Player.** On compact phones a bottom `NavigationBar` (Home, Downloads, Libraries, `labelMedium` labels) with the MiniPlayer stacked above it; at larger widths the same destinations become a `NavigationRail` and the MiniPlayer sits in the content column. The MiniPlayer is a full-width surfaceVariant `Surface` with 3dp tonalElevation, a top progress line, 44dp rounded artwork, title/subtitle, and lyrics/next/play `IconButton`s. The TV shell replaces this with a top `TabRow` at 10-foot scale and remote shortcuts.

**Now Playing** is the signature music surface, centered within 1200dp. Album art is clipped to 16dp large (220dp square by default; 136–260dp in the wide >= 600dp hero layout) and the track title is `headlineSmall` over `bodyMedium` onSurfaceVariant artist/album lines. A `Slider` shows position with `labelSmall` elapsed/total times; transport controls place Shuffle, Previous, a raised `Surface` play/pause in the primary color with 28dp extraLarge shape (64dp; 56dp in the compact row), Next and Repeat—active toggles tint with primary and inactive ones with onSurfaceVariant. Queue rows use `titleSmall`/`bodySmall`, 36dp artwork, drag/delete icon buttons where reorder is supported, and a selected row filled with secondaryContainer/onSecondaryContainer.

**Video player overlay** is the media-first opposite of the rest of the app: pure black background, a `PlayerView`, and pure white controls. The top bar groups back and title in a dark translucent pill (`shapes.medium`, black at 75% alpha); bottom controls float in black pills at 70–85% alpha containing control rows, while the seekbar floats directly over the video with dark pills behind only the current and remaining time labels (white at 75–90% alpha). The standalone filled Skip segment button (Skip intro/outro) renders without an outer pill, while the mobile Skip credits + Dismiss group keeps its dark pill per `docs/ui-conventions.md`; skip buttons auto-hide after the controls hide delay when controls are hidden and stay hidden on error. The Next episode prompt sits in a dark pill with a Dismiss `TextButton` and shifts above the control bar when controls are visible (TV Skip credits stacks above it during credits). Track selection opens a standard `AlertDialog` with `RadioButton` rows.

**Reader (mobile only)** uses Readium for EPUB and a zoomable pager for comics. Top chrome is a surface bar at 94% alpha with back, title, TOC and settings `IconButton`s; the bottom status bar shows chapter/page, percentage and clock over a thin Ember progress line. Theme choices are FilterChips for LIGHT (Pure White on Ink), SEPIA (Sepia Paper on Sepia Ink) and DARK (Reader Black on Reader Ash); the settings sheet also exposes font size/family, page-turn, orientation and reading-direction chips, sliders and switches. Comic pages render on pure black with white controls.

**Android TV** uses `androidx.tv.material3` components inside `SenjyaTvTheme` (`SenjyaTheme(darkTheme = true)` + `SenjyaTvDarkColorScheme` mapped from `SenjyaDarkColorScheme`): 10-foot typography, `StandardCardContainer` media cards (`14dp` title top padding to clear the focused `1.1x` scale + `2dp` `primary` border via `senjyaCardBorder()`, centered `subtitle · duration` via `TvCardSubtitle`, filled `CheckCircle` watched badges with `onPrimary` circle backing, and rich TalkBack `tvCardContentDescription`), `paddedBringIntoViewSpec` (`16dp` horizontal shelf margin) on Home/Favorites/Search `LazyRow`s, inline music library `Play all` and icon-only `Shuffle all` header controls, `TabRow` / `Tab` accented via `senjyaTabColors()` and `TabRowDefaults.PillIndicator`, and 48dp/16dp/27dp shell padding. TV detail, login and now-playing screens reuse the same content hierarchy with larger spacing (TV content max 560–680dp) and remote key handling (D-pad, Back, Select, media keys, L1/R1 tabs, X search, Y now playing). The TV launcher banner is `320x180dp` on `#0E1116` with an `#FF8A3D` flame mark. The TV app does not include `feature-reader`.

## Do's and Don'ts

### Do:
- **Do** keep media artwork as the primary source of color; reserve Ember (#E07A38 / #F49A5E in dark) for actions, active playback, progress and focus.
- **Do** use `SenjyaSpacing.ScreenHorizontal` (20dp) for list, grid and header gutters, and 8dp only on header edges occupied by a 48dp icon button.
- **Do** present page-level titles through `SenjyaPageHeader` (`headlineMedium`, optional `bodySmall` subtitle, 12dp vertical padding, 48dp minimum height).
- **Do** use `SenjyaMediaItemCard`/`SenjyaArtworkImage` conventions for shelves and grids: 2:3 posters, 1:1 album art, 8dp card text padding, 12dp gaps, 12dp medium card corners, surfaceVariant placeholder with a 36dp type icon.
- **Do** layer with M3 tonal surfaces first (Parchment→Cream, Charcoal→Smoke, surfaceContainerHighest cards) and rely on default `ElevatedCard` lift plus the 3dp tonalElevation MiniPlayer.
- **Do** float player and reader chrome as translucent dark pills or 94% surface bars over media so video and comics stay the brightest elements.
- **Do** keep Material 3 default shapes (4/8/12/16/28dp) and reserve full pills for buttons and round player overlay controls.
- **Do** use `SenjyaLoadingState`, `SenjyaEmptyState` and `SenjyaErrorState` for centered loading, muted empty, and error-with-retry states, with 24dp padding.
- **Do** on Android TV keep every interactive element D-pad focusable with visible focus, 48dp horizontal safe insets, 10-foot sizing, and Back/Select/media-key support.
- **Do** keep all user-facing strings in string resources and preserve RTL, large-font and TalkBack label support.

### Don't:
- **Don't** introduce neon streaming-service accents, glassmorphism/blur panels, badge clutter, or generic purple as the app's brand color.
- **Don't** add a custom typeface, custom `Shapes`, custom shadow tokens, or use display/hero type roles that the app does not currently define.
- **Don't** fill large surfaces or static headings with Ember; if removing the tint does not clarify an action or active state, remove it.
- **Don't** use raw `Color.Red` for active/favorite/watched/delete states; use `colorScheme.primary` or the error roles.
- **Don't** wrap whole screens or content in extra-large rounded containers or invent intermediate corner radii outside the M3 scale.
- **Don't** put opaque control bars over video or comics; keep video background pure black with white controls and translucent black pills (65–85% alpha).
- **Don't** replace translucent overlay pills with custom drop shadows or elevate static text blocks.
- **Don't** assume `feature-reader` is available on TV; the TV app wraps `SenjyaTvDarkColorScheme` (mapped from `SenjyaDarkColorScheme`) and excludes `feature-reader`.
- **Don't** add new hardcoded dp values where `SenjyaSpacing` already defines the rhythm, or new colors outside the tokens above.
- **Don't** rely on hover or touch-only affordances on TV, and don't shrink TV targets below safe 48dp margins.
