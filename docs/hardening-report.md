# Hardening Report (`docs/hardening-report.md`)

Verification and hardening results for Phase 7.

---

## 7.1 Error and Offline States

### Checks Run
- Audited all network-calling repositories (`core-api`) and error/retry UI across `feature-library`, `feature-video`, `feature-music`, `feature-reader`, `feature-settings`, `app-mobile`, and `app-tv`.
- Added `HearthNetworkErrorMapper` (`core-api`) + `HearthNetworkErrorMapperTest` mapping `UnknownHostException` / `ConnectException` / `SocketTimeoutException` / `NoRouteToHostException` (server unreachable), `SSLException` (TLS error), HTTP `401` (session expired), HTTP `404` / `FileNotFoundException` (missing item/file), HTTP `503` (server busy), and cleartext policy blocks into clear user-facing messages.

### Issues Found & Fixed
1. **Missing retry on `TvSearchScreen` error state**: Added a `Retry` button (`onSearchSubmitted`) when `SearchResultState.Error` is displayed.
2. **Missing retry on `NowPlayingScreen` error state**: Added `NowPlayingViewModel.retryLastAlbum()` and a `Retry` button in `NowPlayingScreen` (wired in `MainActivity`).
3. **Raw HTTP/socket exceptions across `core-api` repositories**: Wired `HearthNetworkErrorMapper` into `HearthBookRepository`, `HearthLibraryRepository`, `HearthLibraryItemsRepository`, `HearthHomeRepository`, `HearthDetailRepository`, `HearthSearchRepository`, `HearthMusicRepository`, and `HearthPlaybackRepository` so missing files (`404`), expired sessions (`401`), busy transcoding (`503`), TLS errors, cleartext blocks, and unreachable server errors surface clear user-facing messages.

---

## 7.2 Performance

### Checks Run
- **Cold startup (`M2101K7BG` / `MZO7IJ7LQO7LIFIR`, debug build):** `am start -W -n com.hearth.android/.MainActivity` reported `LaunchState: COLD`, `TotalTime: 3010 ms`, `WaitTime: 3014 ms`.
- **Memory (`M2101K7BG`, debug build):** `dumpsys meminfo com.hearth.android` reported `TOTAL PSS: 147,017 KB` (`Java Heap: 32,032 KB`, `Native Heap: 9,436 KB`, `Code: 83,936 KB`).
- **Scroll & image caching audit:** Checked all `LazyColumn`, `LazyRow`, and `LazyVerticalGrid` call sites across `feature-*` and `app-*` for stable `key` lambdas and verified `HearthImageLoaderModule` (`MemoryCache` + `DiskCache` caps).
- **APK size & native libraries:** Inspected `app-mobile` and `app-tv` debug APKs (`libass.so`, `libasskt.so`, `libpdfium.cr.so`, `libpdfiumandroid.so`, `libc++_shared.so`, `libandroidx.graphics.path.so` across 4 ABIs).

### Issues Found & Fixed
1. **Un-split universal APKs:** Enabled `splits.abi` (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, `isUniversalApk = true`) in `app-mobile/build.gradle.kts` and `app-tv/build.gradle.kts`:
   - `app-mobile` debug: universal `62M` -> `arm64-v8a` `39M`, `armeabi-v7a` `36M`, `x86_64` `38M`, `x86` `38M`.
   - `app-tv` debug: universal `42M` -> `arm64-v8a` `31M`, `armeabi-v7a` `29M`, `x86_64` `31M`, `x86` `31M`.
2. **Comic reader `ImageLoader` disposal:** Added `DisposableEffect(imageLoader) { onDispose { imageLoader.shutdown() } }` in `ComicPageReader` (`BookReaderScreen.kt`) so its dedicated `ImageLoader` is released when leaving the reader.

---

## 7.3 Accessibility

### Checks Run
- **TalkBack labels:** Audited `contentDescription = null` usages across `core-ui`, `feature-*`, `app-mobile`, and `app-tv`.
- **RTL & large font sizes:** Verified `android:supportsRtl="true"` in both `app-mobile/AndroidManifest.xml` and `app-tv/AndroidManifest.xml`, checked for any `Absolute` layout/alignment usages (none found), and added `AccessibilityScreenshotTest.homeLargeFontAndRtl` (`fontScale = 1.5f` + `LayoutDirection.Rtl`) in `app-mobile`.
- **Contrast:** Verified Material 3 color-scheme tokens (`onSurface`, `onSurfaceVariant`, `onPrimary`, `error`) in `HearthTheme` (`core-ui`).

### Issues Found & Fixed
1. **Missing TalkBack label on `SearchScreen` clear button:** Added `R.string.search_clear` ("Clear search") and wired it to `Icon(Icons.Filled.Clear, ...)` in `SearchScreen.kt`.

