# Android Auto Feasibility Study

Study only — no code was changed. This assesses adding **Android Auto** (phone‑projection to a car's head unit) to Hearth Android, based on the current codebase and the official Android for Cars / Media3 documentation as of 2026‑12‑14. It records what exists today, what Android Auto requires, a proposed design that fits the mandated stack in `AGENTS.md`, risks, and an effort estimate. The five open decisions were confirmed by the user on 2026‑12‑14 (see Decisions at the end and `docs/decisions.md`). **Status: implemented as Phase 8 in `PLAN.md`** on branch `feature/android-auto` (automated verification passed; DHU/physical-car validation still pending — see the Phase 8 progress-log entry). User-facing instructions are in `docs/android-auto.md`.

## TL;DR verdict

**Feasible, music‑only, no Hearth server changes required for an MVP, and no new mandated dependencies.** The app already has the hard prerequisites: a single Media3 player owner, a foreground `MediaSessionService`, authenticated streaming, encrypted token/server storage that works with no Activity open, a generated client that already exposes every browse/search/playlist endpoint needed, and offline music downloads.

The work is concentrated in three places, none of them large but one of them delicate:

1. Convert the playback service from `MediaSessionService` to `MediaLibraryService` and implement the browse/search callbacks over a small media‑id tree.
2. Move music progress reporting (and the decoder‑error transcode retry) out of `NowPlayingViewModel` into `core-player`, because Android Auto drives playback with no Activity/ViewModel alive.
3. Embed artwork as bytes instead of passing authenticated artwork URLs to the car.

The main risks are **product** risks, not API gaps: a home server that is only reachable on the LAN will be unreachable from a car, and the current distribution plan (F‑Droid/sideload, no Play Store — `docs/decisions.md`) means Android Auto users must enable Android Auto's developer‑mode "Unknown sources" toggle, exactly as the official testing docs describe for media apps. Official Play listing for Android Auto additionally requires Google's car‑app review plus a reviewer‑reachable demo server with a test account — a separate decision with real operational cost.

Estimated MVP effort: **about 2–3 focused weeks for one developer**, including Desktop Head Unit (DHU) validation; see the breakdown below. Uncertainty is roughly ±50% because most cost sits in callback behaviour against a real Auto host, which cannot be fully unit‑tested.

## Scope of this study

- **In scope: Android Auto** — the phone (API 28+) projects a driver‑safe browser/player UI to the car. This is what "Android Auto support" normally means.
- **Out of scope for the MVP: Android Automotive OS (AAOS)** — cars with a built‑in Android infotainment OS where the app is installed *on the car*. AAOS shares the same `MediaLibraryService` foundation, but additionally needs a dedicated automotive module (API 28+, no‑activity), its own Play track, and parked‑only sign‑in/settings screens. Treat AAOS as a possible follow‑up once the library service exists; do not build it now.
- **Out of scope entirely: video and books.** Android Auto's media category is audio while driving. Hearth video cannot be shown while driving, and books in this app are text (Readium), not audiobook streams. "Support Android Auto" therefore means **music only**, which matches `feature-music` as scoped in Phase 4.

## What exists today (evidence from this repo)

| Area | Current state | Implication for Auto |
| --- | --- | --- |
| Playback service | `core-player/.../HearthPlaybackService.kt` is a `MediaSessionService` wrapping the shared `HearthMusicPlayer`; its manifest entry (`core-player/src/main/AndroidManifest.xml`) already declares the `android.media.browse.MediaBrowserService` action plus foreground‑service permissions. | Notification/Bluetooth/lock‑screen control works today. But a plain `MediaSessionService` exposes **no browsable library**, so Android Auto cannot list or search content — at best it could control an already‑queued item. Conversion to `MediaLibraryService` is a contained change to this one class. |
| Player ownership | `HearthMusicPlayer` (`@Singleton`) owns the single ExoPlayer, exposes `MusicPlayerController` (`state: StateFlow<MusicPlaybackState>`, `playQueue`, shuffle/repeat, queue edits), builds tracks as `MediaItem`s with title/artist/album/artwork URI, and starts the service via a `MediaController`/`SessionToken`. | Exactly the shape Auto needs. One risk: its `_state.queue` mirror is only updated when the UI calls `playQueue(...)`; items set directly by a session would desync the mirror (duration lookup by media id would miss). The session callback must therefore resolve to a queue and drive `playQueue`, or the mirror must learn to rebuild from player items. |
| Browse callbacks | No `MediaLibraryService`, no `onGetLibraryRoot`/`onGetChildren`/`onSearch` anywhere in the codebase (searched). | All browse logic is new, but it is additive glue over existing repositories. |
| Music data access | `MusicRepository` today offers only `getAlbum`, `getTrack`, `getLyrics`. However the **generated client already contains** `listAlbums`, `listArtists`, `listTracks` (paged by offset), `mostPlayed`, `random`, `recentlyAddedAlbums`, `searchMusic`, artist detail, genres, and a full `PlaylistsApi` (list/get/create/items/order) — verified in the generated sources under `core-api/build/generated/openapi/.../apis/`. | No server work and no client regeneration needed for browse. New repository wrapper methods in `core-api` only. Playlists have no Android wrapper yet (server API exists per `docs/api-notes.md` §5). |
| Home / search / libraries | `HomeRepository` (continue‑*, favorites, recent albums, recently‑added), `SearchRepository` (unified search incl. albums/tracks), `LibraryRepository` (per‑library access) all exist and are `@Singleton`s on `HearthServiceFactory`. | Favorites/recent/search nodes for the Auto tree can reuse these directly. Home favorites include non‑music items, so the Auto layer must filter to playable music (albums/tracks). |
| Auth & server config without UI | `EncryptedServerConfigStore` and `EncryptedTokenStore` are `SharedPreferences`‑backed `@Singleton`s; `HearthServiceFactory` adds `AuthInterceptor`, serialized rotating‑refresh `TokenAuthenticator`, and the scoped cleartext policy to **every** authenticated client, including the OkHttp client the player uses. | Service‑only operation (Auto connecting before any Activity, after force‑stop/process death) works with no refactor: repositories return `Result.failure("No server configured.")` when unset, which the callback layer can turn into a user‑visible Auto error. |
| Offline music | `DownloadRepository` persists completed music tracks (Room `DownloadedItem`, `MUSIC_TRACK`, local file + optional local artwork + lyrics snapshot). `MainActivity` maps them to `MusicTrack`s with `file://` stream URLs and plays them via `playOfflineTracks`. | A "Downloads" node in the Auto tree is straightforward and is strategically important (see Reachability risk). Note `flushPendingProgress` currently no‑ops music progress (`DownloadRepository.kt` MUSIC_TRACK branch) — offline Auto playback should at minimum not regress this. |
| Progress sync / scrobbling | **Lives in `NowPlayingViewModel`** (10 s periodic while playing, on pause and on track change; `POST /items/{id}/progress`), as does the one‑shot decoder‑error → transcode retry. `HearthMusicPlayer` itself only ticks position state. | **The single most important refactor.** If Auto starts playback with no ViewModel created, progress/scrobble stops and transcode fallback disappears. Reporting must move down into `core-player` (observing the same `StateFlow`) so phone UI, TV, notification and car all share it. Above‑the‑player placement also fixes latent fragility for background‑only phone playback. |
| Artwork | `MusicTrack.artworkUrl` is a server URL; the app loads it with Bearer‑authenticated OkHttp/Coil (note `docs/api-notes.md` §2: the app deliberately does **not** mint scoped `?token=` media tokens). | The Auto host process cannot present the Bearer token and is often off the home LAN, so artwork URIs handed to the car will silently fail. The callback layer should fetch + downscale artwork inside the app and embed it via `MediaMetadata.setArtworkData(...)` (Media3 supports this; verified present in the APIs below). Local artwork paths from downloads work as‑is. |
| App/module constraints | `minSdk 24`, `targetSdk 36`, applicationId `com.hearth.android` (mobile) / `com.hearth.android.tv` (TV, separate APK). `app-mobile` is the only module that may declare Auto support. `core-player` is depended on by mobile, TV, `feature-music` and `feature-video`, and already depends on `core-api`/`core-model`, satisfying the `AGENTS.md` module rules for putting the library callback there. | Auto phones must run API 28+ (official requirement); API 24–27 phones simply never see Hearth in a car — no `minSdk` change needed or wanted. Declaring the converted service in `core-player` also lands it in the TV APK's merged manifest, but without the `automotive_app_desc` meta‑data (mobile‑only) the TV app will not be offered by Android Auto; harmless, and worth a manifest comment. |
| Cleartext | `network_security_config.xml` permits cleartext at the platform level; the app‑level `CleartextPolicyInterceptor` blocks `http://` unless the user opted in for that exact server. | Auto playback itself runs on the phone through the same OkHttp stack, so policy is inherited. The car‑facing risk is reachability (below), not cleartext plumbing. |

Media3 version note: the pinned **Media3 1.11.1** was checked directly (javap on the cached `media3-session-1.11.1` classes). It provides `MediaLibraryService`, `MediaLibrarySession.Callback` with `onGetLibraryRoot`, `onGetItem`, `onGetChildren`, `onSearch`, `onGetSearchResult`, and `MediaSession.Callback` with `onSetMediaItems`, `onAddMediaItems`, `onPlaybackResumption` (both overloads), `onConnect`, and command‑button support. **No dependency upgrade is required.**

## What Android Auto requires (official requirements)

From the Android for Cars media documentation and the Media3 "Serve content with a MediaLibraryService" / "Extend your media app to Android for Cars" guides:

1. **`MediaLibraryService` + `MediaLibrarySession`** whose callback implements the browse tree (`onGetLibraryRoot`, `onGetChildren`, `onGetItem`), search (`onSearch`, `onGetSearchResult`), and media‑item resolution (`onSetMediaItems`/`onAddMediaItems` return fully‑resolved playable `MediaItem`s — for a browsable album/playlist node, "play" means expand to its tracks with a start index). The service must be exported with **both** intent actions: `androidx.media3.session.MediaLibraryService` and `android.media.browse.MediaBrowserService`, plus `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (already declared).
2. **Manifest declaration (phone app only):** application meta‑data `com.google.android.gms.car.application` → `res/xml/automotive_app_desc.xml` containing `<uses name="media"/>`.
3. **Root must return fast, always.** `onGetLibraryRoot` must quickly return a non‑null root even when signed out, the server is unset, or the service starts before any Activity (the docs call these out as required test scenarios, including after force‑stop and clear‑data). Slow work and auth decisions belong in `onGetChildren`, which should surface an error message (e.g. "Open Hearth on your phone to sign in") rather than an empty list. Do not lock the root down to an allow‑list of packages beyond accepting system/Assistant callers — Media3's session callback validation should stay permissive.
4. **Browse‑tree constraints:** the root hints cap top‑level **browsable tabs at typically four** (only browsable, not playable, items are shown as tabs; AAOS may send no hints, so assume ≤4 browsable root children). Auto/AAOS **do not paginate** — `page`/`pageSize` in `onGetChildren` must not be relied on, so each level must return a bounded, driver‑safe number of items in one shot. Failing to follow root hints risks content being dropped from the UI.
5. **Playback commands:** the session must support at least play/pause, stop, set‑media‑item and prepare — Media3's defaults cover this.
6. **Voice actions** come from the search callbacks: Assistant/Gemini queries ("play *X* on Hearth") are routed to `onSearch`/`onGetSearchResult`, plus on‑item playback intents via resolved media items. Good search results are therefore a core feature, not a polish item.
7. **Resumption:** `onPlaybackResumption` lets the car resume the last queue after a disconnect. In‑process resumption (same running player) is nearly free; surviving process death needs persisted queue state (phase 2 candidate).
8. **Distribution gate:** to be *listed* in Android Auto from Google Play, the app must opt in via Play Console form factors and pass the **car app quality review** (blocking for production tracks), including submitting a **test account that Google reviewers can actually reach** — for a self‑hosted app that means a public demo Hearth server, credentials, and sample media. For development and sideload use, the official testing path is the Desktop Head Unit (DHU) simulator and/or Android Auto developer mode → **Unknown sources**, which the docs explicitly support for media apps (it does not apply to Car App Library templated apps — not our route).

## Proposed design (fits `AGENTS.md` rules, no new modules)

Keep the mandated layout. Everything lands in **`core-player`** (service + callback, already depends on `core-api`) and **`core-api`** (new repository methods), with manifest/resource changes only in **`app-mobile`**. `feature-music` loses progress ownership to `core-player`; no `feature-*` cross‑dependencies are introduced; `app-tv` is untouched functionally.

### 1. Service conversion

- `HearthPlaybackService : MediaSessionService` → `: MediaLibraryService`. Keep the shared `HearthMusicPlayer` as the session player and the same `SessionToken(ComponentName(...HearthPlaybackService))` used by `HearthMusicPlayer.startPlaybackService()`, so the phone UI's `MediaController`, notification, Bluetooth and headset paths keep working unchanged (a `MediaLibrarySession` **is** a `MediaSession`).
- Build `MediaLibrarySession.Builder(this, musicPlayer.sessionPlayer(), callback)`; keep `setSessionActivity` pending intent; keep the `onTaskRemoved` stop‑when‑idle behaviour and the "player owned by the singleton, only release the session in `onDestroy`" comment's reasoning.
- Manifest (`core-player`): add `<action android:name="androidx.media3.session.MediaLibraryService"/>` beside the existing two actions. Manifest (`app-mobile` only): add the `com.google.android.gms.car.application` meta‑data and `res/xml/automotive_app_desc.xml` with `<uses name="media"/>`.

### 2. Browse tree and media‑id scheme

Media ids are opaque to the car; use a prefixed scheme the callback can parse and validate, e.g.:

| mediaId | Node | Playable content |
| --- | --- | --- |
| `root` | Root (returned instantly by `onGetLibraryRoot`, always) | — |
| `downloads` | Downloads (completed music only, from `DownloadRepository`) | tracks |
| `favorites` | Favorites (music albums/tracks filtered from `HomeRepository` favorites) | albums as browsable+playable, tracks playable |
| `playlists` / `playlist/{id}` | Playlists (`PlaylistsApi` via a new `PlaylistRepository` in `core-api`) | playlist node playable (expands to its tracks) |
| `album/{id}` | Album node under Recent/Favorites/search (full A–Z Albums list deferred from the MVP root set) | album node playable, tracks playable |
| `recent` | Recent (recently‑added albums + most‑played) — candidate, see root‑tab decision | mixed |
| `track/{id}` | A track leaf | resolves via `getTrack` **or** completed download (offline‑first) |
| `search/{query}` (internal) | Voice/search results from `SearchRepository` / `searchMusic` | albums browsable+playable, tracks playable |

Root tabs are capped at ~4 browsable children. The confirmed MVP root set (2026‑12‑14, see Decisions below) is exactly four: **Downloads, Favorites, Playlists, Recent** (recently‑added albums + most‑played). The full A–Z Albums catalogue is therefore not a root tab in the MVP — albums remain reachable via Recent, Favorites and voice search — and Artists/Genres are deferred to a possible follow‑up. Every level must be size‑capped in one response (Auto does not paginate); for a large library the honest UX is "short curated lists + voice search", and the cap numbers must be verified against the current Android Auto browsing‑views limits during DHU testing rather than assumed here.

`onSetMediaItems`/`onAddMediaItems` resolve the incoming ids through the same helpers: a track id → one `MusicTrack`; an album/playlist id → its full track list with the requested start index. Resolution must prefer a **completed download's local file** when one exists (offline‑first), else the streamed `MusicTrack` from `MusicRepository` (which already handles transcode‑URL selection). Because Auto sets items on the session player directly, the callback should drive the existing `MusicPlayerController.playQueue(...)` path (or the player must rebuild its queue mirror from session items) — pick one, cover it with a unit test, and verify in DHU that Now Playing state, shuffle/repeat and queue edits stay consistent. This is the subtlest implementation point in the whole feature.

### 3. Move progress + transcode retry into `core-player`

Extract the `NowPlayingViewModel` collector behaviour (report on track change, every 10 s while playing, on pause; one‑shot transcode retry on decoder error) into a small `core-player` component observing `HearthMusicPlayer.state` and using `PlaybackRepository`. `NowPlayingViewModel` then keeps only UI‑state concerns (lyrics, album loading). Preserve existing semantics: skip `file://` tracks for lyrics (already done) and decide explicitly whether downloaded‑track progress is reported when back online or queued (today music offline progress is a no‑op in `DownloadRepository.flushPendingProgress` — do not silently change server‑visible behaviour beyond keeping parity). Existing `NowPlayingViewModelTest` coverage should move/adapt with the logic.

### 4. Artwork as embedded bytes

In the callback's item builders, fetch artwork through the authenticated client (or Coil's pipeline), downscale to a car‑sensible size, cache briefly in memory, and set `MediaMetadata.artworkData` (with `artworkUri` unset or set to the local file for downloads). Never hand the car a Bearer‑protected or LAN `http://` artwork URL as the only source. The server's scoped `?token=` media tokens (6 h HMAC, `docs/api-notes.md` §2) are a possible fallback but expire mid‑drive and add minting traffic per item — not recommended as the primary mechanism.

