package com.senjya.android.core.api

import java.util.Locale

object TestUiStrings : UiStrings {
    override fun get(
        resId: Int,
        vararg args: Any,
    ): String {
        val template =
            when (resId) {
                R.string.error_server_unreachable ->
                    "Server unreachable. Check your network connection and server address."
                R.string.error_session_expired -> "Session expired. Please sign in again."
                R.string.error_not_found -> "The requested item or file could not be found on the server."
                R.string.error_server_busy -> "Server is temporarily busy. Please try again in a moment."
                R.string.error_cleartext_blocked -> "Cleartext HTTP is disabled for this server."
                R.string.error_tls -> "Secure connection failed. Check the server's HTTPS certificate."
                R.string.error_http_format -> "Server returned HTTP %1\$d"
                R.string.error_http_detail_format -> "HTTP %1\$d: %2\$s"
                R.string.error_no_server_configured -> "No server configured."
                R.string.error_empty_playback_info -> "Empty playback-info response."
                R.string.error_no_stream_url -> "No stream URL returned."
                R.string.error_server_busy_download -> "Server is busy; try again shortly"
                R.string.error_book_load_failed_format -> "Failed to load book: HTTP %1\$d"
                R.string.error_book_download_failed_format -> "Failed to download book (%1\$s): HTTP %2\$d"
                R.string.error_empty_book_response -> "Empty book response"
                R.string.error_empty_file_body -> "Empty file body"
                R.string.error_fetch_reading_progress_format -> "Failed to fetch reading progress: HTTP %1\$d"
                R.string.error_sync_reading_progress_format -> "Failed to sync reading progress: HTTP %1\$d"
                R.string.error_update_directory -> "Could not create update directory"
                R.string.error_unknown -> "Unknown error"
                R.string.error_unsupported_book_format -> "Unsupported book format"
                R.string.error_could_not_start_download -> "Could not start download"
                R.string.error_could_not_load_episodes -> "Could not load episodes"
                R.string.error_could_not_load_more_items -> "Failed to load more items"
                R.string.music_no_playable_tracks -> "No playable tracks found."
                R.string.music_could_not_start_playback -> "Could not start playback."
                R.string.music_could_not_queue_some_downloads -> "Could not queue some downloads."
                R.string.music_could_not_queue_downloads -> "Could not queue downloads."
                R.string.music_no_downloadable_tracks -> "No downloadable tracks found."
                R.string.music_album_no_playable_tracks -> "This album has no playable tracks."
                R.string.music_could_not_load_album -> "Could not load album."
                R.string.music_could_not_update_favorite -> "Could not update favorite."
                R.string.settings_update_check_failed -> "Failed to check updates"
                R.string.settings_update_download_failed -> "Failed to download update"
                R.string.reader_failed_to_download_book -> "Failed to download book"
                R.string.reader_failed_to_open_format -> "Failed to open %1\$s"
                R.string.reader_unsupported_format_simple_format -> "Unsupported book format: %1\$s"
                R.string.reader_failed_to_load_comic_details -> "Failed to load comic details"
                R.string.reader_unsupported_format_format -> "Unsupported book format: %1\$s (missing page count)"
                R.string.reader_failed_retrieve_asset_format -> "Failed to retrieve publication asset: %1\$s"
                R.string.reader_failed_open_publication_format -> "Failed to open publication: %1\$s"
                R.string.video_transcode_busy_retry_format -> "Server transcoding is busy. Retry in %1\$ds."
                R.string.playback_track_fallback_format -> "Track %1\$d"
                R.string.playback_subtitle_fallback -> "Subtitle"
                R.string.season_title_format -> "Season %1\$d"
                else -> "resource:$resId"
            }
        return if (args.isEmpty()) template else String.format(Locale.US, template, *args)
    }

    override fun getQuantity(
        resId: Int,
        quantity: Int,
        vararg args: Any,
    ): String {
        if (resId == R.plurals.music_queued_tracks) {
            val template =
                if (quantity == 1) {
                    "Queued %1\$d track for download."
                } else {
                    "Queued %1\$d tracks for download."
                }
            return String.format(Locale.US, template, *args)
        }
        return get(resId, *args)
    }
}
