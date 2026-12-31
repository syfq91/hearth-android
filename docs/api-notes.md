# Senjya API Notes

Study of Senjya's REST API based on:
- Senjya `1.0.0` OpenAPI schema (`docs/openapi.json` copied to `core-api/openapi/senjya-openapi.json`)
- Senjya repository documentation: `docs/development/api.md` and `docs/development/reader-integration.md`

> **Note on server version:** Minimum supported Senjya server is `1.0.0` (`ServerVersionWarning`). Legacy pre-`1.0.0` workarounds (OpenAPI `int64` regex patch, book-library listing branch, parallel `/libraries` favorites lookup, client magic-byte sniffing) have been removed.

---

## 1. General Conventions

- **Base URL**: `/api/v1` for all native endpoints (OPDS feeds also exist under `/opds`, but the Android app should use `/api/v1`).
- **IDs**: 36-character UUIDv7 strings.
- **Timestamps**: ISO 8601 UTC strings (`YYYY-MM-DDTHH:MM:SS.ffffffZ` or `+00:00`).
- **Error Envelope**:
  ```json
  {
    "error": {
      "code": "item_not_found",
      "message": "Item not found",
      "details": {}
    }
  }
  ```
- **Correlation ID**: `X-Request-ID` echoed on responses; clients may send `^[A-Za-z0-9._-]{1,64}$`.
- **Caching**: `GET /api/v1/items/{item_id}` supports `ETag` + `If-None-Match` (`304 Not Modified`) and `?fields=title,year,rating`.

---

## 2. Authentication & Session Lifecycle (Phase 1)

| Feature | Method & Endpoint | Notes |
|---|---|---|
| Server reachability / version | `GET /api/v1/health`, `GET /api/v1/version` | Public. `/health` returns `status`, `version`, `build`, `database`, `ffmpeg`, `vaapi`. `/version` adds `api_version`, `build`, and `commit` (persisted and shown in Settings). |
| First-run setup check | `GET /api/v1/auth/setup` | Public. Returns `{"has_admin": bool, "setup_required": bool}`. |
| Login | `POST /api/v1/auth/login` | Body: `{"username", "password"}`. Returns `access_token` (15 min default), `refresh_token`, `token_type: "bearer"`, `expires_in`, `refresh_expires_in`. |
| Token refresh | `POST /api/v1/auth/refresh` | Body: `{"refresh_token"}`. **Single-use rotating**; reusing a rotated token revokes the entire token family (`401 refresh_token_reuse`). |
| Logout | `POST /api/v1/auth/logout` | Revokes the refresh token family. |
| Current user | `GET /api/v1/auth/me` | Bearer auth. Returns authenticated user profile & role (`admin` / `user`). |
| User preferences | `GET /api/v1/users/me/preferences`, `PATCH /api/v1/users/me/preferences` | Per-user playback/UI preferences. |
| Scoped media tokens | `POST /api/v1/auth/media-tokens` | Body: `{"item_id"?}` only — clients cannot choose the lifetime (fixed by `SENJYA_MEDIA_TOKEN_SECONDS`, default 6h, reported as `expires_in`). Returns short-lived HMAC token for `?token=` query param on stream/image/HLS URLs where headers cannot be attached. The Android app does not mint these; it sends Bearer via OkHttp, which the server also accepts on stream/image/HLS/book routes. |

---

## 3. Browse, Search & Favorites (Phase 2)

