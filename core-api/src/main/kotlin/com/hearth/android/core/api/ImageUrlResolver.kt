package com.hearth.android.core.api

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

object ImageUrlResolver {
    fun fromImageId(
        baseUrl: String,
        imageId: String?,
        width: Int = DEFAULT_IMAGE_WIDTH,
    ): String? {
        if (imageId.isNullOrBlank()) return null
        val cleanBase = baseUrl.trimEnd('/')
        return "$cleanBase/api/v1/images/$imageId?width=$width"
    }

    fun fromRelativeOrAbsoluteUrl(
        baseUrl: String,
        urlOrPath: String?,
        width: Int = DEFAULT_IMAGE_WIDTH,
    ): String? {
        if (urlOrPath.isNullOrBlank()) return null
        val cleanBase = baseUrl.trimEnd('/')
        val fullUrl =
            if (urlOrPath.startsWith("http://", ignoreCase = true) ||
                urlOrPath.startsWith("https://", ignoreCase = true)
            ) {
                urlOrPath
            } else {
                val cleanPath = if (urlOrPath.startsWith("/")) urlOrPath else "/$urlOrPath"
                "$cleanBase$cleanPath"
            }
        return if (fullUrl.contains("width=")) {
            fullUrl
        } else {
            val separator = if (fullUrl.contains("?")) "&" else "?"
            "$fullUrl${separator}width=$width"
        }
    }

    private const val DEFAULT_IMAGE_WIDTH = 400
}

@Module
@InstallIn(SingletonComponent::class)
object HearthImageLoaderModule {
    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        serviceFactory: HearthServiceFactory,
    ): ImageLoader =
        ImageLoader
            .Builder(context)
            .okHttpClient { serviceFactory.createAuthenticatedOkHttpClient() }
            .memoryCache {
                MemoryCache
                    .Builder(context)
                    .maxSizePercent(0.25)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(File(context.cacheDir, "hearth_image_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L)
                    .build()
            }.respectCacheHeaders(false)
            .build()
}
