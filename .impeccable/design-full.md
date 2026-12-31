---
name: Senjya Android
description: A dusk-lit, content-first native Android client (phone, tablet, TV, Auto) for the user's own Senjya media server.
colors:
  dusk-bg: "#140F2A"
  dusk-surface: "#1E1740"
  dusk-surface-raised: "#2A2155"
  dusk-border: "#3A2F6B"
  dusk-border-strong: "#756AAE"
  dusk-text: "#FFF1E0"
  dusk-text-muted: "#BDB3D9"
  coral-sun: "#FF8A65"
  dusk-on-accent: "#140F2A"
  dusk-focus: "#FFD166"
  dusk-success: "#6FD6A8"
  dusk-warning: "#FFD166"
  dusk-danger: "#FF7A8A"
  dawn-bg: "#FFF4E6"
  dawn-surface: "#FFFFFF"
  dawn-surface-raised: "#FFE8CC"
  dawn-border: "#E8D5BC"
  dawn-border-strong: "#93806A"
  dawn-text: "#2E1F66"
  dawn-text-muted: "#655A86"
  crimson-sun: "#B8353F"
  dawn-on-accent: "#FFFFFF"
  dawn-focus: "#2E1F66"
  dawn-success: "#17694A"
  dawn-warning: "#805300"
  dawn-danger: "#A51D3A"
  brand-sky-top: "#2E1F66"
  brand-sky-bottom: "#8A2F6B"
  brand-sun-top: "#FFD166"
  brand-sun-bottom: "#FF5A5F"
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

Senjya comes from *senja*, Malay for dusk: an indigo evening sky, a warm setting sun, and a calm horizon. Dark is the default theme because media is mostly watched in the dark, while Light brings a warm dawn-cream counterpart for daytime reading and browsing. Across phone, tablet, Android TV, and Android Auto, the UI recedes behind posters, album covers, and book jackets so the user's own library remains the visual focus.

Typography uses self-hosted **Outfit** (Regular 400, Medium 500, SemiBold 600; SIL OFL 1.1 in `core-ui/FONT_LICENSE_OUTFIT.txt`), giving headings and the lowercase `senjya` wordmark a clean geometric warmth while keeping body copy legible offline. Focus states are unmistakable on every form factor: a `2dp` warm gold ring (`#FFD166`) in dark mode and deep dusk indigo (`#2E1F66`) in light mode, offset `2dp` outside cards and interactive controls.

**Key Characteristics:**
- Dusk indigo dark theme (`#140F2A` / `#1E1740` / `#2A2155`) with coral sun accent (`#FF8A65`); warm dawn light theme (`#FFF4E6` / `#FFFFFF` / `#FFE8CC`) with crimson sun accent (`#B8353F`).
- Self-hosted **Outfit** font family across all roles (`400` body, `500` labels/titles, `600` headings/wordmark).
- Consistent `8dp` controls, `12dp` cards, and `20dp` dialogs, with `4dp` accent progress bars on media cards.
- Unmistakable `2dp` focus ring (`#FFD166` dark / `#2E1F66` light) with `2dp` offset on both TV (`senjyaCardBorder()`) and mobile (`Modifier.senjyaFocusRing`).
- Material vector icons for artwork placeholders (`Movie`, `Tv`, `Album`, `MenuBook`, `Person`) and empty/error states (`VideoLibrary`, `SearchOff`, `CloudOff`).
- Video player always renders dark regardless of mobile theme mode; EPUB reader light/dark themes align to the dusk/dawn tokens.

## Colors
Tokens are defined in `core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaTheme.kt` and exposed via `MaterialTheme.colorScheme` plus `SenjyaThemeTokens.colors` (`SenjyaSemanticColors`).

### Dark (default)
- **Dusk Background** (`#140F2A`): App and screen background.
- **Dusk Surface** (`#1E1740`): Cards, navigation bars, menus, and sheets.
- **Dusk Surface Raised** (`#2A2155`): Hover, selected rows, and elevated tonal containers.
- **Dusk Border / Strong** (`#3A2F6B` / `#756AAE`): Decorative dividers and control outlines.
- **Dusk Text / Muted** (`#FFF1E0` / `#BDB3D9`): Primary text and metadata/captions.
- **Coral Sun / On Accent** (`#FF8A65` / `#140F2A`): Primary buttons, links, active tabs, and progress bars.
- **Semantic** (`focus` `#FFD166`, `success` `#6FD6A8`, `warning` `#FFD166`, `danger` `#FF7A8A`).

### Light
- **Dawn Background** (`#FFF4E6`): App and screen background.
- **Dawn Surface** (`#FFFFFF`): Cards, menus, and sheets.
- **Dawn Surface Raised** (`#FFE8CC`): Hover, selected rows, and tonal containers.
- **Dawn Border / Strong** (`#E8D5BC` / `#93806A`): Decorative dividers and control outlines.
- **Dawn Text / Muted** (`#2E1F66` / `#655A86`): Primary text and metadata/captions.
- **Crimson Sun / On Accent** (`#B8353F` / `#FFFFFF`): Primary buttons, links, active tabs, and progress bars.
- **Semantic** (`focus` `#2E1F66`, `success` `#17694A`, `warning` `#805300`, `danger` `#A51D3A`).

### Brand-only
- **Sky gradient** (`#2E1F66` to `#8A2F6B`) and **Sun gradient** (`#FFD166` to `#FF5A5F`): reserved strictly for `senjya_logo_mark.xml`, adaptive icons, and `tv_banner.xml`.

### Named Rules
**The Artwork Is the Color Rule.** Posters, album covers, and book jackets supply the chroma; chrome stays in dusk or dawn neutrals with one accent per theme.
**The Always-Dark Player Rule.** Video playback always wraps in `SenjyaTheme(darkTheme = true)` with black background and translucent dark control pills so playback never glares in Light mode.
**The Focus Visibility Rule.** Never remove focus indicators; TV and keyboard/gamepad focus always show a `2dp` `--focus` ring (`#FFD166` dark / `#2E1F66` light).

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
- **Launcher Icons & Banner**: Adaptive icons (`ic_launcher`, `ic_launcher_round`, Android 13+ monochrome `ic_launcher_monochrome`) and vector `app-tv/src/main/res/drawable/tv_banner.xml` sourced from `../senjya-design/senjya/android/res/`.

## Do's and Don'ts
### Do:
- **Do** use `MaterialTheme.colorScheme` and `SenjyaThemeTokens.colors` exclusively — no raw `Color(0x...)` outside `SenjyaTheme.kt`.
- **Do** keep `System` as the mobile default theme mode (`System` / `Dark` / `Light`) and keep TV and mobile video player dark-only.
- **Do** keep `core-ui/FONT_LICENSE_OUTFIT.txt` alongside the bundled Outfit fonts.
- **Do** use `16:9` for episode cards, `1:1` for music covers, and `2:3` for movies, series, and books.
- **Do** preserve the `2dp` `--focus` outline (`#FFD166` dark / `#2E1F66` light) on every D-pad or keyboard-focusable card and control.

### Don't:
- **Don't** reintroduce the retired ember/charcoal/Roboto palette or hardcode hex values in feature modules.
- **Don't** switch TV tabs or destinations on passive focus loss from Settings/Search (keep `Tab.onFocus` guarded by `isMainDestinationSelected`).
- **Don't** put light-mode chrome over video playback or replace `SenjyaArtworkImage` placeholders with unrequested raster artwork.
- **Don't** stretch phone bottom bars onto tablets or TV, or drop TV safe margins below `48dp`.
