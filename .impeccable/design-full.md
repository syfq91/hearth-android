---
name: Senjya Android
description: A dusk-lit, content-first native Android client (phone, tablet, TV, Auto) for the user's own Senjya media server.
colors:
  dusk-bg: "#2A2430"
  dusk-surface: "#342D3B"
  dusk-surface-raised: "#403748"
  dusk-border: "#4F4559"
  dusk-border-strong: "#95889F"
  dusk-text: "#FFF4EA"
  dusk-text-muted: "#CDBFD3"
  coral-sun: "#FFB3A7"
  dusk-on-accent: "#2A2430"
  dusk-focus: "#FFE0A3"
  dusk-success: "#8FDDB8"
  dusk-warning: "#FFE0A3"
  dusk-danger: "#FF9CAA"
  dawn-bg: "#FFF8F1"
  dawn-surface: "#FFFFFF"
  dawn-surface-raised: "#F6EAF0"
  dawn-border: "#EADDE2"
  dawn-border-strong: "#8F7F8E"
  dawn-text: "#5B4668"
  dawn-text-muted: "#6E5C78"
  crimson-sun: "#7A5E86"
  dawn-on-accent: "#FFFFFF"
  dawn-focus: "#5B4668"
  dawn-success: "#1F6E50"
  dawn-warning: "#805300"
  dawn-danger: "#A52A45"
  brand-tile: "#8E7299"
  brand-sun: "#FFE0A3"
  brand-horizon: "#FFB3A7"
  pure-black: "#000000"
  pure-white: "#FFFFFF"
typography:
  display-large:
    fontFamily: "Outfit, sans-serif"
    fontSize: "32sp"
    fontWeight: 600
    lineHeight: "38sp"
    letterSpacing: "-0.01sp"
  headline-large:
    fontFamily: "Outfit, sans-serif"
    fontSize: "32sp"
    fontWeight: 600
    lineHeight: "38sp"
    letterSpacing: "0sp"
  headline-medium:
    fontFamily: "Outfit, sans-serif"
    fontSize: "24sp"
    fontWeight: 600
    lineHeight: "29sp"
    letterSpacing: "0sp"
  headline-small:
    fontFamily: "Outfit, sans-serif"
    fontSize: "20sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "0sp"
  title-large:
    fontFamily: "Outfit, sans-serif"
    fontSize: "20sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "0sp"
  title-medium:
    fontFamily: "Outfit, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
  title-small:
    fontFamily: "Outfit, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "18sp"
    letterSpacing: "0.1sp"
  body-large:
    fontFamily: "Outfit, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
    letterSpacing: "0sp"
  body-medium:
    fontFamily: "Outfit, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "21sp"
    letterSpacing: "0sp"
  body-small:
    fontFamily: "Outfit, sans-serif"
    fontSize: "12sp"
    fontWeight: 400
    lineHeight: "18sp"
    letterSpacing: "0.1sp"
  label-large:
    fontFamily: "Outfit, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
  label-medium:
    fontFamily: "Outfit, sans-serif"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.2sp"
  label-small:
    fontFamily: "Outfit, sans-serif"
    fontSize: "11sp"
    fontWeight: 500
    lineHeight: "15sp"
    letterSpacing: "0.2sp"
rounded:
  extra-small: "4dp"
  small: "8dp"
  medium: "12dp"
  large: "20dp"
  pill: "999dp"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "24dp"
  xxl: "32dp"
  xxxl: "48dp"
  screen-horizontal: "16dp"
  screen-horizontal-expanded: "24dp"
  min-touch-target: "44dp"
  progress-bar-height: "4dp"
components:
  button-primary:
    backgroundColor: "{colors.coral-sun}"
    textColor: "{colors.dusk-on-accent}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  button-primary-light:
    backgroundColor: "{colors.crimson-sun}"
    textColor: "{colors.dawn-on-accent}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  button-outlined:
    backgroundColor: "transparent"
    textColor: "{colors.dusk-text}"
    typography: "{typography.label-large}"
    rounded: "{rounded.pill}"
    padding: "0 24dp"
    height: "40dp"
  card-media:
    backgroundColor: "{colors.dusk-surface}"
    textColor: "{colors.dusk-text}"
    typography: "{typography.title-small}"
    rounded: "{rounded.medium}"
    padding: "8dp"
  card-media-light:
    backgroundColor: "{colors.dawn-surface}"
    textColor: "{colors.dawn-text}"
    typography: "{typography.title-small}"
    rounded: "{rounded.medium}"
    padding: "8dp"
  input-outlined:
    backgroundColor: "{colors.dusk-surface}"
    textColor: "{colors.dusk-text}"
    typography: "{typography.body-large}"
    rounded: "{rounded.small}"
    padding: "16dp"
    height: "56dp"
  state-view:
    backgroundColor: "transparent"
    textColor: "{colors.dusk-text-muted}"
    typography: "{typography.body-large}"
    padding: "24dp"
  logo-mark:
    rounded: "{rounded.large}"
    size: "32dp"
  overlay-pill:
    backgroundColor: "rgba(0, 0, 0, 0.75)"
    textColor: "{colors.pure-white}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.medium}"
    padding: "8dp 12dp"
