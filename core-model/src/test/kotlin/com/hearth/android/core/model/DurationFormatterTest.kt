package com.hearth.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatterTest {
    @Test
    fun formatsMediaAndMusicAndCardDurations() {
        assertEquals("0:00", formatMediaDurationMs(-500L))
        assertEquals("4:05", formatMediaDurationMs(245_000L))
        assertEquals("1:02:03", formatMediaDurationMs(3_723_000L))
        assertEquals("62:03", formatMinutesSecondsMs(3_723_000L))
        assertEquals("0:00", formatMinutesSecondsMs(-1L))
        assertEquals("0m", formatCardDurationSeconds(-10))
        assertEquals("45m", formatCardDurationSeconds(2_700))
        assertEquals("2h", formatCardDurationSeconds(7_200))
        assertEquals("1h 34m", formatCardDurationSeconds(5_640))
    }
}