| Feature | Method & Endpoint | Notes |
|---|---|---|
| Library list | `GET /api/v1/libraries` | Respects per-library user access (inaccessible libraries/items return `404`). |
| Library items (paged) | `GET /api/v1/libraries/{library_id}/items` | Supports keyset pagination (`cursor`, `limit`, returns `next_cursor`, `has_more`) or numbered pagination (`offset`, `limit`, returns `total`). Also `GET /api/v1/libraries/{library_id}/folders`. In Senjya `1.0.0`, omitting `folder` on book libraries returns all books across subfolders with cursor pagination. |
| Item detail | `GET /api/v1/items/{item_id}` | Returns metadata, `files` (with probed `streams` + `subtitles`), `people`, `images`, `watch_state`, `genres`, `provider_ids`. |
| TV hierarchy | `GET /api/v1/series`, `GET /api/v1/series/{series_id}`, `GET /api/v1/series/{series_id}/seasons`, `GET /api/v1/seasons/{season_id}/episodes`, `GET /api/v1/episodes/{episode_id}` | Full show → season → episode navigation. |
| Music browse | `GET /api/v1/artists`, `GET /api/v1/artists/{artist_id}`, `GET /api/v1/albums`, `GET /api/v1/albums/{album_id}`, `GET /api/v1/tracks`, `GET /api/v1/tracks/{track_id}`, `GET /api/v1/genres` | Album/artist/track browsing. |
| Books browse | `GET /api/v1/books`, `GET /api/v1/books/{book_id}`, `GET /api/v1/authors`, `GET /api/v1/authors/{author_id}`, `GET /api/v1/book-series`, `GET /api/v1/book-series/{series_id}` | Keyset/offset pagination; `BookDetail` includes `formats`, `files`, `cover_image_id`, `progress`. |
| Artwork / images | `GET /api/v1/images/{image_id}` | Supports `?width=` and `?token=` (media token) or Bearer auth. |
| Home screen shelves | `GET /api/v1/home` | Composite overview: `continue_watching`, `continue_reading`, `next_up`, `recent_libraries`, `recent_albums`. |
| Individual home shelves | `GET /api/v1/home/continue-watching`, `GET /api/v1/home/continue-reading`, `GET /api/v1/home/recently-added`, `GET /api/v1/home/favorites`, `GET /api/v1/shows/next-up` | Each returns `{"items": [...], "has_more": bool}` (or `NextUpShelf`). |
| Unified search | `GET /api/v1/search` | FTS5 search returning `movies`, `series`, `episodes`, `albums`, `tracks`, `books`, `people`, `total`. Dedicated `/api/v1/music/search` and `/api/v1/books/search` also exist. |
| Favorites & ratings | `POST /api/v1/items/{item_id}/favorite` (`{"favorite": bool}`), `PUT /api/v1/items/{item_id}/rating` (`{"rating": 1..10}` or `null` to clear) | Personal rating is `watch_state.rating` (distinct from the TMDB `rating` float on the item). Favorite changes reflect immediately in `/api/v1/home/favorites`. |

---

## 4. Video Playback Contract & Progress Sync (Phase 3)

### 4.1 Negotiation (`POST /api/v1/items/{item_id}/playback-info`)
- **Request (`PlaybackInfoRequest`)**:
  - `file_id` (optional), `capabilities` (`ClientCapabilities`: `preset` e.g. `android_tv`, `containers`, `video_codecs`, `video_profiles`, `audio_codecs`, `video_transcode_codecs`, `audio_transcode_codecs`, `transcode_targets`, `max_width`, `max_height`, `max_bitrate`, `max_video_level`, `max_audio_channels`, `max_audio_sample_rate`, `subtitle_formats`, `subtitle_profiles`, `hdr`), `audio_track_index`, `subtitle_track_index`, `subtitle_id`, `start_time_offset_seconds`, `target_max_bitrate`, `force_burn_in_subtitles`, `quality` (`auto` | `sd` | `hd` | `fhd` | `4k`).
- **Response (`PlaybackInfoResponse`)**:
  - `mode`: `"direct_play"` | `"remux_hls"` | `"transcode_hls"`
  - `url` (direct play) or `hls_url` + `session_id` (HLS)
  - `file`, `start_time_seconds`, `video_stream`, `audio_streams`, `subtitles`, `embedded_subtitles`, `embedded_subtitle_urls`, `embedded_subtitle_url`, `embedded_subtitle_format`, `attachments`, `burn_in_complex_subtitles`, `reasons`, `expires_at`, `plan`, `chapters`.

