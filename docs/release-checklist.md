# Release Checklist (`docs/release-checklist.md`)

Distribution target: **GitHub Releases (direct sideload)** (per `docs/decisions.md`).

---

## 1. Versioning

- Both `app-mobile` and `app-tv` currently default to (overridable via `-PsenjyaVersionCode` / `-PsenjyaVersionName` in CI):
  - `versionCode = 1`
  - `versionName = "1.0.0"`
- Application IDs are `com.senjya.android` (mobile) and `com.senjya.android.tv` (TV).
- The GitHub Actions release workflow (`.github/workflows/release.yml`) publishes signed ABI-split APKs (`senjya-mobile-<version>-<abi>.apk`, `senjya-tv-<version>-<abi>.apk`) and `SHA256SUMS.txt` to GitHub Releases on `v*` tags.

---

## 2. Signing Setup (No Keys Committed)

- `.gitignore` excludes `*.jks`, `*.keystore`, and `keystore.properties`.
- `app-mobile/build.gradle.kts` and `app-tv/build.gradle.kts` configure `signingConfigs.release` automatically when either:
  1. An untracked root `keystore.properties` exists with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`, **or**
  2. Environment variables `SENJYA_KEYSTORE_PATH`, `SENJYA_KEYSTORE_PASSWORD`, `SENJYA_KEY_ALIAS`, and `SENJYA_KEY_PASSWORD` are set.
- When none are set, `./gradlew assembleRelease` produces unsigned release APKs (suitable for CI verification).
- **Action needed from user before distributing:** Provide or configure your release keystore (`keystore.properties` or env vars) to produce signed release APKs.

---

## 3. GitHub Releases & Sideload Checklist

- [x] **No proprietary blobs:** `readium-lcp` is excluded; CBR uses Senjya server-side `/books/{id}/pages/{n}` instead of a proprietary unrar native library.
- [x] **No telemetry / analytics:** No telemetry is sent; external requests occur only to `api.github.com` / `github.com` for app updates when the user taps **Check for updates** or enables **Auto-check updates daily** (off by default).
- [x] **In-app update verification:** Both apps declare `REQUEST_INSTALL_PACKAGES` and a scoped `FileProvider` (`cache/updates/`). `GitHubAppUpdateRepository` enforces HTTPS host allowlisting, sanitizes filenames/paths, and verifies SHA-256 against `SHA256SUMS.txt` when present.
- [x] **ABI splits + R8:** `splits.abi` (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, `isUniversalApk = true`), `isMinifyEnabled = true`, and `isShrinkResources = true` enabled for `release`.
- [x] **TV Leanback & mobile manifests:** Separate `app-mobile` and `app-tv` APKs with `tv_banner.xml` and `LEANBACK_LAUNCHER` on TV.
- [ ] **Signed release candidate:** Sign with the user's release keystore before publishing.

---

## 4. Third-Party License Notices

Ship or link these notices with distributed APKs:

| Component | Version | License | Notes |
|---|---|---|---|
| **AndroidX Media3** (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-session`, `media3-ui`, `media3-datasource-okhttp`) | `1.11.2` | Apache License 2.0 | Standard AndroidX dependency |
| **libass-android (`ass-media`)** (`io.github.peerless2012:ass-media`) | `0.5.1` | MIT (wrapper); bundles native `libass` (ISC), `freetype` (FTL/GPLv2), `harfbuzz` (Old MIT), `fribidi` (LGPL-2.1) | Dynamically linked `.so` (`libass.so`, `libasskt.so`) |
| **Readium Kotlin Toolkit** (`readium-shared`, `readium-streamer`, `readium-navigator`, `readium-adapter-pdfium`) | `3.4.0` | BSD 3-Clause | `app-mobile` only; `readium-adapter-pdfium` wraps PDFium (BSD 3-Clause) |
| **Outfit Font** (`outfit_regular.ttf`, `outfit_medium.ttf`, `outfit_semibold.ttf`) | static TTF | SIL Open Font License 1.1 | Bundled in `core-ui/src/main/res/font/`; license in `core-ui/FONT_LICENSE_OUTFIT.txt` |
