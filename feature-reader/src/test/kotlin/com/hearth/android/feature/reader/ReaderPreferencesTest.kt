package com.hearth.android.feature.reader

import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.navigator.preferences.Axis
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.Spread
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReaderPreferencesTest {
    @Test
    fun `toReadiumEpubPreferences applies two-page spread only on wide paginated layout`() {
        val prefs = ReaderPreferences(pageTurnMode = ReaderPageTurnMode.PAGINATED)
        val phoneEpub = prefs.toReadiumEpubPreferences(twoPageSpread = false)
        assertEquals(ColumnCount.ONE, phoneEpub.columnCount)
        assertEquals(Spread.NEVER, phoneEpub.spread)
        assertEquals(false, phoneEpub.scroll)

        val tabletEpub = prefs.toReadiumEpubPreferences(twoPageSpread = true)
        assertEquals(ColumnCount.TWO, tabletEpub.columnCount)
        assertEquals(Spread.ALWAYS, tabletEpub.spread)
        assertEquals(false, tabletEpub.scroll)

        val scrollPrefs = ReaderPreferences(pageTurnMode = ReaderPageTurnMode.SCROLL)
        val tabletScrollEpub = scrollPrefs.toReadiumEpubPreferences(twoPageSpread = true)
        assertEquals(ColumnCount.ONE, tabletScrollEpub.columnCount)
        assertEquals(Spread.NEVER, tabletScrollEpub.spread)
        assertEquals(true, tabletScrollEpub.scroll)

        assertEquals(Axis.HORIZONTAL, prefs.toReadiumPdfPreferences().scrollAxis)
        assertEquals(Axis.VERTICAL, scrollPrefs.toReadiumPdfPreferences().scrollAxis)
    }
}
