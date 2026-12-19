# Release Checklist (`docs/release-checklist.md`)

Distribution target: **F-Droid and direct sideload** (per `docs/decisions.md`).

---

## 1. Versioning

- Both `app-mobile` and `app-tv` currently default to (overridable via `-PhearthVersionCode` / `-PhearthVersionName` in CI):
  - `versionCode = 1`
  - `versionName = "0.1.0"`
- Application IDs are `com.hearth.android` (mobile) and `com.hearth.android.tv` (TV).
- The GitHub Actions release workflow (`.github/workflows/release.yml`) publishes signed ABI-split APKs (`hearth-mobile-<version>-<abi>.apk`, `hearth-tv-<version>-<abi>.apk`) and `SHA256SUMS.txt` to GitHub Releases on `v*` tags.

---

## 2. Signing Setup (No Keys Committed)

- `.gitignore` excludes `*.jks`, `*.keystore`, and `keystore.properties`.
- `app-mobile/build.gradle.kts` and `app-tv/build.gradle.kts` configure `signingConfigs.release` automatically when either:
  1. An untracked root `keystore.properties` exists with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`, **or**
  2. Environment variables `HEARTH_KEYSTORE_PATH`, `HEARTH_KEYSTORE_PASSWORD`, `HEARTH_KEY_ALIAS`, and `HEARTH_KEY_PASSWORD` are set.
- When none are set, `./gradlew assembleRelease` produces unsigned release APKs (suitable for CI verification and F-Droid signing).
- **Action needed from user before distributing:** Provide or configure your release keystore (`keystore.properties` or env vars) to produce signed release APKs.

---

## 3. F-Droid & Sideload Checklist

- [x] **No proprietary blobs:** `readium-lcp` is excluded; CBR uses Hearth server-side `/books/{id}/pages/{n}` instead of a proprietary unrar native library.
- [x] **No telemetry / analytics:** No telemetry is sent; external requests occur only to `api.github.com` / `github.com` for app updates when the user taps **Check for updates** or enables **Auto-check updates daily** (off by default).
- [x] **In-app update verification:** Both apps declare `REQUEST_INSTALL_PACKAGES` and a scoped `FileProvider` (`cache/updates/`). `GitHubAppUpdateRepository` enforces HTTPS host allowlisting, sanitizes filenames/paths, and verifies SHA-256 against `SHA256SUMS.txt` when present. Note: F-Droid builds typically strip self-updaters or disable `REQUEST_INSTALL_PACKAGES`.
- [x] **ABI splits + R8:** `splits.abi` (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, `isUniversalApk = true`), `isMinifyEnabled = true`, and `isShrinkResources = true` enabled for `release`.
- [x] **TV Leanback & mobile manifests:** Separate `app-mobile` and `app-tv` APKs with `tv_banner.xml` and `LEANBACK_LAUNCHER` on TV.
- [ ] **Fastlane / F-Droid metadata:** Add `fastlane/metadata/android/` (short/full description, screenshots, icon) when submitting the F-Droid RFP.
- [ ] **Signed release candidate:** Sign with the user's release keystore before publishing.

---

## 4. Third-Party License Notices

Ship or link these notices with distributed APKs:

| Component | Version | License | Notes |
|---|---|---|---|
| **AndroidX Media3** (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-session`, `media3-ui`, `media3-datasource-okhttp`) | `1.11.1` | Apache License 2.0 | Standard AndroidX dependency |
| **libass-android (`ass-media`)** (`io.github.peerless2012:ass-media`) | `0.5.1` | MIT (wrapper); bundles native `libass` (ISC), `freetype` (FTL/GPLv2), `harfbuzz` (Old MIT), `fribidi` (LGPL-2.1) | Dynamically linked `.so` (`libass.so`, `libasskt.so`) |
| **Readium Kotlin Toolkit** (`readium-shared`, `readium-streamer`, `readium-navigator`, `readium-adapter-pdfium`) | `3.1.2` | BSD 3-Clause | `app-mobile` only; `readium-adapter-pdfium` wraps PDFium (BSD 3-Clause) |
