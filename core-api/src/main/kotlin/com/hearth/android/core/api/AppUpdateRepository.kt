package com.hearth.android.core.api

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface AppUpdateRepository {
    suspend fun checkForUpdate(
        currentVersion: String,
        variant: AppUpdateVariant,
        supportedAbis: List<String>,
    ): Result<AppUpdateInfo?>

    suspend fun downloadUpdate(
        info: AppUpdateInfo,
        targetDir: File,
        onProgress: (Float?) -> Unit = {},
    ): Result<File>
}

class NoOpAppUpdateRepository : AppUpdateRepository {
    override suspend fun checkForUpdate(
        currentVersion: String,
        variant: AppUpdateVariant,
        supportedAbis: List<String>,
    ): Result<AppUpdateInfo?> = Result.success(null)

    override suspend fun downloadUpdate(
        info: AppUpdateInfo,
        targetDir: File,
        onProgress: (Float?) -> Unit,
    ): Result<File> = Result.failure(IllegalStateException("Update downloads are not configured."))
}

@Singleton
class GitHubAppUpdateRepository
    @Inject
    constructor(
        private val okHttpClient: OkHttpClient,
    ) : AppUpdateRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        private val json = Json { ignoreUnknownKeys = true }

        override suspend fun checkForUpdate(
            currentVersion: String,
            variant: AppUpdateVariant,
            supportedAbis: List<String>,
        ): Result<AppUpdateInfo?> =
            withContext(ioDispatcher) {
                try {
                    val request =
                        Request
                            .Builder()
                            .url(LATEST_RELEASE_URL)
                            .header("Accept", "application/vnd.github+json")
                            .build()
                    val body =
                        okHttpClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                return@withContext Result.failure(
                                    IOException("GitHub returned HTTP ${response.code}"),
                                )
                            }
                            response.body?.string() ?: return@withContext Result.failure(IOException("Empty response"))
                        }
                    Result.success(
                        parseLatestReleaseUpdate(
                            releaseJson = body,
                            currentVersion = currentVersion,
                            variant = variant,
                            supportedAbis = supportedAbis,
                            json = json,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun downloadUpdate(
            info: AppUpdateInfo,
            targetDir: File,
            onProgress: (Float?) -> Unit,
        ): Result<File> =
            withContext(ioDispatcher) {
                var tempFile: File? = null
                try {
                    requireAllowedUpdateUrl(info.downloadUrl)
                    val safeName = sanitizeApkFileName(info.assetName)
                    if (!targetDir.exists() && !targetDir.mkdirs()) {
                        return@withContext Result.failure(IOException("Could not create update directory"))
                    }
                    // Fail closed: an update is only downloaded when its
                    // SHA-256 checksum can be fetched and validated.
                    val checksumUrl =
                        info.checksumUrl
                            ?: return@withContext Result.failure(IOException("Update checksum is missing"))
                    val expectedSha256 =
                        fetchExpectedSha256(checksumUrl, info.assetName)
                            ?: return@withContext Result.failure(IOException("Update checksum unavailable"))
                    val finalFile = File(targetDir, safeName)
                    val canonicalTarget = targetDir.canonicalFile
                    if (!finalFile.canonicalFile.path.startsWith(canonicalTarget.path + File.separator)) {
                        return@withContext Result.failure(SecurityException("Invalid update file path"))
                    }
                    val tmp = File(targetDir, "$safeName.part")
                    tempFile = tmp

                    val request = Request.Builder().url(info.downloadUrl).build()
                    val digest = MessageDigest.getInstance("SHA-256")
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            return@withContext Result.failure(IOException("Download failed with HTTP ${response.code}"))
                        }
                        val responseBody = response.body ?: return@withContext Result.failure(IOException("Empty download"))
                        val totalBytes =
                            responseBody.contentLength().takeIf { it > 0L }
                                ?: info.sizeBytes.takeIf { it > 0L }
                        var downloaded = 0L
                        val buffer = ByteArray(16 * 1024)
                        responseBody.byteStream().use { input ->
                            tmp.outputStream().use { output ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    digest.update(buffer, 0, read)
                                    downloaded += read
                                    onProgress(totalBytes?.let { (downloaded.toFloat() / it.toFloat()).coerceIn(0f, 1f) })
                                }
                            }
                        }
                    }

                    val actualSha256 = digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
                    if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                        tmp.delete()
                        return@withContext Result.failure(IOException("Update checksum verification failed"))
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!tmp.renameTo(finalFile)) {
                        tmp.copyTo(finalFile, overwrite = true)
                        tmp.delete()
                    }
                    Result.success(finalFile)
                } catch (ce: CancellationException) {
                    tempFile?.delete()
                    throw ce
                } catch (e: Exception) {
                    tempFile?.delete()
                    Result.failure(e)
                }
            }

        private fun fetchExpectedSha256(
            checksumUrl: String,
            assetName: String,
        ): String? {
            if (!isAllowedUpdateUrl(checksumUrl)) return null
            val request = Request.Builder().url(checksumUrl).build()
            val text =
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return null
                    response.body?.string() ?: return null
                }
            return parseSha256ForAsset(text, assetName)
        }

        companion object {
            const val LATEST_RELEASE_URL = "https://api.github.com/repos/syfq91/hearth-android/releases/latest"
            private val ALLOWED_HOSTS =
                setOf(
                    "github.com",
                    "api.github.com",
                    "objects.githubusercontent.com",
                    "release-assets.githubusercontent.com",
                )

            fun isAllowedUpdateUrl(url: String): Boolean {
                val parsed = url.toHttpUrlOrNull() ?: return false
                return parsed.scheme == "https" && parsed.host.lowercase(Locale.ROOT) in ALLOWED_HOSTS
            }

            fun requireAllowedUpdateUrl(url: String) {
                if (!isAllowedUpdateUrl(url)) {
                    throw SecurityException("Untrusted update URL")
                }
            }

            fun sanitizeApkFileName(name: String): String {
                val base = name.substringAfterLast('/').substringAfterLast('\\')
                require(base.endsWith(".apk") && base.matches(Regex("[A-Za-z0-9._-]+"))) {
                    "Invalid APK filename"
                }
                return base
            }
        }
    }