### 5. Auth/error behaviour in the car

- `onGetLibraryRoot`: return `root` immediately, no I/O.
- `onGetChildren`/`onSearch`: if no server is configured, no tokens exist, or the repository call fails (unreachable/401 after refresh), return `LibraryResult.ofError(...)` with a plain‑language message the Auto host can display ("Open Hearth on your phone to finish setup", "Hearth server unreachable"). Empty‑but‑valid libraries (e.g. no downloads) return an empty list plus, where helpful, a non‑playable explanatory item — verify display behaviour in DHU.
- Token refresh already runs inside `HearthServiceFactory`'s OkHttp stack with serialized single‑use rotation, so background service calls refresh transparently; the existing `SessionExpiryBus` remains the phone‑UI signal.

### 6. Resumption

MVP: implement `onPlaybackResumption` from the in‑memory player state (last queue + index/position) so reconnecting the car in the same process resumes correctly. Persisting the queue (track ids + position) across process death — Room already exists under `core-api` — is a clean phase‑2 addition if users hit it.

## Server changes required

**None for the MVP.** Every needed endpoint already exists and is already in the generated client: album/track/artist listing and detail, most‑played/random/recently‑added, unified + music search, favorites/home shelves, playlists CRUD+items, audio stream + transcode, progress reporting, and scoped media tokens if ever needed for artwork URLs. The only `core-api` work is wrappers: album/artist/track list + most‑played/recent/search‑music methods on `MusicRepository`, a new `PlaylistRepository`, and a "completed music downloads as tracks" projection (the mapping already exists ad‑hoc in `MainActivity` — lift it into `core-api` so both UI and callback share it).

