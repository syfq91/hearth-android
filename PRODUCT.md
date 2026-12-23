# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Self-hosting Hearth server owners and their household, including non-admin household members. They run or share their own Hearth server and use Hearth Android on personal devices: phones and tablets at home or away, Android TV in the living room, and Android Auto in the car for music.

Their primary job is to browse and search their own media library, play or read their media, and keep progress in sync across devices, while connecting to their own server and managing downloads for offline use.

## Product Purpose

Hearth Android is the native Android client family for the user's self-hosted Hearth media server, covering movies, TV shows, music, books, and comics. It exists to give Hearth users a first-class native experience on phone, tablet, Android TV, and Android Auto rather than stretching a web UI onto Android.

Success means the same account sees the same libraries, metadata, favorites, and progress as the Hearth web UI; video, music, and reading work reliably on their intended form factors; downloads work offline; and the app remains private and fully under the user's control.

## Positioning

The native, multi-surface Android client for a self-hosted Hearth server: one app family spans touch devices, 10-foot TV with remote and gamepad, and Android Auto for music, with offline downloads and local-first playback where available, and no telemetry or cloud dependency.

## Operating Context

- The user runs or uses a Hearth server, often on a home LAN over plain HTTP, or remotely over HTTPS/VPN. The server URL and credentials are user-provided; initial admin creation stays in the web UI.
- The server address is entered on first run. Cleartext HTTP requires an explicit user choice and a scoped network security configuration.
- Hearth's API is still changing. The server's OpenAPI schema is the source of truth; the generated client is regenerated when the schema changes rather than hand-patched.
- Minimum supported Hearth server version is 1.0.0, enforced as a warning only: older or non-v1 servers still connect but show a warning at connect time and in Settings.
- Usage spans home phone/tablet browsing and reading, living-room TV with a remote or gamepad, car music via Android Auto phone projection, and offline playback from completed downloads. Remote streaming in the car needs VPN or HTTPS reachability; downloads are the offline path.
- Development and verification use a local Hearth instance with sample media for integration checks, mocks only for unit tests, Gradle checks, and Roborazzi screenshot baselines. CI must not depend on real credentials.

## Capabilities and Constraints

### Capabilities

- **Apps and surfaces:** phone/tablet app `Hearth` (`com.hearth.android`), including Android Auto music support; Android TV app `Hearth TV` (`com.hearth.android.tv`). Books and comics are mobile-only and out of scope on TV and Android Auto. Android Auto is audio-only while driving.
- **Browse and discovery:** home shelves including Continue watching, Continue reading, Next up, Favorites, and recently added; library browsing; movie, show (seasons/episodes), album, book, and comic detail pages; unified search including cast; favorites; per-library access.
- **Video playback:** Media3 `ExoPlayer`; direct play plus server-negotiated remux/transcode HLS fallback; ASS/SSA rendering through `ass-media` behind a small `core-player` interface; audio/subtitle/quality selection and remembered language preferences; chapter and segment skipping; next-episode prompt and watched updates; Picture-in-Picture on mobile; playback info; resume and progress sync on pause, stop, exit, and periodically.
- **Music:** background `MediaSessionService` with notification/lock-screen/Bluetooth controls; queue with shuffle and repeat; mini-player, now-playing, synced and unsynced lyrics; progress sync that drives server-side scrobbling; Android Auto browsing (Downloads, Favorites, Playlists, Library: Recent/Albums/Artists/Songs/Genres), voice search, and playback; Auto prefers completed downloads over streaming.
- **Reading (mobile only):** Readium-based EPUB, PDF, and CBZ; CBR through server-extracted page reads when the server reports page count; explicit unsupported-format message for formats the server or app cannot serve; reading-position sync mapped to Hearth's stored `epubcfi(...)` or `page:N` format.
- **Offline downloads:** app-private media downloads with download actions, a Downloads screen, progress sync when reconnected, and offline playback. Android Auto uses completed music downloads first.
- **Settings, connection, and updates:** server address setup with automatic local LAN endpoint fallback; in-place server editing; encrypted Keystore-backed token storage; session expiry/refresh handling; audio/subtitle language preferences synced with server defaults; optional GitHub Releases update check/download with SHA-256 verification and install-unknown-apps support, with daily auto-check off by default.

### Constraints and non-goals

