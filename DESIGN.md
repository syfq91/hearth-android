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

<!-- impeccable:design-map -->
Name: Senjya Android
Colors: primary: coral-sun #FF8A65; tertiary: dusk-focus #FFD166; neutral: dusk-bg #140F2A; semantic: dusk-success #6FD6A8; primary: crimson-sun #B8353F; neutral: dusk-surface #1E1740 (+6 more in the sidecar)
Fonts: Outfit (display-large, headline-large, headline-medium, headline-small, title-large, title-medium, title-small, body-large, body-medium, body-small, label-large, label-medium, label-small)
Type sizes: display-large 32sp, headline-large 32sp, headline-medium 24sp, headline-small 20sp, title-large 20sp, title-medium 16sp, title-small 14sp, body-large 16sp, body-medium 14sp (+4 more in the frontmatter)
Spacing: xs 4dp, sm 8dp, md 12dp, lg 16dp, xl 24dp, xxl 32dp, xxxl 48dp, screen-horizontal 16dp, screen-horizontal-expanded 24dp, min-touch-target 44dp, progress-bar-height 4dp
Radius: extra-small 4dp, small 8dp, medium 12dp, large 20dp, pill 999dp
North Star: "The Dusk Horizon"
Rules:
- The Artwork Is the Color Rule. Posters, album covers, and book jackets supply the chroma; chrome stays in dusk or dawn neutrals with one accent per theme.
- The Always-Dark Player Rule. Video playback always wraps in `SenjyaTheme(darkTheme = true)` with black background and translucent dark control pills so playback never glares in Light mode.
- The Focus Visibility Rule. Never remove focus indicators; TV and keyboard/gamepad focus always show a `2dp` `--focus` ring (`#FFD166` dark / `#2E1F66` light).
Don't:
- Don't reintroduce the retired ember/charcoal/Roboto palette or hardcode hex values in feature modules.
- Don't switch TV tabs or destinations on passive focus loss from Settings/Search (keep `Tab.onFocus` guarded by `isMainDestinationSelected`).
- Don't put light-mode chrome over video playback or replace `SenjyaArtworkImage` placeholders with unrequested raster artwork.
- Don't stretch phone bottom bars onto tablets or TV, or drop TV safe margins below `48dp`.
Components (12): SenjyaLogo, SenjyaPageHeader, SenjyaMediaItemCard, SenjyaArtworkImage, SenjyaStateViews, Buttons & Inputs, Primary Button, Outlined Button, Media Item Card, Outlined Input, Senjya Logo, Video Overlay Pill
Map: core-ui/FONT_LICENSE_OUTFIT.txt
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaTheme.kt
Map: core-ui/src/main/res/font/
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/theme/SenjyaSpacing.kt
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaLogo.kt
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaPageHeader.kt
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaMediaItemCard.kt
Map: core-ui/src/main/kotlin/com/senjya/android/core/ui/components/SenjyaArtworkImage.kt
Full: .impeccable/design-full.md (read a section when you need its detail)