## Risks and mitigations

| Risk | Severity | Mitigation |
| --- | --- | --- |
| **Home server unreachable from the car.** Most Hearth setups are LAN‑only (`http://192.168.x.x`). On cellular/Wi‑Fi‑away the phone cannot reach it, so Auto browse/playback fails no matter how good the code is. | **High (product)** | Downloads node makes Auto useful offline; error messages must say the server is unreachable (not "empty library"); documentation should recommend VPN (e.g. WireGuard/Tailscale) or a reverse‑proxied HTTPS remote‑access URL for car use. This is a docs/expectations problem, not a code bug — set it in the feature announcement. |
| **Distribution gate.** With the current F‑Droid/sideload plan, users must enable Android Auto developer mode → Unknown sources (officially supported for media apps, including F‑Droid installs). Play‑listed Auto requires Play Console opt‑in, car‑app‑quality review, and a reviewer‑reachable demo server + test account. | Medium | Ship sideload‑capable first (matches `docs/decisions.md`); document the Unknown‑sources steps. Treat Play Auto listing as a separate, later decision — it implies a public demo instance, which has ongoing ops/privacy cost for a self‑hosted product. |
| **Progress/refactor regression.** Moving reporting + transcode retry out of the ViewModel touches scrobbling behaviour verified in Phase 4.4. | Medium | Move, don't rewrite: same intervals/triggers, ported tests first, keep `NowPlayingViewModelTest` cases green (adapted to the new home). |
| **Queue‑mirror desync** when Auto sets items directly on the session player (see Design §2). | Medium | Single resolution path through `playQueue`; unit test the callback→player interaction; DHU‑verify shuffle/repeat/next/previous and phone‑UI state after car‑initiated playback. |
| **Artwork auth/LAN URLs** silently blank in the car. | Medium | Embed bytes (Design §4); test with a LAN‑only server in DHU (artwork must render). |
| **Browse limits** (≤4 root tabs, no pagination, per‑level caps) can make a large library feel truncated. | Low–Medium | Cap deliberately, favour curated nodes + voice search, verify exact limits in DHU against the current browsing‑views guidance. |
| **Session validation lockout.** Over‑strict `onConnect`/package checks can brick Auto/Assistant access (package names vary; AAOS system signer varies by carmaker). | Low | Keep validation permissive (accept system/Assistant/Media3 controllers); rely on the app's own server‑side auth for content access. |
| **Process‑death resumption** returns nothing useful in MVP. | Low | In‑memory resumption now; persisted queue as phase 2. |