- Maintain the existing Android floor: `minSdk` 24, `targetSdk` 36. Raising the minimum SDK requires user approval.
- Distribution is GitHub Releases (direct sideload) only. There is no F-Droid or Play Store submission and no Play Android Auto listing; Android Auto requires enabling "Unknown sources" for sideloaded media apps.
- Android Automotive OS (AAOS) is out of scope for now. Casting, notification integrations, and per-user theming are unapproved backlog items.
- No telemetry and no external requests without explicit approval. GitHub update checks are the exception only when user-initiated or when the opt-in daily check is enabled.
- Never hardcode server URLs, credentials, or tokens. Tokens must be stored encrypted, never logged, and never exposed in full authorization headers.
- Permissions, application IDs, signing configuration, and the mandated technology choices listed in `AGENTS.md` are durable constraints; changing them requires user approval.
- Hearth server responses, file names, subtitle content, and book content are untrusted input. Downloaded and cached content is app-private.
- Hearth's API can change. Regenerate the client from the OpenAPI schema; do not hand-write request/response types the schema defines. Feature-detect newer endpoints when 1.0.0 compatibility matters.
- `ass-media` and Readium are pinned third-party libraries with known limits documented in `docs/library-notes.md`; keep ASS handling behind the `core-player` interface and exclude `readium-lcp`.
- Module boundaries are fixed: `feature-*` modules depend on `core-*`, not on each other; `core-*` never depends on `feature-*` or `app-*`; TV excludes the reader module.

## Brand Commitments

- Product name is `Hearth` for the phone/tablet app and `Hearth TV` for the TV app.
- Existing identity assets are limited to the launcher icons and TV banner (`app-tv/src/main/res/drawable/tv_banner.xml`). No documented brand voice, personality, or binding verbal style guide exists in the repository.
- Privacy and self-hosted control are explicit product commitments: no telemetry, user-owned server, explicit cleartext opt-in, encrypted tokens, and opt-in update checks.
- Changing the application IDs (`com.hearth.android`, `com.hearth.android.tv`), permissions, or signing configuration requires user approval.

## Evidence on Hand

- Source modules, unit tests, integration tests, and Roborazzi screenshot baselines across `app-mobile`, `app-tv`, `core-*`, and `feature-*`; baselines live in `app-mobile/src/test/screenshots/` and `app-tv/src/test/screenshots/`.
- Screenshots in `README.md` and `docs/screenshots/` covering phone, tablet, and Android TV surfaces, including real tablet captures.
- Product and engineering documentation: `README.md`, `PLAN.md` (including verified phase progress log), `AGENTS.md`, `docs/decisions.md`, `docs/api-notes.md`, `docs/library-notes.md`, `docs/reading-sync.md`, `docs/android-auto.md`, `docs/ui-conventions.md`, `docs/hardening-report.md`, and `docs/release-checklist.md`.
- Generated OpenAPI schema and client under `core-api/openapi/hearth-openapi.json` and `core-api`.
- Verification evidence recorded in `PLAN.md` and `docs/hardening-report.md`, including live-server tests, screenshot verification, release build checks, and device checks where performed.

Absences not to fabricate: no user testimonials, press, benchmark claims, public demo server, sample media fixtures, signing keys, or credentials are committed to this repository. Real library content belongs to the user's server; screenshots and sample data come from test environments.

## Product Principles

1. **First-class on every Android form factor.** Phone, tablet, Android TV, and Android Auto each get native interaction patterns and input models, not a stretched version of another surface. TV must be fully usable with a D-pad and remote; Auto must respect driver-safety limits.
2. **Self-hosted privacy and control.** The app talks to the user's own Hearth server, makes no unapproved external requests, stores tokens securely, and keeps downloads and playback local-first where possible.
3. **Hearth is the source of truth.** Match the Hearth web UI and API for the same account, regenerate from the OpenAPI schema, feature-detect newer behavior for 1.0.0 compatibility, and never silently guess around server differences.
4. **Small, dependable, and testable.** Favor low overhead, reliable release/update behavior, and deterministic verification through unit tests, integration tests against a local Hearth instance, screenshot baselines, and the repository's required checks.
5. **Accessible by default.** Preserve Android accessibility conventions across surfaces, including TalkBack labels, large font support, contrast, RTL, and visible TV focus.

## Accessibility & Inclusion

- Chosen bar: Android accessibility conventions plus the repository's existing checks.
- Required across UI work: TalkBack labels for interactive controls, support for large font sizes, adequate contrast, RTL layouts (including `supportsRtl` and string resources), and TV D-pad reachability with visible focus on every interactive element. TV text and controls follow 10-foot sizing and safe-area guidance.
- Android Auto browsing is intentionally short and driver-safe, with voice search for deeper catalogue access.
- No separate formal WCAG 2.2 AA commitment was selected.

## Open Decisions

- Whether the minimum Hearth server version should remain warn-only or become a hard requirement later; current behavior is warn-only for versions below 1.0.0.
- AAOS support remains a possible later revisit on the existing `MediaLibraryService` foundation, not a current commitment.
