Dr. Unslopovich's diagnosis
Verdict: The flat dusty-mauve palette is finally calm and consistent, but the TV connection screen hides its own Connect button when a status message appears and several error/toggle states cut corners on accessibility.
Stack: Kotlin, Jetpack Compose, Material 3, Compose for TV (`androidx.tv`), Hilt — Android phone, tablet, Android TV
Reviewed: Native app profile — first-run path (`ServerConnectionScreen`, `LoginScreen`, `TvServerConnectionScreen`) and returning-user home (`HomeScreen`, `TvHomeScreen`). Top tasks: (1) connect to a Senjya server and sign in, (2) browse and resume media from Home. Reviewed from code and re-recorded Roborazzi screenshots (`phoneBottomBarHome`, `phoneHomeShelves`, `phoneConnectedState`, `phoneLoginErrorState`, `tvConnectedState`, `tvHomeShelves`), not a live emulator/device.
Score: 18/24 Outpatient  Task path 3 · Truth 3 · Native fit ~3 · States ~3 · Access ~3 · Specificity 3
Performance: Not profiled. Static review notes `HomeScreen` uses `LazyColumn`/`LazyRow` with stable item keys (`it.id`, `recently_added_lib_${it.libraryId}`) and `HomeScreen.kt:241-265` omits explicit keys on singleton shelf items (negligible).

Critical
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:200-238` On TV (`tvConnectedState.png`), when `uiState.result` is shown the `Connect` button is pushed below the viewport fold inside the centered `Column`, forcing users to scroll blindly to find it after connecting or hitting an error -> tighten vertical spacing / header size on TV so logo, inputs, status banner, and `Connect` fit within 720p/1080p safe margins (`vertical = 27.dp`), and call `bringIntoView` or place status inline beside the button.
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvHomeScreen.kt:111-125` Offline/refresh error banner truncates `refreshErrorMessage` with `maxLines = 1, overflow = TextOverflow.Ellipsis` and provides no way to expand or read the full error on TV -> allow focus/expand or wrap to 2–3 lines with a full-message dialog/detail action.

Noticeable
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:209` Success status text uses `MaterialTheme.colorScheme.primary` (soft coral `#FFB3A7`) instead of `SenjyaThemeTokens.colors.success` (`#8FDDB8`); mobile `ServerConnectionScreen.kt:141-155` likewise uses `primaryContainer`/`onPrimaryContainer` instead of a success tone -> use semantic success styling for `ServerConnectionResult.Success`.
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:112` Primary `serverUrlInput` sets `isError` for any non-Success result even when only `localUrlInput` is invalid (unlike mobile `ServerConnectionScreen.kt:85,103`) -> use `uiState.isServerUrlError` and `uiState.isLocalUrlError`.
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:120-126,153-160` `focusedBorderColor` uses `primary` (`#FFB3A7`) instead of `SenjyaThemeTokens.colors.focus` (`#FFE0A3`) -> align TV text-field focus border with the app-wide focus token.
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:173-216` The cleartext `Switch` row does not merge descendants for TalkBack, and the `uiState.result` banner lacks `liveRegion = LiveRegionMode.Polite` -> match mobile's `semantics(mergeDescendants = true)` / `toggleable(Role.Switch)` and add `liveRegion = LiveRegionMode.Polite`.
- `feature-settings/src/main/kotlin/com/senjya/android/feature/settings/ServerConnectionScreen.kt:112-136` Cleartext `Switch` row merges descendants for TalkBack but is not `toggleable(role = Role.Switch)`, so tapping the row text does nothing (only the switch thumb responds) -> move `onAllowCleartextChanged` to `Modifier.toggleable` on the `Row` and set `Switch(onCheckedChange = null)`.
- `feature-settings/src/main/kotlin/com/senjya/android/feature/settings/ServerConnectionScreen.kt:51-57` and `LoginScreen.kt:67-73` Scroll containers lack `Modifier.imePadding()` (unlike `TvServerConnectionScreen.kt:71`), risking keyboard overlap over `Connect` / `Sign in` on compact phones (not verified on a running device) -> add `Modifier.imePadding()`.
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvServerConnectionScreen.kt:106-160` Both `OutlinedTextField`s omit `server_local_url_description` `supportingText` and use `ImeAction.Done` on the first field instead of `ImeAction.Next` -> mirror mobile's field hints and `ImeAction.Next`.
- `feature-library/src/main/kotlin/com/senjya/android/feature/library/HomeScreen.kt:211-218` Empty-shelves fallback inside `HomeUiState.Loaded` renders plain `Box + Text` without the `VideoLibrary` icon used by `HomeUiState.Empty` -> reuse `SenjyaEmptyState(message = stringResource(R.string.home_empty))`.

Minor
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvHomeScreen.kt:107-129` `home_refresh_error` `Row` uses `Arrangement.SpaceBetween` with no spacing between `Text` and `Retry` `Button` -> use `Arrangement.spacedBy(12.dp)`.
- `feature-settings/src/main/kotlin/com/senjya/android/feature/settings/LoginScreen.kt:150-169` "Remember me" row uses `Modifier.selectable` instead of `Modifier.toggleable` with `Role.Checkbox`.
- `feature-library/src/main/res/values/strings.xml:48` `home_refresh_error_format` joins phrases with a middle dot (`"Showing saved items · %1$s"`).
- `app-tv/src/main/kotlin/com/senjya/android/tv/TvHomeScreen.kt:55-60` Empty state renders plain text without an icon, unlike mobile's `SenjyaEmptyState`.

Waived
- None recorded (previous `slop-gradient` waiver was retired when `senjya-design` moved to flat solid brand colours).

Worth keeping
- Detector (`detect.js --platform mobile`) scanned 87 files across `core-ui`, `feature-library`, `feature-settings`, `app-mobile`, and `app-tv` with 0 findings.
- Flat dusty-mauve dusk dark/light palettes and flat logo mark read cleanly and distinctly across `phoneHomeShelves`, `phoneConnectedState`, `phoneLoginErrorState`, and `tvHomeShelves`.
- `HomeScreen` handles `Loading`, `Empty`, `Error`, `Loaded`, pull-to-refresh, and offline `refreshErrorMessage`, with stable `LazyRow` keys and a clear `SenjyaLogo` header mark.
- Mobile `ServerConnectionScreen` and `LoginScreen` use proper `KeyboardType.Uri`/`Password`, password visibility toggle with `contentDescription`, `isServerUrlError`/`isLocalUrlError`, and `LiveRegionMode.Polite` on status/error banners.

Not checked
- Performance not profiled (no emulator/device profiling run).
- Live keyboard/IME behavior, `font_scale = 2.0` reflow, TalkBack traversal order, D-pad focus traps, and `use wallpaper colors` dynamic-color contrast were not run on a live emulator or device.
- Detail, music, video player, reader, and settings screens were outside this default review scope.