## Effort estimate (MVP, one developer)

| # | Work item | Estimate |
| --- | --- | --- |
| 1 | Manifest + `automotive_app_desc.xml` + service conversion skeleton (`MediaLibraryService`, session wiring, existing notification/controller paths intact) | 0.5–1 day |
| 2 | Move progress reporting + transcode retry into `core-player`, port/adapt tests, keep ViewModel UI‑only | 2–3 days |
| 3 | Browse tree: media‑id scheme, root/children/item callbacks, repository wrappers (albums/artists/tracks/most‑played/recent/search‑music, playlists), downloads projection, artwork embedding | 3–5 days |
| 4 | Search/voice callbacks (`onSearch`/`onGetSearchResult`) | ~1 day |
| 5 | `onSetMediaItems`/`onAddMediaItems` resolution incl. offline‑first download preference + in‑memory `onPlaybackResumption` | 1–2 days |
| 6 | Auth/unreachable/empty error states in callbacks | 0.5–1 day |
| 7 | Automated tests (Robolectric/unit tests for tree building, id round‑trip, resolution, error mapping; repository tests against fakes — no network in unit tests per `AGENTS.md`) | included above / +1 day |
| 8 | DHU validation (browse, voice search, playback, signed‑out, force‑stop, clear‑data, LAN‑only artwork), fixes | 2–3 days |

