package com.hearth.android.core.model

/** One timestamped lyric line from synced (LRC) lyrics. */
data class LyricLine(
    val startMs: Long,
    val text: String,
)

/**
 * Parsed embedded lyrics.
 *
 * [Synced] when the raw tag text carries LRC timestamps; [Plain] for
 * untimestamped text. Produced by [LyricsParser].
 */
sealed interface ParsedLyrics {
    data class Synced(
        val lines: List<LyricLine>,
    ) : ParsedLyrics {
        /**
         * Index of the line active at [positionMs]: the last line whose
         * start is at or before the position, or -1 before the first line.
         */
        fun activeLineIndex(positionMs: Long): Int {
            var low = 0
            var high = lines.lastIndex
            var result = -1
            while (low <= high) {
                val mid = (low + high) ushr 1
                if (lines[mid].startMs <= positionMs) {
                    result = mid
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            return result
        }
    }

    data class Plain(
        val lines: List<String>,
    ) : ParsedLyrics
}

/**
 * Renders parsed lyrics back to storable raw text: LRC with timestamps for
 * synced lyrics, plain lines joined by newlines otherwise. Re-parsing the
 * result with [LyricsParser] reproduces the same display model, which lets
 * offline downloads persist lyrics fetched from the server lyrics endpoint.
 */
fun ParsedLyrics.toLrcText(): String =
    when (this) {
        is ParsedLyrics.Synced ->
            lines.joinToString("\n") { line ->
                val totalMs = line.startMs.coerceAtLeast(0L)
                val minutes = totalMs / 60_000L
                val seconds = (totalMs / 1_000L) % 60L
                val centiseconds = (totalMs % 1_000L) / 10L
                "[%02d:%02d.%02d]%s".format(minutes, seconds, centiseconds, line.text)
            }
        is ParsedLyrics.Plain -> lines.joinToString("\n")
    }

/**
 * Parses raw lyric text into [ParsedLyrics].
 *
 * Synced input is LRC: leading `[mm:ss(.xx)]` timestamps (several per line
 * allowed for repeated choruses), `[offset:±ms]` metadata shifting all
 * timestamps, other `[key:value]` metadata lines ignored, and enhanced
 * `<mm:ss.xx>` word tags stripped. Text without any timestamp parses as
 * [ParsedLyrics.Plain]. Blank or whitespace-only input parses to null.
 */
object LyricsParser {
    private val timestampPrefixRegex = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""^\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val wordTagRegex = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

    fun parse(raw: String?): ParsedLyrics? {
        val text = raw?.trim()?.trimStart('\ufeff') ?: return null
        if (text.isEmpty()) return null

        // Two passes: an [offset:] tag anywhere in the file shifts every stamp.
        val offsetMs =
            text.lineSequence().firstNotNullOfOrNull { line ->
                offsetRegex
                    .find(line)
                    ?.groupValues
                    ?.get(1)
                    ?.toLongOrNull()
            } ?: 0L
        val synced = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()

        for (line in text.lineSequence()) {
            if (offsetRegex.containsMatchIn(line)) continue
            var rest = line
            val stamps = mutableListOf<Long>()
            while (true) {
                val match = timestampPrefixRegex.find(rest) ?: break
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fraction = match.groupValues[3]
                val fractionMs =
                    when (fraction.length) {
                        0 -> 0L
                        1 -> fraction.toLong() * 100L
                        2 -> fraction.toLong() * 10L
                        else -> fraction.take(3).toLong()
                    }
                stamps += minutes * 60_000L + seconds * 1_000L + fractionMs
                rest = rest.substring(match.value.length)
            }
            if (stamps.isEmpty()) {
                plainLines += line
                continue
            }
            // A bracketed non-timestamp prefix (metadata like [ti:...]) with
            // no time stamp was consumed above only when it matched; lines
            // reaching here have real timestamps.
            val cleanText = wordTagRegex.replace(rest, "").trim()
            for (stamp in stamps) {
                synced += LyricLine(startMs = (stamp - offsetMs).coerceAtLeast(0L), text = cleanText)
            }
        }

        if (synced.isNotEmpty()) {
            return ParsedLyrics.Synced(synced.sortedBy { it.startMs })
        }
        val trimmed = plainLines.trimBlankEdges()
        return if (trimmed.isEmpty()) null else ParsedLyrics.Plain(trimmed)
    }

    private fun List<String>.trimBlankEdges(): List<String> {
        var start = 0
        var end = lastIndex
        while (start <= end && this[start].isBlank()) start++
        while (end >= start && this[end].isBlank()) end--
        return if (start > end) emptyList() else subList(start, end + 1)
    }
}
