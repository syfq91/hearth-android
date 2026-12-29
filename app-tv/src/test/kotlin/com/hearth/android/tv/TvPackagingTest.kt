package com.hearth.android.tv

import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TvPackagingTest {
    @Test
    fun `manifest declares leanback launcher, banner, and optional touchscreen`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager

        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertNotEquals("Expected TV banner on application", 0, appInfo.banner)
        val expectedLabel = if (context.packageName.endsWith(".debug")) "Hearth TV Debug" else "Hearth TV"
        assertEquals(expectedLabel, pm.getApplicationLabel(appInfo).toString())

        val leanbackIntent =
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                setPackage(context.packageName)
            }
        val resolved = pm.queryIntentActivities(leanbackIntent, 0)
        assertTrue("Expected LEANBACK_LAUNCHER activity", resolved.isNotEmpty())
        assertEquals(TvMainActivity::class.java.name, resolved.first().activityInfo.name)

        val launcherIntent =
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(context.packageName)
            }
        val resolvedLauncher = pm.queryIntentActivities(launcherIntent, 0)
        assertTrue("Expected LAUNCHER activity", resolvedLauncher.isNotEmpty())
        assertEquals(TvMainActivity::class.java.name, resolvedLauncher.first().activityInfo.name)

        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_CONFIGURATIONS)
        val features = pkgInfo.reqFeatures.orEmpty()
        val leanbackFeature = features.firstOrNull { it.name == PackageManager.FEATURE_LEANBACK }
        assertTrue("Expected leanback feature", leanbackFeature != null)

        val touchscreenFeature = features.firstOrNull { it.name == PackageManager.FEATURE_TOUCHSCREEN }
        assertTrue("Expected touchscreen feature declaration", touchscreenFeature != null)
        assertFalse(
            "Touchscreen must not be required on TV",
            (touchscreenFeature!!.flags and android.content.pm.FeatureInfo.FLAG_REQUIRED) != 0,
        )
    }
}
