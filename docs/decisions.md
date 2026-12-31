# Decisions

Decisions confirmed by the user on 2026-11-29. These close the open items in `AGENTS.md` and Phase 0 task 0.4 of `PLAN.md`.

## Application ID and app name

- Application ID: `com.hearth.android`
- App name: `Hearth`

## SDK levels

- `minSdk`: 24 (Android 7.0)
- `targetSdk`: 36 (Android 16)

Rationale: minSdk 24 keeps older phones and TVs supported. targetSdk 36 meets current Google Play requirements even though Play Store is not a primary distribution target today. Phase 0 task 0.3 must verify that Media3, `ass-media` and Readium versions pinned for this project still support minSdk 24. Raising minSdk later requires user approval per `AGENTS.md`.

## Dependency injection framework

- Hilt

Rationale: mandated default in `AGENTS.md`. Official Android support, compile-time graph validation, and integration with ViewModels and Media3 services. Stay consistent across all modules; do not introduce Koin later.

## Minimum Hearth server version

- 1.1.0 (updated from 1.0.0 on 2026-12-31). Enforced warn-only: the app still connects to older/non-v1 servers but surfaces a warning at connect time and in Settings (`ServerVersionWarning`). No first-run setup flow in the app; initial admin creation stays on the web UI.

Rationale: Hearth `1.1.0` adds `int64` formats on `*_bytes` OpenAPI fields, `codec`/`container` on track responses, `library_name` + filtering/pagination on `/api/v1/home/favorites`, unified book listing on `/api/v1/libraries/{id}/items`, case-insensitive `sort`/`order`, `build`/`commit` metadata on `/api/v1/version` (and `build` on `/api/v1/health`), magic-byte book format detection during scan, normalized `language_code` on subtitle/audio streams, and structured `locator_type`/`page`/`total_pages` on `BookProgressResponse`. Dropping pre-`1.1.0` compatibility removes the corresponding client-side workarounds.

## Distribution plan

- GitHub Releases (direct sideload) only.

Rationale: fits the no-telemetry policy and keeps distribution simple with signed APKs published on GitHub Releases. No F-Droid or Play Store submission is planned, so store-specific metadata is out of scope. Shipped dependency licenses (especially Media3, `ass-media`, and Readium) are documented in `docs/release-checklist.md`. No signing keys are committed to the repository.

## Android Auto (confirmed by the user on 2026-12-14)

Recorded after the feasibility study in `docs/android-auto-feasibility.md`. Android Auto support is approved as Phase 8 in `PLAN.md` (music only).

- **Scope: Android Auto only.** Phone projection to the car head unit. Android Automotive OS (AAOS) is not in scope for the MVP; it can be revisited later on the same `MediaLibraryService` foundation. Video and books are out of scope (Auto media is audio while driving; books here are text).
- **Distribution: GitHub Releases (sideload) + Android Auto "Unknown sources".** No Google Play Android Auto listing. Users enable Android Auto developer mode → Unknown sources (officially supported for media apps) to see Hearth in the car; the steps are documented for users. No Play Console car-app review and no public demo server for Google reviewers.
- **Root tabs (max ~4 browsable): Downloads, Favorites, Playlists, Recent.** Recent = recently-added albums + most-played. The full A–Z Albums catalogue is not a root tab in the MVP (albums are still reachable via Recent, Favorites and voice search); Artists/Genres are deferred.
- **Offline-first playback:** when a track exists both as a completed download and on the server, Android Auto queue resolution prefers the local downloaded file and falls back to streaming. Phone/tablet UI playback behaviour is unchanged.
- **Remote-access guidance:** documentation tells users that streamed car playback needs the server reachable from the car network — VPN (WireGuard/Tailscale) or reverse-proxied HTTPS remote access; downloads are the offline path for LAN-only servers.

## GitHub Releases self-update (confirmed on 2026-12-20)

- Both `app-mobile` and `app-tv` support checking, downloading, and installing updates from `syfq91/hearth-android` GitHub Releases in Settings.
- **Opt-in by default:** `autoCheckDaily` defaults to `false`; no external requests to GitHub are made unless the user taps **Check for updates** or enables the daily toggle (scheduled via WorkManager).
- **Security:** HTTPS-only allowlisted GitHub hosts, filename/path-traversal guards, SHA-256 verification against `SHA256SUMS.txt` when available, and `FileProvider` scoped to `cache/updates/`.
- Both apps declare `REQUEST_INSTALL_PACKAGES` for sideloaded installs (which opens the system "Install unknown apps" setting if not yet granted).