internal fun parseLatestReleaseUpdate(
    releaseJson: String,
    currentVersion: String,
    variant: AppUpdateVariant,
    supportedAbis: List<String>,
    json: Json = Json { ignoreUnknownKeys = true },
): AppUpdateInfo? {
    val root = json.parseToJsonElement(releaseJson).jsonObject
    val isDraft = root["draft"]?.jsonPrimitive?.content == "true"
    val isPrerelease = root["prerelease"]?.jsonPrimitive?.content == "true"
    if (isDraft || isPrerelease) return null

    val tagName = root["tag_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return null
    val remoteVersion = tagName.removePrefix("v").removePrefix("V")
    if (!isNewerAppVersion(remoteVersion, currentVersion)) return null

    val assets =
        root["assets"]
            ?.jsonArray
            ?.mapNotNull { element ->
                val obj = element.jsonObject
                val name = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val url = obj["browser_download_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
                Triple(name, url, size)
            }.orEmpty()

    val selected = selectBestApkAsset(assets, variant, supportedAbis) ?: return null
    val checksumUrl =
        assets
            .firstOrNull { it.first == "SHA256SUMS.txt" }
            ?.second
            ?.takeIf { GitHubAppUpdateRepository.isAllowedUpdateUrl(it) }

    if (!GitHubAppUpdateRepository.isAllowedUpdateUrl(selected.second)) return null

    return AppUpdateInfo(
        tagName = tagName,
        versionName = remoteVersion,
        releaseNotes = root["body"]?.jsonPrimitive?.content,
        assetName = selected.first,
        downloadUrl = selected.second,
        sizeBytes = selected.third,
        checksumUrl = checksumUrl,
        htmlUrl = root["html_url"]?.jsonPrimitive?.content,
    )
}

internal fun selectBestApkAsset(
    assets: List<Triple<String, String, Long>>,
    variant: AppUpdateVariant,
    supportedAbis: List<String>,
): Triple<String, String, Long>? {
    val matching = assets.filter { (name, _, _) -> name.startsWith(variant.assetPrefix) && name.endsWith(".apk") }
    for (abi in supportedAbis) {
        matching.firstOrNull { (name, _, _) -> name.endsWith("-$abi.apk") }?.let { return it }
    }
    return matching.firstOrNull { (name, _, _) -> name.endsWith("-universal.apk") }
        ?: matching.firstOrNull()
}

internal fun parseSha256ForAsset(
    checksumsText: String,
    assetName: String,
): String? {
    for (line in checksumsText.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"), limit = 2)
        if (parts.size != 2) continue
        val hash = parts[0]
        val file = parts[1].removePrefix("*").substringAfterLast('/')
        if (file == assetName && hash.matches(Regex("[0-9a-fA-F]{64}"))) {
            return hash.lowercase(Locale.ROOT)
        }
    }
    return null
}

fun isNewerAppVersion(
    candidateVersion: String,
    currentVersion: String,
): Boolean {
    if (candidateVersion.isBlank() || currentVersion.isBlank()) return false
    return compareSemver(candidateVersion, currentVersion) > 0
}

internal fun compareSemver(
    a: String,
    b: String,
): Int {
    val (aBase, aPre) = splitVersion(a)
    val (bBase, bPre) = splitVersion(b)
    val maxLen = maxOf(aBase.size, bBase.size)
    for (i in 0 until maxLen) {
        val diff = aBase.getOrElse(i) { 0 }.compareTo(bBase.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }
    return when {
        aPre == bPre -> 0
        aPre == null -> 1
        bPre == null -> -1
        else -> aPre.compareTo(bPre)
    }
}

private fun splitVersion(raw: String): Pair<List<Int>, String?> {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    val parts = cleaned.split('-', limit = 2)
    val nums = parts[0].split('.').map { it.toIntOrNull() ?: 0 }
    val pre = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
    return nums to pre
}