**Total: ~2–3 weeks**, excluding any Play review process and excluding a physical‑car pass (recommended before release; DHU covers most behaviour). Optional follow‑ups: persisted resumption queue, artists/genres/recent nodes, AAOS module, Play listing (plus demo‑server operations).

Verification gates per `AGENTS.md` would be: `./gradlew ktlintCheck`, `lintDebug`, `test` (new callback/repository tests; live‑props tests optional), `assembleDebug` (both apps — TV must remain unaffected), and `verifyRoborazziDebug` (no Compose UI changes are expected, so screenshots should be untouched; if a "Use in Android Auto" hint is added to Settings, that screen needs a new screenshot). Manual evidence: DHU session notes recorded in `docs/` (or this file's successor), mirroring how Phases 1–7 recorded device checks in `PLAN.md`.

## Decisions (confirmed by the user on 2026‑12‑14)

Recorded in `docs/decisions.md` under "Android Auto"; implementation is planned as Phase 8 in `PLAN.md` (music only).

1. **Scope: Android Auto only.** Phone projection; AAOS deferred, video/books out of scope.
2. **Distribution: sideload/F‑Droid + Android Auto "Unknown sources".** No Play listing, no reviewer demo server; user steps documented.
3. **Root tabs: Downloads, Favorites, Playlists, Recent.** Recent replaces the full Albums catalogue at the root in the MVP.
4. **Offline‑first: confirmed.** Auto queue resolution prefers a completed download's local file, falling back to streaming; phone/tablet UI behaviour unchanged.
5. **Reachability guidance: confirmed.** Document VPN (WireGuard/Tailscale) or reverse‑proxied HTTPS remote access as the expected setup for streamed car playback, with downloads as the offline path.

## References

- Android for Cars — media apps overview, content hierarchy/root hints, distribution & Play review, testing (DHU, Unknown sources, startup scenarios): <https://developer.android.com/training/cars/media>, <https://developer.android.com/training/cars/distribute>, <https://developer.android.com/training/cars/testing>
- Media3 — "Serve content with a MediaLibraryService" and "Extend your media app to Android for Cars": <https://developer.android.com/media/media3/session/serve-content>, <https://developer.android.com/media/implement/surfaces/cars>
- Repo evidence: `core-player/.../HearthPlaybackService.kt`, `HearthMusicPlayer.kt`, `core-player/src/main/AndroidManifest.xml`; `core-api/.../MusicRepository.kt`, `HomeRepository.kt`, `SearchRepository.kt`, `DownloadRepository.kt`, `HearthServiceFactory.kt`; `feature-music/.../NowPlayingViewModel.kt`; `docs/api-notes.md` §2/§5, `docs/decisions.md`; Media3 1.11.1 (`gradle/libs.versions.toml`) session APIs verified against the published `media3-session` AAR.