### 4.2 Streaming & HLS Lifecycle
- **Direct Play**: `GET /api/v1/stream/{file_id}` (HTTP Range `206 Partial Content`).
- **HLS**:
  - Master playlist: `GET /api/v1/hls/{session_id}/master.m3u8` (blocks until first segment is ready).
  - Media playlist: `GET /api/v1/hls/{session_id}/media.m3u8`.
  - Init & segments: `GET /api/v1/hls/{session_id}/init.mp4` (`Cache-Control: no-store`, versioned `?v=N`), `GET /api/v1/hls/{session_id}/{segment_file}`.
  - **Seek**: `POST /api/v1/hls/{session_id}/seek` with `{"position_seconds": N}` **must** be called before requesting uncached segments after a seek.
  - **Stop**: `POST /api/v1/hls/{session_id}/stop` (idle reaper kills sessions after 60s with no segment requests).
  - **Stats**: `GET /api/v1/hls/{session_id}/stats`.
  - **Capacity limit**: `503 transcode_capacity_exceeded` with `Retry-After: 5`.

### 4.3 Subtitles & Font Attachments
- **Embedded ASS/VTT**:
  - `GET /api/v1/media/{file_id}/subtitles/{stream_index}.ass`
  - `GET /api/v1/media/{file_id}/subtitles/{stream_index}.vtt` (supports `?shift_ms=`)
  - Container font attachments: `GET /api/v1/media/{file_id}/attachments/{attachment_index}` (listed in `PlaybackInfoResponse.attachments`).
- **Sidecar Subtitles**: `GET /api/v1/subtitles/{subtitle_id}.vtt` (supports `?shift_ms=`) and `GET /api/v1/subtitles/{subtitle_id}.ass` (raw ASS/SSA for styled rendering; 404 for non-ASS sidecars). ASS/SSA sidecars are advertised with the `.ass` URL; older servers advertise `.vtt` URLs for them, in which case `?raw=true` on the `.vtt` route returns the raw ASS document. Android renders external ASS via ass-media (`TEXT_SSA` subtitle configurations + `AssSubtitleParserFactory`).
- **Media segments**: `PlaybackInfoResponse.segments` carries classified ranges (`intro`, `outro`, `recap`, `preview`, `commercial`) derived from chapter markers; Android shows a Skip button while the playhead is inside a segment.
- **HLS Subtitles**: `GET /api/v1/hls/{session_id}/subtitles.m3u8` and `subtitles.vtt`.
- **Fallback**: Re-POST `playback-info` with `force_burn_in_subtitles: true` if client-side ASS rendering fails.

### 4.4 Progress, Watch State & Next Episode
- **Report progress**: `POST /api/v1/items/{item_id}/progress` with `{"position_ms": int, "duration_ms": int?, "state": "playing"|"paused"|"stopped", "client_name": str?, "device_id": str?, "device_name": str?}`. Android sends a persistent per-install `device_id` plus client/device names so admin session views can identify the device (otherwise the server falls back to User-Agent parsing).
  - Auto-marks `watched: true` at **90%** (`SENJYA_WATCHED_THRESHOLD`) or credits chapter.
- **Manual watch toggle**: `POST /api/v1/items/{item_id}/watched`, `POST /api/v1/seasons/{season_id}/watched`, `POST /api/v1/series/{series_id}/watched`.
- **Next episode**: `GET /api/v1/series/{series_id}/next-up`.
- **Real-time events**: `GET /api/v1/events` (SSE; emits `playback.progress`, `library.updated`, `scan.*`).

---

## 5. Music Playback & Scrobbling (Phase 4)

| Feature | Method & Endpoint | Notes |
|---|---|---|
| Direct audio stream | `GET /api/v1/stream/audio/{track_id}` | Supports HTTP Range requests. |
| Audio transcode | `GET /api/v1/stream/audio/{track_id}/transcode` | Live audio transcoding (Opus, MP3, AAC). |
| Discovery shelves | `GET /api/v1/music/most-played`, `GET /api/v1/music/random`, `GET /api/v1/music/recently-added` | For music home/browse. |
| Playlists | `GET/POST /api/v1/playlists`, `GET/PATCH/DELETE /api/v1/playlists/{playlist_id}`, `POST .../items`, `PUT .../items/order`, `DELETE .../items/{item_id}` | User playlist management. |
| Audio progress | `POST /api/v1/items/{item_id}/progress` | Tracks are addressable as items. Server auto-queues a ListenBrainz scrobble past 50% or 4 minutes if user configured a token. Verified 2026-12-02: reporting progress for a track id updates `watch_state.position_ms`/`play_count`/`last_played_at`. |
| ListenBrainz config | `GET/PUT/DELETE /api/v1/users/me/listenbrainz` | Exposes whether scrobbling is configured on the user's profile; no separate third-party integration needed in the app. Phase 4.4 relies on this: the app only reports progress, and Senjya scrobbles server-side when the user has a token configured. |
| Track lyrics | `GET /api/v1/tracks/{track_id}/lyrics` | Server reads lyrics live per request (ADR 080): same-stem `.lrc` sidecar wins over embedded tags (ID3 USLT/SYLT, Vorbis `LYRICS`, MP4 `©lyr`, APE `Lyrics`). Returns `{track_id, source: "sidecar"|"embedded", synced, lines: [{time_seconds|null, text}]}` with timestamps already parsed; 404 `lyrics_not_found` when untagged or the file is missing. Android maps this to `ParsedLyrics` (`core-model`), fetches it when the current track changes, and shows synced highlighting or plain text in the Now Playing lyrics panel. Downloads snapshot the parsed lyrics as LRC text. Older servers without the endpoint 404 and the panel stays hidden. |