---

# Design System: Senjya Android

## Overview
**Creative North Star: "The Dusk Horizon"**

Senjya comes from *senja*, Malay for dusk: a dusty mauve evening sky, a warm sun, and a calm horizon. Dark is the default theme because media is mostly watched in the dark, while Light brings a warm cream counterpart for daytime reading and browsing. Across phone, tablet, Android TV, and Android Auto, the UI recedes behind posters, album covers, and book jackets so the user's own library remains the visual focus.

Typography uses self-hosted **Outfit** (Regular 400, Medium 500, SemiBold 600; SIL OFL 1.1 in `core-ui/FONT_LICENSE_OUTFIT.txt`), giving headings and the lowercase `senjya` wordmark a clean geometric warmth while keeping body copy legible offline. Focus states are unmistakable on every form factor: a `2dp` warm gold ring (`#FFE0A3`) in dark mode and dusty plum (`#5B4668`) in light mode, offset `2dp` outside cards and interactive controls.

**Key Characteristics:**
- Flat dusty-mauve dusk dark theme (`#2A2430` / `#342D3B` / `#403748`) with soft coral accent (`#FFB3A7`); warm cream light theme (`#FFF8F1` / `#FFFFFF` / `#F6EAF0`) with dusty plum accent (`#7A5E86`).
- Self-hosted **Outfit** font family across display/headline and wordmark (`600`), with Material 3 body/label defaults (`FontFamily.Default`).
- Consistent `8dp` controls, `12dp` cards, and `20dp` dialogs, with `4dp` accent progress bars on media cards.
- Unmistakable `2dp` focus ring (`#FFE0A3` dark / `#5B4668` light) with `2dp` offset on both TV (`senjyaCardBorder()`) and mobile (`Modifier.senjyaFocusRing`).
- Material vector icons for artwork placeholders (`Movie`, `Tv`, `Album`, `MenuBook`, `Person`) and empty/error states (`VideoLibrary`, `SearchOff`, `CloudOff`).
- Video player always renders dark regardless of mobile theme mode; EPUB reader light/dark themes align to the dusk/dawn tokens.

## Colors
Tokens are defined in `core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaTheme.kt` and exposed via `MaterialTheme.colorScheme` plus `SenjyaThemeTokens.colors` (`SenjyaSemanticColors`).

### Dark (default)
- **Dusk Background** (`#2A2430`): App and screen background.
- **Dusk Surface** (`#342D3B`): Cards, navigation bars, menus, and sheets.
- **Dusk Surface Raised** (`#403748`): Hover, selected rows, and elevated tonal containers.
- **Dusk Border / Strong** (`#4F4559` / `#95889F`): Decorative dividers and control outlines.
- **Dusk Text / Muted** (`#FFF4EA` / `#CDBFD3`): Primary text and metadata/captions.
- **Accent / On Accent** (`#FFB3A7` / `#2A2430`): Primary buttons, links, active tabs, and progress bars.
- **Semantic** (`focus` `#FFE0A3`, `success` `#8FDDB8`, `warning` `#FFE0A3`, `danger` `#FF9CAA`).

### Light
- **Light Background** (`#FFF8F1`): App and screen background.
- **Light Surface** (`#FFFFFF`): Cards, menus, and sheets.
- **Light Surface Raised** (`#F6EAF0`): Hover, selected rows, and tonal containers.
- **Light Border / Strong** (`#EADDE2` / `#8F7F8E`): Decorative dividers and control outlines.
- **Light Text / Muted** (`#5B4668` / `#6E5C78`): Primary text and metadata/captions.
- **Accent / On Accent** (`#7A5E86` / `#FFFFFF`): Primary buttons, links, active tabs, and progress bars.
- **Semantic** (`focus` `#5B4668`, `success` `#1F6E50`, `warning` `#805300`, `danger` `#A52A45`).

### Brand-only
- Flat solid colours: **Tile** (`#8E7299`), **Sun** (`#FFE0A3`), and **Horizon** (`#FFB3A7`) — reserved strictly for `senjya_logo_mark.xml`, adaptive icons, and `tv_banner.xml`.

### Named Rules
**The Artwork Is the Color Rule.** Posters, album covers, and book jackets supply the chroma; chrome stays in dusk or dawn neutrals with one accent per theme.
**The Always-Dark Player Rule.** Video playback always wraps in `SenjyaTheme(darkTheme = true)` with black background and translucent dark control pills so playback never glares in Light mode.
**The Focus Visibility Rule.** Never remove focus indicators; TV and keyboard/gamepad focus always show a `2dp` `--focus` ring (`#FFE0A3` dark / `#5B4668` light).

## Typography
**Display / Headings / Body / Labels:** `OutfitFontFamily` (`R.font.outfit_regular`, `R.font.outfit_medium`, `R.font.outfit_semibold`), bundled offline in `core-ui/src/main/res/font/`.

