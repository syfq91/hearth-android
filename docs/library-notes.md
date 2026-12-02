# Library Notes

Verification of mandated media and reading libraries against project `minSdk 24`, `targetSdk 36`, and F-Droid/sideload distribution (`docs/decisions.md`).

---

## 1. Summary Table (Pinned Versions)

| Library | Coordinates | Version to Pin | `minSdk` | License | F-Droid Compatible |
|---|---|---|---|---|---|
| **AndroidX Media3** | `androidx.media3:media3-*` | `1.11.1` | 24 (matches project floor) | Apache-2.0 | Yes |
| **libass-android (`ass-media`)** | `io.github.peerless2012:ass-media` | `0.5.1` (stable; `0.6.0-beta01` available) | 21 | MIT (bundles native `libass` stack) | Yes (include native license notices in Phase 7.6) |
| **Readium Kotlin Toolkit** | `org.readium.kotlin-toolkit:readium-*` | `3.1.2` (`3.4.0` requires Kotlin 2.4.x metadata; project uses Kotlin `2.1.20`) | 24 | BSD 3-Clause | Yes (omit `readium-lcp` proprietary binary) |

---

## 2. AndroidX Media3 (`1.11.1`)

- **Modules needed**: `media3-exoplayer`, `media3-exoplayer-hls`, `media3-session`, `media3-ui` (or Compose integration), `media3-datasource-okhttp`.
- **Supported formats**:
  - Containers: MP4 / fMP4, Matroska (MKV), WebM, HLS (`.m3u8` + `.m4s`), MP3, FLAC, Ogg.
  - Codecs: Depends on device `MediaCodec` hardware/software decoders (H.264, HEVC, VP9, AV1 on newer devices, AAC, Opus, FLAC, MP3, AC-3/E-AC-3 where supported). Incompatible streams fall back to Hearth server-side `remux_hls` or `transcode_hls` via `POST /api/v1/items/{id}/playback-info`.
  - Subtitles (built-in): WebVTT, SRT, TTML, CEA-608/708.
- **Known limits**:
  - Built-in subtitle rendering does not support full ASS/SSA styling, positioning, or animations; `ass-media` is required for ASS/SSA.
  - Ensure `1.11.1` is used (stable) rather than `1.12.0-rc01`.

---

## 3. `libass-android` / `ass-media` (`0.5.1`)

- **Purpose**: Renders ASS/SSA subtitles natively via `libass` inside Media3.
- **How it combines with Media3**:
  - `ass-media` integrates with Media3's `ExoPlayer` / `RenderersFactory` (`TextRenderer` / `AssHandler`).
  - Per `AGENTS.md`, keep `ass-media` behind a small interface in `core-player` so it can be swapped or disabled cleanly.
  - For embedded ASS tracks + MKV font attachments, feed Hearth's `/api/v1/media/{file_id}/subtitles/{stream_index}.ass` and `/api/v1/media/{file_id}/attachments/{attachment_index}` (see `docs/api-notes.md`).
- **Known limits & Phase 3.4 verification**:
  - **Media3 `1.11.1` compatibility**: Verified in Phase 3.4 that `ass-media:0.5.1` compiles and integrates cleanly with `media3:1.11.1` via `AssSubtitleController` / `AssMediaSubtitleController` (`AssHandler(AssRenderType.OVERLAY_CANVAS)`, `withAssSupport`, `withAssMkvSupport`).
  - Bundles native `.so` libraries (`libass`, `freetype`, `harfbuzz`, `fribidi`), increasing APK size — use ABI splits in Phase 7.2 and include third-party native license notices in Phase 7.6.
  - Sidecar `.ass` files: Hearth 1.0.0 currently only exposes `/api/v1/subtitles/{subtitle_id}.vtt` (converted to WebVTT), not raw `.ass` for sidecar files.
  - **Transcoding behavior**: During `remux_hls` or `transcode_hls` without `burnInSubtitles`, embedded `.ass` tracks and MKV font attachments (`/api/v1/media/{file_id}/attachments/{index}`) are loaded into `AssHandler` (`addFont`). During `transcode_hls` with `force_burn_in_subtitles: true` (e.g. `burnInSubtitles == true` or bitmap PGS/DVD subtitles), the server burns subtitles into the video stream and `AssSubtitleController.setBypassed(true)` bypasses `ass-media` overlay/font loading to avoid duplicate rendering.

---

## 4. Readium Kotlin Toolkit (`3.1.2`)

- **Scope**: `app-mobile` / `feature-reader` only (excluded from `app-tv`).
- **Modules**: `readium-shared`, `readium-streamer`, `readium-navigator`, `readium-adapter-pdfium` (for PDF).
- **Format coverage**:
  - **EPUB**: Full support (reflowable and fixed-layout, themes, font sizes, TOC, `Locator` navigation).
  - **PDF**: Supported via `readium-adapter-pdfium` (BSD 3-Clause adapter over PDFium's permissive BSD/Apache-2.0 engine). Supports scrolling, pagination, text selection, and search.
  - **CBZ**: Supported via Readium's CBZ/DiViNa archive support. *(Note: Hearth also provides `GET /api/v1/books/{id}/pages/{n}` for on-demand resized page streaming, which avoids downloading large archives up front; evaluate in Phase 5.3.)*
  - **CBR (RAR)**: **Not supported** by Readium Kotlin Toolkit (not planned due to proprietary/unrar restrictions).
    - **Recommendation for CBR**: Do **not** add an unrar native library (unrar licenses often conflict with F-Droid's free-software policy). Instead, use Hearth's server-side page extraction endpoint (`GET /api/v1/books/{id}/pages/{n}`) for CBR (and optionally CBZ) in Phase 5.3, or document CBR as server-streamed-only.
- **Known limits**:
  - `minSdk` is **24**, which matches our project `minSdk 24` with zero margin.
  - Do **not** include `readium-lcp` (requires proprietary `liblcp` binary from EDRLab, incompatible with F-Droid).
  - Readium uses JSON `Locator` objects, while Hearth's web UI stores EPUB CFI strings (`epubcfi(...)`) or `page:N` in `BookProgress.locator` — requires a documented mapping in `docs/reading-sync.md` during Phase 5.2.