---

## 6. Reading & Position Sync (Phase 5)

| Feature | Method & Endpoint | Notes |
|---|---|---|
| List / Detail | `GET /api/v1/books`, `GET /api/v1/books/{book_id}` | `formats` lists available formats (e.g. `epub`, `pdf`, `cbz`, `cbr`). |
| Download book file | `GET /api/v1/books/{book_id}/file/{format}` | Streams raw EPUB/PDF/CBZ/CBR with HTTP Range + ETag. |
| Comic page extraction | `GET /api/v1/books/{book_id}/pages/{page_number}` | 1-indexed page extraction & optional `?width=` resize for CBZ/CBR/PDF (`Cache-Control: private, max-age=86400`). |
| Reading progress sync | `GET /api/v1/books/{book_id}/progress`, `PUT /api/v1/books/{book_id}/progress` | Last-Write-Wins via `updated_at`. |

### Reading-Position Format (`BookProgressRequest` / `BookProgressResponse`)
- **Fields**:
  - `locator: string`
  - `percentage: number` (`0.0`–`100.0`, rounded to 2 decimal places)
  - `device_name: string?` (max 100 chars)
  - `completed: boolean?` (set `true` when `percentage >= 99.0` or at final page/chapter)
  - `locator_type`, `page`, `total_pages` (read-only derived fields on `BookProgressResponse`; Android prefers `page` when present for page-based resume)
- **Web client `locator` conventions** (from `reader-integration.md`):
  - **EPUB**: EPUB CFI string, e.g. `epubcfi(/6/4[chap01]!/4/2/10)`.
  - **PDF**: `page:42` or JSON `{"page": 42, "offset_y": 320, "zoom": 1.25}`.
  - **CBZ / CBR**: Page-based locator (to be mapped consistently with web).

---

## 7. Open Questions & Unclear Items

1. **External (sidecar) `.ass` subtitle delivery**: Resolved 2026-12-09 — the server now exposes `GET /api/v1/subtitles/{subtitle_id}.ass` (raw ASS/SSA) and advertises it for ASS/SSA sidecars; Android renders those via ass-media and derives `?raw=true` URLs for older servers that advertise `.vtt` URLs for ASS sidecars.
2. **Readium Locator vs. EPUB CFI sync**: Readium Kotlin Toolkit uses JSON `Locator` objects (`href`, `locations.progression`, `locations.position`), whereas Senjya's web client (`foliate-js`) stores `epubcfi(...)` strings in `BookProgress.locator`. In Phase 5.2, we must verify whether Readium's `locations` or a CFI-compatible mapping/fallback (`percentage`) is needed for cross-device resume with the web UI.
3. **`android_tv` capability preset**: `ClientCapabilities.preset` mentions `android_tv` in `api.md`. Need to verify the exact codec/container defaults Senjya assumes for `android_tv` vs sending explicit `MediaCodecList`-derived capabilities from Android.
4. **Scoped Media Token usage in Media3/Coil**: Confirm whether Bearer `Authorization` headers work on `/api/v1/stream/*`, `/api/v1/images/*`, and `/api/v1/hls/*` for native Android HTTP clients (OkHttp/Media3/Coil), or if `?token=` media tokens are preferred/required for HLS child playlists.