- **Headings & Wordmark** (`600` SemiBold, `1.2` line height): Page titles, section headers, and lowercase `senjya` wordmark (`-0.01em` tracking).
- **Titles & Labels** (`500` Medium): Card titles, tabs, buttons, navigation labels, and metadata chips.
- **Body** (`400` Normal, `1.5` line height): Descriptions, settings rows, and state messages.

## Layout
Spacing tokens live in `core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaSpacing.kt`:
- Scale: `4dp` (`Xs`), `8dp` (`Sm`), `12dp` (`Md`), `16dp` (`Lg`), `24dp` (`Xl`), `32dp` (`Xxl`), `48dp` (`Xxxl`).
- Mobile margins: `16dp` (`ScreenHorizontal`) compact, `24dp` (`ScreenHorizontalExpanded`) expanded; bottom navigation on compact width, navigation rail on expanded width.
- Touch targets: at least `44dp` (`MinTouchTarget`) / `48dp` on headers (`HeaderMinHeight`).
- TV shell: 10-foot layout with `48dp` horizontal safe margins, `16dp` top, `27dp` bottom, horizontal `SenjyaLogo` leading the header bar.

## Elevation & Depth
Flat tonal layering using Material 3 surface containers (`surface` → `surfaceContainer` → `surfaceContainerHigh` / `surfaceRaised`) rather than heavy drop shadows. Media and video overlays use translucent black pills (`rgba(0, 0, 0, 0.75)`) floating directly over artwork or video.

## Shapes
Defined in `SenjyaShapes`:
- `extraSmall` `4dp`, `small` `8dp` (controls, inputs, chips), `medium` `12dp` (media cards, surfaces), `large` / `extraLarge` `20dp` (dialogs, sheets), full pill (`999dp`) for buttons and TV tab indicators.

## Components
- **`SenjyaLogo`** (`core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaLogo.kt`): Brand mark (`senjya_logo_mark.xml`) plus lowercase `senjya` Outfit SemiBold wordmark in `HORIZONTAL` (TV shell header, mobile Home mark) and `STACKED` (splash, login, server connection) layouts.
- **`SenjyaPageHeader`** (`core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaPageHeader.kt`): `headlineMedium` title, optional `subtitle`, optional back button or `leadingContent`, `trailingActions`, and `onProfileClick`.
- **`SenjyaMediaItemCard`** (`core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaMediaItemCard.kt`): `Card` (`12dp` radius) with `Modifier.senjyaFocusRing`, `SenjyaArtworkImage`, `4dp` accent progress bar, title, and muted single-line subtitle.
- **`SenjyaArtworkImage`** (`core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaArtworkImage.kt`): Loads artwork via Coil with Material vector icon placeholders (`Movie`, `Tv`, `Album`, `MenuBook`, `Person` at `36dp` tinted `onSurfaceVariant` on `surfaceVariant`). `artworkAspectRatio`: `1:1` for `ALBUM`/`TRACK`, `16:9` for `EPISODE`, `2:3` otherwise.
- **`SenjyaStateViews`** (`core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaStateViews.kt`): `SenjyaLoadingState` spinner, `SenjyaEmptyState` (`Icons.Outlined.VideoLibrary`; search uses `Icons.Filled.SearchOff`), and `SenjyaErrorState` (`Icons.Filled.CloudOff` + retry button).
- **Buttons & Inputs**: Material 3 filled primary (`coral-sun` dark / `crimson-sun` light), outlined secondary (`border-strong`), and outlined text fields (`8dp` radius).
- **Launcher Icons & Banner**: Adaptive icons (`ic_launcher`, `ic_launcher_round`, Android 13+ monochrome `ic_launcher_monochrome`) and vector `app-tv/src/main/res/drawable/tv_banner.xml` sourced from `../senjya-design/android/res/`.

## Do's and Don'ts
### Do:
- **Do** use `MaterialTheme.colorScheme` and `SenjyaThemeTokens.colors` exclusively — no raw `Color(0x...)` outside `SenjyaTheme.kt`.
- **Do** keep `System` as the mobile default theme mode (`System` / `Dark` / `Light`) and keep TV and mobile video player dark-only.
- **Do** keep `core-ui/FONT_LICENSE_OUTFIT.txt` alongside the bundled Outfit fonts.
- **Do** use `16:9` for episode cards, `1:1` for music covers, and `2:3` for movies, series, and books.
- **Do** preserve the `2dp` `--focus` outline (`#FFE0A3` dark / `#5B4668` light) on every D-pad or keyboard-focusable card and control.

### Don't:
- **Don't** reintroduce the retired ember/charcoal/Roboto palette or hardcode hex values in feature modules.
- **Don't** switch TV tabs or destinations on passive focus loss from Settings/Search (keep `Tab.onFocus` guarded by `isMainDestinationSelected`).
- **Don't** put light-mode chrome over video playback or replace `SenjyaArtworkImage` placeholders with unrequested raster artwork.
- **Don't** stretch phone bottom bars onto tablets or TV, or drop TV safe margins below `48dp`.
