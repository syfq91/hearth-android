package com.hearth.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {
    @Test
    fun `null and blank input parse to null`() {
        assertNull(LyricsParser.parse(null))
        assertNull(LyricsParser.parse(""))
        assertNull(LyricsParser.parse("   \n\n  "))
    }

    @Test
    fun `plain text parses as plain lines`() {
        val parsed = LyricsParser.parse("\nHello world\nSecond line\n\n") as ParsedLyrics.Plain
        assertEquals(listOf("Hello world", "Second line"), parsed.lines)
    }

    @Test
    fun `synced LRC parses timestamps sorted`() {
        val parsed =
            LyricsParser.parse(
                """
                [00:20.00]Second line
                [00:10.00]First line
                """.trimIndent(),
            ) as ParsedLyrics.Synced
        assertEquals(
            listOf(LyricLine(10_000L, "First line"), LyricLine(20_000L, "Second line")),
            parsed.lines,
        )
    }

    @Test
    fun `fraction digits scale to milliseconds`() {
        val parsed =
            LyricsParser.parse(
                """
                [01:02.3]one digit
                [01:02.34]two digits
                [01:02.345]three digits
                [01:02]no fraction
                """.trimIndent(),
            ) as ParsedLyrics.Synced
        assertEquals(
            listOf(62_000L, 62_300L, 62_340L, 62_345L),
            parsed.lines.map { it.startMs },
        )
    }

    @Test
    fun `multiple timestamps on one line duplicate the text`() {
        val parsed =
            LyricsParser.parse("[00:10.00][00:50.00]Chorus") as ParsedLyrics.Synced
        assertEquals(
            listOf(LyricLine(10_000L, "Chorus"), LyricLine(50_000L, "Chorus")),
            parsed.lines,
        )
    }

    @Test
    fun `offset tag shifts all timestamps regardless of position`() {
        val parsed =
            LyricsParser.parse(
                """
                [00:10.00]Line
                [offset:+500]
                """.trimIndent(),
            ) as ParsedLyrics.Synced
        assertEquals(listOf(LyricLine(9_500L, "Line")), parsed.lines)
    }

    @Test
    fun `negative offset shifts timestamps later and clamps at zero`() {
        val parsed =
            LyricsParser.parse(
                """
                [offset:-2000]
                [00:01.00]Early
                [00:10.00]Late
                """.trimIndent(),
            ) as ParsedLyrics.Synced
        assertEquals(
            listOf(LyricLine(3_000L, "Early"), LyricLine(12_000L, "Late")),
            parsed.lines,
        )
    }

    @Test
    fun `metadata lines are ignored in synced lyrics`() {
        val parsed =
            LyricsParser.parse(
                """
                [ti:Some Title]
                [ar:Some Artist]
                [00:05.00]Actual line
                """.trimIndent(),
            ) as ParsedLyrics.Synced
        assertEquals(listOf(LyricLine(5_000L, "Actual line")), parsed.lines)
    }

    @Test
    fun `enhanced word tags are stripped from line text`() {
        val parsed =
            LyricsParser.parse("[00:05.00]<00:05.00>Hello <00:05.50>world") as ParsedLyrics.Synced
        assertEquals(listOf(LyricLine(5_000L, "Hello world")), parsed.lines)
    }

    @Test
    fun `active line index follows playback position`() {
        val parsed =
            ParsedLyrics.Synced(
                listOf(
                    LyricLine(10_000L, "a"),
                    LyricLine(20_000L, "b"),
                    LyricLine(30_000L, "c"),
                ),
            )
        assertEquals(-1, parsed.activeLineIndex(0L))
        assertEquals(-1, parsed.activeLineIndex(9_999L))
        assertEquals(0, parsed.activeLineIndex(10_000L))
        assertEquals(0, parsed.activeLineIndex(19_999L))
        assertEquals(1, parsed.activeLineIndex(20_500L))
        assertEquals(2, parsed.activeLineIndex(600_000L))
        assertTrue(parsed.lines.isNotEmpty())
    }
}
