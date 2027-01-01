package com.senjya.android

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.senjya.android.core.api.DownloadPreferencesStore
import com.senjya.android.core.api.SmartDownloadsPolicy
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SenjyaMobileApp :
    Application(),
    SingletonImageLoader.Factory {
    @Inject
    lateinit var imageLoader: Lazy<ImageLoader>

    @Inject
    lateinit var downloadPreferencesStore: Lazy<DownloadPreferencesStore>

    @Inject
    lateinit var smartDownloadsPolicy: Lazy<SmartDownloadsPolicy>

    override fun onCreate() {
        super.onCreate()
        if (downloadPreferencesStore.get().get().smartDownloadsEnabled) {
            smartDownloadsPolicy.get().ensureSmartDownloadsScheduled()
        }
    }

    override fun newImageLoader(context: Context): ImageLoader = imageLoader.get()
}