---

## 7.4 Security Review

### Checks Run
- **Token storage:** Verified `EncryptedTokenStore` and `EncryptedServerConfigStore` (`core-api`) use `KeystoreEncryptedPrefs` (Android Keystore-backed AES-256-GCM with per-write random IV over `SharedPreferences`, replacing deprecated `androidx.security:security-crypto`). Verified `android:allowBackup="false"` in both `app-mobile/AndroidManifest.xml` and `app-tv/AndroidManifest.xml` so encrypted prefs are not backed up unencrypted.
- **Logging:** Grepped all `core-*`, `feature-*`, and `app-*` main sources for `HttpLoggingInterceptor`, `Log.*`, and `println`; zero matches found (no tokens, passwords, or auth headers logged).
- **Network security config & cleartext:** Verified `network_security_config.xml` + `CleartextPolicyInterceptor` block all `http://` traffic unless the user explicitly opts in for the configured server host on the server connection screen.
- **Permissions:** Audited `<uses-permission>` declarations in `app-mobile` and `app-tv` manifests (`INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK` only; optional `android.hardware.microphone` `uses-feature` with `required="false"` on TV).
- **Untrusted server content:** Verified `AssSubtitleController.loadAttachments` passes font `ByteArray` in-memory to `assHandler.addFont` (no server-controlled filesystem path), `BookRepository.downloadBookFile` writes to caller-controlled cache paths, and `HearthNetworkErrorMapper` avoids exposing raw stack traces.

### Issues Found & Fixed
- None; all 5 security review areas passed.

---

## 7.5 Device Matrix

### Checks Run
- **Physical device (`M2101K7BG` / `MZO7IJ7LQO7LIFIR`, Android 17 / API 37, `arm64-v8a`, `1080x2400`, `440 dpi`):**
  - Installed and cold-launched `app-tv-arm64-v8a-debug.apk` (`TvMainActivity`: `TotalTime: 2906 ms`, `logcat -b crash` clean).
  - Installed and cold-launched `app-mobile-arm64-v8a-debug.apk` (`MainActivity`: `TotalTime: 2364 ms`, `logcat -b crash` clean).
- **Robolectric + Roborazzi matrix:**
  - `DeviceMatrixScreenshotTest.smallPhoneMinSdk24`: `sdk = [24]`, `w360dp-h640dp-mdpi` (small phone at `minSdk 24`).
  - `DeviceMatrixScreenshotTest.foldableUnfoldedSdk35`: `sdk = [35]`, `w673dp-h841dp-xxhdpi` (unfolded foldable).
  - Existing form-factor screenshot suites covering large phone (`w412dp-h915dp-xxhdpi`), tablet (`w1280dp-h800dp-xhdpi`), and Android TV (`w1280dp-h720dp-tvdpi` / `1920x1080`) at `sdk = [35]`.

### Unverified / Remaining
- No local Android emulators (AVDs) are configured on this host (`emulator -list-avds` empty), so interactive runs on physical/emulator API 24 hardware, foldable hinge posture transitions, and physical Android TV / Google TV launcher hardware remain unverified.

---

## 7.6 Release Setup

### Checks Run
- **`./gradlew ktlintCheck assembleRelease`:** Built R8-minified, resource-shrunk, ABI-split release APKs for both `app-mobile` and `app-tv` (unsigned when no keystore is configured):
  - `app-mobile`: `arm64-v8a` `14M`, `armeabi-v7a` `12M`, `x86_64` `14M`, `x86` `14M`, `universal` `38M`.
  - `app-tv`: `arm64-v8a` `7.7M`, `armeabi-v7a` `6.4M`, `x86_64` `7.7M`, `x86` `7.7M`, `universal` `19M`.
- **Signing & gitignore:** Added `keystore.properties` to `.gitignore` (alongside `*.jks`, `*.keystore`) and wired optional `signingConfigs.release` in `app-mobile/build.gradle.kts` and `app-tv/build.gradle.kts` reading from `keystore.properties` or `HEARTH_KEYSTORE_*` environment variables.
- **Distribution & licenses:** Documented GitHub Releases/sideload checklist, versioning (`versionCode = 1`, `versionName = "0.1.0"`), signing instructions, and third-party license notices for Media3, `ass-media` (`libass-android`), and Readium Kotlin Toolkit in `docs/release-checklist.md`.

### Open / User Action Needed
- **Release keystore:** No release keystore is committed or configured; provide `keystore.properties` or `HEARTH_KEYSTORE_*` env vars to produce signed release APKs.
- **R8 runtime smoke test:** Release APKs were built and linted (`lintVitalRelease` passed), but not installed/executed on device because they are unsigned.
