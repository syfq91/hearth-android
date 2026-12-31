# Reading Position Sync (`docs/reading-sync.md`)

Senjya stores per-user, per-book reading progress on `GET/PUT /api/v1/books/{book_id}/progress` with Last-Write-Wins semantics (`updated_at`).

## Senjya `BookProgress` Schema

| Field | Type | Notes |
| --- | --- | --- |
| `locator` | `string` | Format-specific position string |
| `percentage` | `number` (`0.0`–`100.0`) | Rounded to 2 decimal places |
| `completed` | `boolean` | Set `true` when `percentage >= 99.0` |
| `device_name` | `string?` | Optional device identifier (max 100 chars) |

## Book File Cache

Reader downloads live in `filesDir/books/{bookId}.{format}` (persistent, not `cacheDir`). On reader open, `PublicationLoader.prepareCache()` copies any files left in the legacy `cacheDir/books` location forward once (existing destination files win, partial `.tmp` downloads skipped), deletes `.tmp` files older than 24h, and deletes cached books untouched for 30 days together with their `.meta` validator sidecar. Explicit user downloads live under `filesDir/downloads/books` and are never pruned.

`BookRepository.downloadBookFile` streams `GET /api/v1/books/{id}/file/{format}` directly via OkHttp to disk (rather than buffering through the generated Retrofit method, which lacks `@Streaming` and can OOM on large CBZ archives). It validates an existing cached file with a conditional `HEAD /api/v1/books/{id}/file/{format}` request (`If-None-Match` / `If-Modified-Since` from the `.meta` sidecar written at download time): 304 or matching ETag/content-length keeps the cache, any mismatch re-downloads, and any transport failure also keeps the cache so offline reading continues.

## Locator Mapping

### 1. EPUB (Readium `Locator` <-> Senjya `BookProgress`)

Readium Kotlin Toolkit represents positions as JSON `Locator` objects (`href`, `type`, `title`, `locations.progression`, `locations.totalProgression`, `locations.position`). Senjya's web reader (`foliate-js`) stores EPUB CFI strings (`epubcfi(...)`) alongside `percentage`.

- **Saving from Android**:
  - Android serializes the Readium `Locator` via `locator.toJSON().toString()` into `BookProgressRequest.locator`, and `locations.totalProgression * 100.0` into `BookProgressRequest.percentage`.
  - Syncs are debounced (~2s after navigation) and flushed immediately when closing the reader.
  - Every position change is also persisted on-device first (`LocalReadingProgressStore`: locator, percentage, save time, last server-acknowledged locator). A failed sync queues the position in Room (`PendingProgressSync`, replayed by `OfflineProgressSyncWorker`) regardless of whether the book was explicitly downloaded.
  - On open, unsynced local progress (local locator differs from the last server-acknowledged locator) wins over the server copy and pairs with that older acknowledged locator as the sync baseline, so it is pushed on the next sync/flush. Fully synced local progress defers to the server copy, letting other devices advance the position.
- **Resuming on Android**:
  - `ReadingLocatorMapper.resolveInitialLocator(progress, positions)` checks `progress.locator`:
    1. If it starts with `{`, it parses the Readium JSON `Locator` directly (`Locator.fromJSON(...)`) for exact intra-chapter resume.
    2. If it is an `epubcfi(...)` string from the web UI (or any non-Readium locator), Android falls back to `progress.percentage` (`totalProgression = percentage / 100.0`) and selects the nearest `Locator` from `publication.positions()`.
- **Resuming on Web UI**:
  - When a position is saved from Android, `percentage` is always populated (`0.00`–`100.00`). If `foliate-js` does not recognize the Readium JSON `locator`, it falls back to `percentage`.

### 2. Comics & PDF (`CBZ`, `CBR`, `PDF`)

- **Saving from Android**:
  - Page-based readers store `page:<1-based-page>` (e.g., `page:14`) in `locator`, and `(currentPage / totalPages) * 100.0` in `percentage`.
- **Resuming on Android**:
  - `ReadingLocatorMapper.resolvePageNumber(progress, totalPages)` prefers the server's structured `progress.page` field when present, then parses `page:N` or JSON `{"page": N, ...}` (used by Senjya's web PDF reader), and otherwise estimates the page from `percentage * totalPages`.
- **Reading direction**:
  - When opening a CBZ or CBR (streamed or locally cached), the reader fetches `BookDetail.reading_direction` (`"rtl"` / `"ltr"`) and applies it as a per-book override (`effectiveComicReadingDirection`) without overwriting the user's saved global preference. Selecting a direction manually in Settings still overrides immediately and persists as the default.
