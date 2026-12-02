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
